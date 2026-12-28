import os
import shutil
import tempfile
from datetime import timedelta
from decimal import Decimal
from io import BytesIO, StringIO
from pathlib import Path
from unittest import skipUnless
from unittest.mock import patch

from django.core.cache import cache
from django.core.files.uploadedfile import SimpleUploadedFile
from django.core.management import call_command
from django.db import connection
from django.test import SimpleTestCase, TestCase, override_settings
from django.utils import timezone
from openpyxl import load_workbook
from PIL import Image

from bookstore_project.env import load_env
from ocr.errors import OCRBusy

from .auth import hash_password
from .catalog import rank_book_matches
from .models import (
    AuditLog, Author, Book, BookAuthor, BookInventory, CartItem, Category, Customer, Employee,
    LoginLock, OrderDetail, Publisher, Review, SalesOrder,
)
from .views import server_error

needs_postgres = skipUnless(connection.vendor == "postgresql", "Set DB_URL to run the PostgreSQL tests.")


def cover(name="cover.png"):
    stream = BytesIO()
    Image.new("RGB", (40, 30), "white").save(stream, "PNG")
    return SimpleUploadedFile(name, stream.getvalue(), content_type="image/png")


class PublicRouteTests(SimpleTestCase):
    def test_public_pages(self):
        self.assertEqual(self.client.get("/login").status_code, 200)
        self.assertEqual(self.client.get("/register").status_code, 200)

    def test_health_does_not_load_the_models(self):
        response = self.client.get("/api/v1/health")
        self.assertEqual(response.json(), {"status": "ok", "ocr": "not_loaded"})


class MatchingTests(SimpleTestCase):
    books = [{"id": 1, "title": "Truyện Kiều"}, {"id": 2, "title": "Không Gia Đình"},
             {"id": 3, "title": "Đất Rừng Phương Nam"}]

    def test_misread_vietnamese_title_still_ranks_first(self):
        matches = rank_book_matches("Khöng BiaDinh", self.books)
        self.assertEqual(matches[0]["id"], 2)
        self.assertGreater(matches[0]["score"], matches[1]["score"])

    def test_cover_text_recovers_a_wrong_title_region(self):
        matches = rank_book_matches("NXB KIM ĐỒNG", self.books, "NXB KIM ĐỒNG\nNguyễn Du\nTRUYEN KIEU")
        self.assertEqual(matches[0]["id"], 1)

    def test_no_text_gives_no_matches(self):
        self.assertEqual(rank_book_matches("", self.books, " ?! "), [])


@needs_postgres
class BookstoreTestCase(TestCase):
    @classmethod
    def setUpTestData(cls):
        cls.category = Category.objects.create(name="Văn học")
        cls.publisher = Publisher.objects.create(name="Kim Đồng")
        cls.authors = [Author.objects.create(first_name="Malot", last_name="Hector"),
                       Author.objects.create(first_name="Du", last_name="Nguyễn")]
        cls.book = cls.add_book("Không gia đình", 150000, stock=5)
        cls.other = cls.add_book("Truyện Kiều", 40000, stock=0)
        for order, author in enumerate(cls.authors, 1):
            BookAuthor.objects.create(book=cls.book, author=author, author_order=order)
        cls.customer = Customer.objects.create(
            first_name="An", last_name="Le", email="c@test.com", password_hash=hash_password("Customer123!"))
        cls.admin = Employee.objects.create(
            first_name="Ad", last_name="Min", email="a@test.com", role="ADMIN",
            password_hash=hash_password("Admin123!"))

    def setUp(self):
        cache.clear()  # throttle counters

    @classmethod
    def add_book(cls, title, price, stock):
        book = Book.objects.create(title=title, list_price=price, category=cls.category, publisher=cls.publisher)
        BookInventory.objects.create(book=book, quantity_on_hand=stock)
        return book

    def login(self, email, password):
        self.assertRedirects(self.client.post("/login", {"email": email, "password": password}), "/")


class CatalogApiTests(BookstoreTestCase):
    def titles(self, query):
        response = self.client.get("/api/v1/books?" + query)
        self.assertEqual(response.status_code, 200, response.content)
        return [item["title"] for item in response.json()["items"]]

    def test_search_and_filters(self):
        self.assertEqual(self.titles(""), ["Không gia đình", "Truyện Kiều"])
        self.assertEqual(self.titles("q=kiều"), ["Truyện Kiều"])
        self.assertEqual(self.titles("q=hector"), ["Không gia đình"])
        self.assertEqual(self.titles(f"authorId={self.authors[1].pk}"), ["Không gia đình"])
        self.assertEqual(self.titles("inStock=false"), ["Truyện Kiều"])
        self.assertEqual(self.titles("minPrice=50000"), ["Không gia đình"])
        self.assertEqual(self.titles("sort=price_asc"), ["Truyện Kiều", "Không gia đình"])
        self.assertEqual(self.titles("page=9"), [])

    def test_inactive_books_are_hidden(self):
        Book.objects.filter(pk=self.other.pk).update(is_active=False)
        self.assertEqual(self.titles(""), ["Không gia đình"])
        response = self.client.get(f"/api/v1/books/{self.other.pk}")
        self.assertEqual((response.status_code, response.json()["code"]), (404, "NOT_FOUND"))

    def test_detail_has_ordered_authors_stock_and_rating(self):
        Review.objects.create(book=self.book, customer=self.customer, rating=4)
        body = self.client.get(f"/api/v1/books/{self.book.pk}").json()
        self.assertEqual([author["name"] for author in body["authors"]], ["Hector Malot", "Nguyễn Du"])
        self.assertEqual((body["availableStock"], body["averageRating"], body["reviewCount"]), (5, 4.0, 1))
        reviews = self.client.get(f"/api/v1/books/{self.book.pk}/reviews").json()
        self.assertEqual(reviews["totalItems"], 1)

    def test_list_does_not_query_per_book(self):
        with self.assertNumQueries(4):  # count, books, author links, authors
            self.client.get("/api/v1/books")

    def test_bad_parameters_are_400_on_api_and_page(self):
        for query in ("page=abc", "minPrice=abc", "size=7", "sort=x", "minPrice=5&maxPrice=1"):
            with self.subTest(query):
                response = self.client.get("/api/v1/books?" + query)
                self.assertEqual((response.status_code, response.json()["code"]), (400, "INVALID_PARAMETER"))
                self.assertEqual(self.client.get("/books?" + query).status_code, 400)

    def test_reference_lists(self):
        for name in ("categories", "authors", "publishers"):
            self.assertEqual(self.client.get(f"/api/v1/{name}").status_code, 200)

    def test_catalog_pages_render(self):
        self.assertContains(self.client.get("/books"), "Không gia đình")
        self.assertContains(self.client.get(f"/books/{self.book.pk}"), "Hector Malot, Nguyễn Du")


class ImageSearchTests(BookstoreTestCase):
    url = "/api/v1/books/image-search"

    def test_returns_ranked_books(self):
        result = {"title_estimate": "Khöng BiaDinh", "text": "Khöng BiaDinh"}
        with patch("store.api.views.ocr_service.recognize", return_value=result):
            response = self.client.post(self.url, {"image": cover()})
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["matches"][0]["id"], self.book.pk)
        self.assertEqual(response.json()["matches"][0]["url"], f"/books/{self.book.pk}")
        self.assertTrue(response.json()["confident"])

    def test_says_when_the_match_is_uncertain(self):
        for text in ("INVOICE 2026 TOTAL 45 USD", ""):
            with patch("store.api.views.ocr_service.recognize", return_value={"title_estimate": text, "text": text}):
                self.assertFalse(self.client.post(self.url, {"image": cover()}).json()["confident"])

    def test_upload_errors(self):
        self.assertEqual(self.client.post(self.url).status_code, 400)
        self.assertEqual(self.client.post(self.url, {"image": [cover(), cover()]}).status_code, 400)
        big = SimpleUploadedFile("c.png", b"x" * (20 * 1024 * 1024 + 1))
        self.assertEqual(self.client.post(self.url, {"image": big}).status_code, 413)
        text = SimpleUploadedFile("c.png", b"text")
        response = self.client.post(self.url, {"image": text})
        self.assertEqual((response.status_code, response.json()["code"]), (400, "INVALID_IMAGE"))

    def test_busy_ocr_asks_the_client_to_retry(self):
        with patch("store.api.views.ocr_service.recognize", side_effect=OCRBusy("busy")):
            response = self.client.post(self.url, {"image": cover()})
        self.assertEqual((response.status_code, response.json()["code"]), (503, "OCR_BUSY"))
        self.assertIn("Retry-After", response)

    def test_rate_limit(self):
        with patch("rest_framework.throttling.ScopedRateThrottle.THROTTLE_RATES", {"ocr": "1/min"}):
            self.client.post(self.url)
            response = self.client.post(self.url)
        self.assertEqual((response.status_code, response.json()["code"]), (429, "THROTTLED"))


class OrderFlowTests(BookstoreTestCase):
    """Uses the composite-key tables that have no id column."""

    def place_order(self):
        self.login("c@test.com", "Customer123!")
        self.client.post("/cart/add", {"bookId": self.book.pk, "quantity": 2})
        self.client.post("/checkout/submit", {
            "recipientName": "An", "recipientPhone": "0900", "shippingAddress": "1 A", "shippingCity": "HCM"})
        return SalesOrder.objects.get()

    def stock(self):
        return BookInventory.objects.get(book=self.book).quantity_on_hand

    def test_checkout_then_cancel_restores_stock(self):
        order = self.place_order()
        self.assertEqual(OrderDetail.objects.get(order=order).quantity, 2)
        self.assertEqual((self.stock(), CartItem.objects.count()), (3, 0))
        self.assertEqual(self.client.get(f"/my/orders/{order.pk}").status_code, 200)
        self.client.post(f"/my/orders/{order.pk}/cancel")
        self.assertEqual(self.stock(), 5)

    def test_order_with_two_books_keeps_both_lines(self):
        BookInventory.objects.filter(book=self.other).update(quantity_on_hand=1)
        self.login("c@test.com", "Customer123!")
        self.client.post("/cart/add", {"bookId": self.other.pk, "quantity": 1})
        order = self.place_order()
        self.assertEqual(OrderDetail.objects.filter(order=order).count(), 2)

    def test_category_sales_api(self):
        url = "/api/v1/reports/categories"
        self.assertEqual(self.client.get(url).status_code, 403)
        order = self.place_order()
        OrderDetail.objects.filter(order=order).update(discount_percent=10)
        self.assertEqual(self.client.get(url).status_code, 403)  # customer
        self.client.get("/logout")
        self.login("a@test.com", "Admin123!")
        row, = self.client.get(url).json()
        self.assertEqual((row["categoryName"], row["units"]), ("Văn học", 2))
        self.assertEqual(Decimal(str(row["revenue"])), Decimal("270000"))
        tomorrow = timezone.localdate() + timedelta(days=1)
        self.assertEqual(self.client.get(f"{url}?from={tomorrow}&to={tomorrow}").json(), [])
        response = self.client.get(f"{url}?from={tomorrow}")
        self.assertEqual((response.status_code, response.json()["code"]), (400, "INVALID_DATE_RANGE"))


class ManagerBookTests(BookstoreTestCase):
    def setUp(self):
        super().setUp()
        self.media = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.media)
        settings = override_settings(MEDIA_ROOT=self.media)
        settings.enable()
        self.addCleanup(settings.disable)
        self.new_author = Author.objects.create(first_name="A", last_name="A")
        self.login("a@test.com", "Admin123!")

    def save(self, upload):
        return self.client.post(f"/manager/books/{self.book.pk}/edit", {
            "title": self.book.title, "categoryId": self.category.pk, "publisherId": self.publisher.pk,
            "listPrice": "150000", "quantityOnHand": "5", "language": "Vietnamese", "coverImage": upload,
            "authorIds": [author.pk for author in (self.new_author, *self.authors)]})

    def test_saves_cover_and_author_order(self):
        self.assertEqual(self.save(cover("../../evil.html")).status_code, 302)
        self.book.refresh_from_db()
        self.assertRegex(self.book.cover_image_url, r"^/uploads/covers/[0-9a-f-]{36}\.jpg$")
        self.assertEqual(len(list(self.media.iterdir())), 1)
        # Existing authors keep their order although the form lists them alphabetically.
        links = BookAuthor.objects.filter(book=self.book).order_by("author_order")
        self.assertEqual([link.author_id for link in links], [a.pk for a in (*self.authors, self.new_author)])

    def test_rejects_a_cover_that_is_not_an_image(self):
        response = self.save(SimpleUploadedFile("a.png", b"<script>", content_type="image/png"))
        self.assertContains(response, "not a valid image")
        self.book.refresh_from_db()
        self.assertIsNone(self.book.cover_image_url)
        self.assertEqual(list(self.media.iterdir()), [])

    def test_form_errors_and_inactive_books(self):
        Book.objects.filter(pk=self.other.pk).update(isbn="978-604-2-00000-1")
        Book.objects.filter(pk=self.book.pk).update(is_active=False)
        url = f"/manager/books/{self.book.pk}/edit"
        data = {"title": "Mới", "isbn": "978-604-2-00000-1", "categoryId": self.category.pk, "language": "Vietnamese",
                "publisherId": self.publisher.pk, "listPrice": "1", "quantityOnHand": "5", "authorIds": [self.authors[0].pk]}
        self.assertContains(self.client.post(url, data), "ISBN is already used by another book")
        self.assertRedirects(self.client.post(url, {**data, "isbn": ""}), "/manager/books")
        self.book.refresh_from_db()
        self.assertEqual((self.book.title, self.book.isbn, self.book.is_active), ("Mới", None, False))
        response = self.client.post("/manager/books/new", {**data, "isbn": "", "title": "Sách khác"})
        self.assertRedirects(response, "/manager/books")
        self.assertTrue(Book.objects.get(title="Sách khác").is_active)


class PageTests(BookstoreTestCase):
    """Every ported page renders with real data and without leftover template syntax."""

    def setUp(self):
        super().setUp()
        self.order = SalesOrder.objects.create(
            customer=self.customer, recipient_name="An", recipient_phone="0900", shipping_address="1 A",
            shipping_city="HCM", order_status="Delivered")
        OrderDetail.objects.create(order=self.order, book=self.book, quantity=2, unit_price=150000)
        self.review = Review.objects.create(book=self.book, customer=self.customer, rating=4, comment="<b>Hay</b>")

    def check(self, url, *expected, status=200):
        response = self.client.get(url)
        self.assertEqual(response.status_code, status, url)
        html = response.content.decode()
        for leftover in ("th:", "${", "{{", "{%"):
            self.assertNotIn(leftover, html, url)
        for value in (*expected, "An Bookstore"):
            self.assertIn(value, html, url)

    def test_customer_pages(self):
        self.login("c@test.com", "Customer123!")
        self.check("/my/orders", f"#{self.order.pk}", "Delivered")
        self.check(f"/my/orders/{self.order.pk}", "Không gia đình", "150,000 VND")
        self.check("/my/purchased", "Không gia đình", "Văn học")
        self.check("/my/reviews", "★★★★", "&lt;b&gt;Hay&lt;/b&gt;")
        self.check("/profile", "c@test.com", "Date of birth")
        self.check("/profile/password", "Current password")
        self.check("/manager/books", "do not have permission", status=403)
        self.check("/admin/users", "do not have permission", status=403)
        self.check("/my/orders/999999", "Page not found", status=404)

    def test_admin_and_manager_pages(self):
        self.login("a@test.com", "Admin123!")
        self.check("/manager/orders", "c@test.com")
        self.check(f"/manager/orders/{self.order.pk}", "150,000 VND", "Le An")
        self.check("/manager/books", "Hector Malot, Nguyễn Du", "40,000 VND")
        self.check("/manager/books?q=kiều", "Truyện Kiều")
        self.check("/manager/books/new", "Add a new book")
        self.check(f"/manager/books/{self.book.pk}/edit", "Update book", 'value="Không gia đình"')
        self.check("/manager/categories", "Văn học")
        self.check(f"/manager/categories/{self.category.pk}/edit", "Edit category")
        self.check("/manager/authors", "Nguyễn Du")
        self.check(f"/manager/authors/{self.authors[0].pk}/edit", "Edit author")
        self.check("/manager/publishers", "Kim Đồng")
        self.check(f"/manager/publishers/{self.publisher.pk}/edit", "Edit publisher")
        self.check("/manager/nothing", "Page not found", status=404)
        self.check("/admin/users", "c@test.com", "Administrator")
        self.check("/admin/users/new", "Create a new account")
        self.check("/admin/audit", "No matching actions")
        self.check("/admin/reports", "300,000 VND", "Truyện Kiều", "report.js")
        self.check("/profile", "Administrator")
        self.assertNotContains(self.client.get("/profile"), "Date of birth")

    def test_bad_filters_show_the_400_page(self):
        self.login("a@test.com", "Admin123!")
        for url in ("/manager/orders?from=x", "/manager/orders?min=5&max=1", "/admin/users?role=x",
                    "/admin/users?createdFrom=2026-02-01&createdTo=2026-01-01", "/admin/audit?size=7",
                    "/admin/reports?from=2026-02-01&to=2026-01-01", "/admin/reports/export.xlsx?from=x"):
            self.check(url, "Invalid request", status=400)

    def test_server_error_page(self):
        response = server_error(None)
        self.assertEqual(response.status_code, 500)
        self.assertIn("Something went wrong", response.content.decode())

    def test_pagination_keeps_filters(self):
        for number in range(25):
            AuditLog.objects.create(action="CREATE", entity_name="Book", entity_id=number)
        self.login("a@test.com", "Admin123!")
        self.check("/admin/audit?entity=book&size=10&page=1", "entity=book&amp;size=10&amp;page=2", "<strong>11</strong>")

    def test_order_filters(self):
        self.login("a@test.com", "Admin123!")
        today = timezone.localdate()
        for query, found in (("customer=le an", True), ("customer=xyz", False), ("status=Delivered", True),
                             ("status=Pending", False), ("min=300000&max=300000", True), ("min=300001", False),
                             (f"from={today}&to={today}", True), (f"from={today + timedelta(days=1)}", False)):
            with self.subTest(query):
                html = self.client.get("/manager/orders?" + query).content.decode()
                self.assertEqual("c@test.com" in html, found)


class ManagerRuleTests(BookstoreTestCase):
    def setUp(self):
        super().setUp()
        self.login("a@test.com", "Admin123!")

    def test_order_status_flow_restocks_and_is_audited(self):
        order = SalesOrder.objects.create(customer=self.customer, recipient_name="An", recipient_phone="1",
                                          shipping_address="1", shipping_city="H")
        for book in (self.book, self.other):
            OrderDetail.objects.create(order=order, book=book, quantity=2, unit_price=1)
        url = f"/manager/orders/{order.pk}/status"
        self.client.post(url, {"status": "Delivered"})
        order.refresh_from_db()
        self.assertEqual(order.order_status, "Pending")
        self.client.post(url, {"status": "Cancelled"})
        self.client.post(url, {"status": "Cancelled"})
        order.refresh_from_db()
        self.assertEqual(order.order_status, "Cancelled")
        stock = dict(BookInventory.objects.values_list("book_id", "quantity_on_hand"))
        self.assertEqual((stock[self.book.pk], stock[self.other.pk]), (7, 2))
        self.assertEqual(AuditLog.objects.get().employee_id, self.admin.pk)

    def test_reference_rules(self):
        self.assertContains(self.client.post("/manager/categories", {"name": "văn HỌC"}), "already exists")
        self.assertRedirects(self.client.post("/manager/categories", {"name": "Con", "parentId": self.category.pk}),
                             "/manager/categories")
        child = Category.objects.get(name="Con")
        self.assertContains(self.client.post(f"/manager/categories/{self.category.pk}/edit",
                                             {"name": "Văn học", "parentId": child.pk}), "cannot be placed under")
        for kind, item in (("categories", self.category), ("authors", self.authors[0]), ("publishers", self.publisher)):
            response = self.client.post(f"/manager/{kind}/{item.pk}/delete", follow=True)
            self.assertContains(response, "Cannot delete this")
            self.assertTrue(type(item).objects.filter(pk=item.pk).exists())
        self.client.post(f"/manager/categories/{child.pk}/delete")
        self.assertFalse(Category.objects.filter(pk=child.pk).exists())
        response = self.client.post("/manager/publishers", {"name": "X", "website": "javascript:alert(1)"})
        self.assertFalse(Publisher.objects.filter(name="X").exists())
        self.assertRedirects(self.client.post("/manager/authors", {"firstName": "B", "lastName": "C"}), "/manager/authors")


class AdminRuleTests(BookstoreTestCase):
    def setUp(self):
        super().setUp()
        self.login("a@test.com", "Admin123!")

    def test_create_accounts(self):
        data = {"lastName": "N", "firstName": "M", "email": "M@Test.com", "phone": "0912345678",
                "password": "Strong1!x", "role": "MANAGER"}
        self.assertContains(self.client.post("/admin/users/new", {**data, "password": "weak"}), "Password must be")
        self.assertContains(self.client.post("/admin/users/new", {**data, "email": "C@test.com"}), "already registered")
        self.assertRedirects(self.client.post("/admin/users/new", data), "/admin/users")
        self.assertEqual(Employee.objects.get(email="m@test.com").role, "MANAGER")
        self.client.get("/logout")
        self.login("m@test.com", "Strong1!x")
        self.assertEqual(self.client.get("/admin/users").status_code, 403)

    def test_lock_and_unlock(self):
        LoginLock.objects.create(email="c@test.com", failed_count=5)
        url = f"/admin/users/customer/{self.customer.pk}/lock"
        for active in (False, True):
            self.client.post(url)
            self.customer.refresh_from_db()
            self.assertEqual(self.customer.is_active, active)
        self.assertFalse(LoginLock.objects.exists())

    def test_admins_cannot_lock_or_demote_themselves(self):
        self.client.post(f"/admin/users/employee/{self.admin.pk}/lock")
        self.client.post(f"/admin/users/employee/{self.admin.pk}/role", {"role": "MANAGER"})
        self.admin.refresh_from_db()
        self.assertEqual((self.admin.is_active, self.admin.role), (True, "ADMIN"))

    def test_export(self):
        Category.objects.filter(pk=self.category.pk).update(name="=1+1")
        order = SalesOrder.objects.create(customer=self.customer, recipient_name="An", recipient_phone="1",
                                          shipping_address="1", shipping_city="H")
        OrderDetail.objects.create(order=order, book=self.book, quantity=2, unit_price=100)
        sheet = load_workbook(BytesIO(self.client.get("/admin/reports/export.xlsx").content)).active
        self.assertEqual([cell.value for cell in sheet[4]], [1, "=1+1", 2, 200])
        self.assertEqual((sheet["B4"].data_type, sheet["C5"].value), ("s", "=SUM(C4:C4)"))


class ProfileTests(BookstoreTestCase):
    def test_profile_and_password(self):
        Customer.objects.create(first_name="B", last_name="B", email="b@test.com", phone="0912345678", password_hash="x")
        self.login("c@test.com", "Customer123!")
        data = {"lastName": "Trần", "firstName": "Bình", "phone": "0912345678", "dateOfBirth": "2000-01-02"}
        self.assertContains(self.client.post("/profile", data), "already registered")
        self.assertContains(self.client.post("/profile", {**data, "phone": "12"}), "must start with 0")
        self.assertRedirects(self.client.post("/profile", {**data, "phone": ""}), "/profile")
        self.assertContains(self.client.get("/profile"), 'value="2000-01-02"')

        change = {"currentPassword": "Customer123!", "newPassword": "Changed123!", "confirmNewPassword": "Changed123!"}
        for field, value, message in (("currentPassword", "x", "Current password is incorrect"),
                                      ("newPassword", "Customer123!", "must be different"),
                                      ("confirmNewPassword", "x", "Passwords do not match")):
            self.assertContains(self.client.post("/profile/password", {**change, field: value}), message)
        self.assertRedirects(self.client.post("/profile/password", change), "/profile")
        self.client.get("/logout")
        self.login("c@test.com", "Changed123!")

    def test_employee_profile(self):
        self.login("a@test.com", "Admin123!")
        self.assertRedirects(self.client.post("/profile", {"lastName": "X", "firstName": "Y"}), "/profile")
        self.admin.refresh_from_db()
        self.assertEqual(self.admin.full_name, "X Y")


class RegistrationTests(BookstoreTestCase):
    data = {"lastName": "Trần", "firstName": "Bình", "email": "New@Test.com", "phone": "0912345678",
            "dateOfBirth": "2000-01-02", "password": "Strong1!x", "confirmPassword": "Strong1!x"}

    def test_rejects_invalid_data(self):
        for changes, message in (
                ({"password": "12345678", "confirmPassword": "12345678"}, "Password must be 8–64"),
                ({"confirmPassword": "other"}, "Passwords do not match"),
                ({"email": "A@test.com"}, "already registered"),  # used by an employee
                ({"email": "x"}, "valid email"), ({"phone": "123"}, "must start with 0"),
                ({"dateOfBirth": "2999-01-01"}, "must be in the past")):
            with self.subTest(message):
                self.assertContains(self.client.post("/register", {**self.data, **changes}), message)
        self.assertEqual(Customer.objects.count(), 1)

    def test_register_then_log_in(self):
        self.assertRedirects(self.client.post("/register", self.data), "/login")
        self.assertEqual(Customer.objects.get(email="new@test.com").full_name, "Trần Bình")
        self.login("new@test.com", "Strong1!x")


class CommandTests(BookstoreTestCase):
    def run_command(self, *args):
        output = StringIO()
        call_command(*args, stdout=output)
        return output.getvalue()

    def order(self, status, hours):
        order = SalesOrder.objects.create(customer=self.customer, recipient_name="An", recipient_phone="1",
                                          shipping_address="1", shipping_city="H", order_status=status)
        SalesOrder.objects.filter(pk=order.pk).update(order_date=timezone.now() - timedelta(hours=hours))
        OrderDetail.objects.create(order=order, book=self.book, quantity=2, unit_price=1)
        return order

    def test_cancel_expired_orders(self):
        orders = [self.order("Pending", 25), self.order("Pending", 23), self.order("Confirmed", 99)]
        self.assertIn(f"Would cancel order #{orders[0].pk}", self.run_command("cancel_expired_orders", "--dry-run"))
        self.assertEqual(SalesOrder.objects.filter(order_status="Cancelled").count(), 0)
        self.assertIn("Cancelled 1 ", self.run_command("cancel_expired_orders"))
        self.assertIn("Cancelled 0 ", self.run_command("cancel_expired_orders"))
        self.assertEqual([SalesOrder.objects.get(pk=o.pk).order_status for o in orders],
                         ["Cancelled", "Pending", "Confirmed"])
        self.assertEqual(BookInventory.objects.get(book=self.book).quantity_on_hand, 7)
        log = AuditLog.objects.get()
        self.assertEqual((log.entity_id, log.employee_id, log.customer_id), (orders[0].pk, None, None))

    def test_check_low_stock(self):
        BookInventory.objects.filter(book=self.book).update(quantity_on_hand=6)
        output = self.run_command("check_low_stock")
        self.assertIn("'Truyện Kiều'", output)
        self.assertNotIn("Không gia đình", output)

    def test_create_test_accounts(self):
        passwords = {"TEST_ADMIN_PASSWORD": "Admin123!", "TEST_MANAGER_PASSWORD": "", "TEST_CUSTOMER_PASSWORD": "Cust123!"}
        with patch.dict(os.environ, passwords):
            self.assertIn("Skipped manager@test.com", self.run_command("create_test_accounts"))
        with patch.dict(os.environ, {**passwords, "TEST_ADMIN_PASSWORD": "Other123!"}):
            self.assertIn("admin@test.com already exists", self.run_command("create_test_accounts"))
        self.assertFalse(Employee.objects.filter(email="manager@test.com").exists())
        self.login("admin@test.com", "Admin123!")
        self.assertEqual(self.client.get("/admin/users").status_code, 200)


class EnvFileTests(SimpleTestCase):
    def test_loads_file_without_overriding(self):
        with tempfile.TemporaryDirectory() as folder, patch.dict(os.environ, {"ENV_T1": "kept"}):
            path = Path(folder) / ".env"
            path.write_text("# note\nENV_T1=file\nENV_T2 = 'a=b'\n#ENV_T3=x\n\n", encoding="utf-8")
            load_env(path, Path(folder) / "missing")
            self.assertEqual((os.environ["ENV_T1"], os.environ["ENV_T2"]), ("kept", "a=b"))
            self.assertNotIn("ENV_T3", os.environ)
