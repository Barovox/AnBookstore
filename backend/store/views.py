import json
from datetime import date, timedelta
from decimal import Decimal

from django.core.paginator import Paginator
from django.db import transaction
from django.db import models as django_models
from django.db.models import Avg, Count, Q, Sum
from django.http import HttpResponse, JsonResponse
from django.shortcuts import get_object_or_404, redirect, render
from django.urls import reverse
from django.views.decorators.http import require_POST
from openpyxl import Workbook

from .auth import check_password, hash_password, role_required
from .models import (
    AuditLog, Author, Book, BookAuthor, BookInventory, CartItem, Category,
    Customer, Employee, LoginLock, OrderDetail, Publisher, Review, SalesOrder,
    WishlistItem, ViewHistory,
)
from .ocr import OCRServiceError, rank_book_matches, recognize_cover


def get_current_customer(request):
    if request.session.get("account_type") != "CUSTOMER":
        return None
    return Customer.objects.filter(pk=request.session.get("account_id"), is_active=True).first()


def stock_for(book):
    inventory = BookInventory.objects.filter(book=book).first()
    return inventory.available_quantity if inventory else 0


def add_flash(request, message, level="success"):
    from django.contrib import messages
    getattr(messages, level)(request, message)


def home(request):
    customer = get_current_customer(request)
    recommendations = Book.objects.filter(is_active=True).order_by("-created_at")[:8]
    if customer:
        viewed = ViewHistory.objects.filter(customer=customer).values_list("book_id", flat=True).order_by("-viewed_at")[:20]
        if viewed:
            recommendations = Book.objects.filter(is_active=True).exclude(pk__in=viewed).order_by("-created_at")[:8]
    return render(request, "index.html", {"recommendations": recommendations})


def login_view(request):
    if request.method == "POST":
        email = request.POST.get("email", "").strip().lower()
        password = request.POST.get("password", "")
        lock = LoginLock.objects.filter(pk=email).first()
        if lock and lock.locked_until and lock.locked_until > __import__("django.utils.timezone", fromlist=["now"]).now():
            remaining = int((lock.locked_until - __import__("django.utils.timezone", fromlist=["now"]).now()).total_seconds() // 60) + 1
            return render(request, "auth/login.html", {"loginError": f"Account locked for {remaining} minutes."})

        customer = Customer.objects.filter(email__iexact=email).first()
        employee = Employee.objects.filter(email__iexact=email).first() if not customer else None
        account = customer or employee
        account_type = "CUSTOMER" if customer else ("EMPLOYEE" if employee else None)
        if account and account.is_active and check_password(password, account.password_hash):
            if lock:
                lock.failed_count = 0
                lock.locked_until = None
                lock.save(update_fields=["failed_count", "locked_until"])
            request.session.flush()
            request.session["account_type"] = account_type
            request.session["account_id"] = account.pk
            request.session["role"] = "CUSTOMER" if customer else employee.role
            request.session["email"] = account.email
            request.session["full_name"] = account.full_name
            return redirect("/")

        if lock:
            lock.failed_count += 1
            if lock.failed_count >= 5:
                lock.locked_until = __import__("django.utils.timezone", fromlist=["now"]).now() + timedelta(minutes=15)
        else:
            lock = LoginLock(email=email, failed_count=1)
        lock.save()
        return render(request, "auth/login.html", {"loginError": "Incorrect email or password."})

    login_error = None
    error = request.GET.get("error")
    if error == "locked":
        login_error = "Account locked after too many failed login attempts."
    elif error == "disabled":
        login_error = "This account has been disabled."
    elif error == "roleChanged":
        login_error = "Your account role changed. Please log in again."
    elif error:
        login_error = "Incorrect email or password."
    return render(request, "auth/login.html", {
        "loginError": login_error,
        "logoutMessage": "You have been logged out." if "logout" in request.GET else None,
    })


def logout_view(request):
    request.session.flush()
    return redirect("/login?logout")


def register_view(request):
    if request.method == "POST":
        first_name = request.POST.get("first_name", "").strip()
        last_name = request.POST.get("last_name", "").strip()
        email = request.POST.get("email", "").strip().lower()
        phone = request.POST.get("phone", "").strip() or None
        password = request.POST.get("password", "")
        confirm = request.POST.get("confirm_password", "")
        errors = {}
        if not first_name or not last_name:
            errors["name"] = "First name and last name are required"
        if Customer.objects.filter(email__iexact=email).exists() or Employee.objects.filter(email__iexact=email).exists():
            errors["email"] = "This email is already registered"
        if phone and Customer.objects.filter(phone=phone).exists():
            errors["phone"] = "This phone number is already registered"
        if len(password) < 8 or password != confirm:
            errors["password"] = "Password must be at least 8 characters and passwords must match"
        if errors:
            return render(request, "auth/register.html", {"errors": errors})
        Customer.objects.create(first_name=first_name, last_name=last_name, email=email,
                                phone=phone, password_hash=hash_password(password), is_active=True)
        add_flash(request, "Registration successful! Please log in.", "success")
        return redirect("/login")
    return render(request, "auth/register.html")


def catalog_list(request):
    books = Book.objects.filter(is_active=True).select_related("category", "publisher")
    q = request.GET.get("q", "").strip()
    if q:
        books = books.filter(Q(title__icontains=q) | Q(isbn__icontains=q) |
                             Q(bookauthor__author__first_name__icontains=q) |
                             Q(bookauthor__author__last_name__icontains=q)).distinct()
    category_id = request.GET.get("categoryId")
    author_id = request.GET.get("authorId")
    publisher_id = request.GET.get("publisherId")
    if category_id:
        books = books.filter(category_id=category_id)
    if author_id:
        books = books.filter(bookauthor__author_id=author_id)
    if publisher_id:
        books = books.filter(publisher_id=publisher_id)
    in_stock = request.GET.get("inStock")
    if in_stock == "true":
        books = books.filter(bookinventory__quantity_on_hand__gt=0)
    elif in_stock == "false":
        books = books.filter(Q(bookinventory__isnull=True) | Q(bookinventory__quantity_on_hand=0))
    min_price = request.GET.get("minPrice")
    max_price = request.GET.get("maxPrice")
    if min_price:
        books = books.filter(list_price__gte=min_price)
    if max_price:
        books = books.filter(list_price__lte=max_price)
    sort = request.GET.get("sort", "title")
    sort_map = {
        "title": "title", "title_desc": "-title", "price_asc": "list_price",
        "price_desc": "-list_price", "newest": "-created_at",
        "publication_date": "-publication_date",
    }
    if sort not in sort_map:
        return render(request, "error.html", {"error": "Invalid sort option"}, status=400)
    size = int(request.GET.get("size", 10))
    if size not in (10, 20, 50, 100):
        return render(request, "error.html", {"error": "Rows per page must be 10, 20, 50 or 100"}, status=400)
    page_number = int(request.GET.get("page", 0)) + 1
    paginator = Paginator(books.order_by(sort_map[sort]).distinct(), size)
    page = paginator.get_page(page_number)
    return render(request, "catalog/list.html", {
        "books": page,
        "categories": Category.objects.all(),
        "authors": Author.objects.all(),
        "publishers": Publisher.objects.all(),
        "pageSize": size,
        "sort": sort,
        "search": {
            "q": q, "categoryId": category_id, "authorId": author_id,
            "publisherId": publisher_id, "inStock": in_stock,
            "minPrice": min_price, "maxPrice": max_price,
        },
    })


def catalog_detail(request, book_id):
    book = get_object_or_404(Book, pk=book_id, is_active=True)
    customer = get_current_customer(request)
    if customer:
        ViewHistory.objects.create(customer=customer, book=book)
    author_links = BookAuthor.objects.filter(book=book).select_related("author").order_by("author_order")
    authors = ", ".join(link.author.full_name for link in author_links)
    reviews = Review.objects.filter(book=book).select_related("customer")
    delivered = customer and SalesOrder.objects.filter(customer=customer, order_status="Delivered",
                                                       orderdetail__book=book).exists()
    already = customer and reviews.filter(customer=customer).exists()
    return render(request, "catalog/detail.html", {
        "item": book,
        "authorNames": authors,
        "availableStock": stock_for(book),
        "reviews": reviews,
        "canReview": bool(delivered and not already),
        "alreadyReviewed": bool(already),
    })


@require_POST
def image_book_search(request):
    uploads = request.FILES.getlist("image")
    if len(uploads) != 1 or not uploads[0].name:
        return JsonResponse({"error": "Upload exactly one file in the 'image' field."}, status=400)
    upload = uploads[0]
    if upload.size > 9 * 1024 * 1024:
        return JsonResponse({"error": "Image must not exceed 9 MiB."}, status=413)

    try:
        ocr_result = recognize_cover(upload)
    except OCRServiceError as error:
        status = error.status_code if error.status_code in (400, 413, 415, 504) else 502
        return JsonResponse({"error": error.message}, status=status)

    title = ocr_result["title_estimate"].strip()
    if not title:
        title = ocr_result.get("text", "").strip()
    books = Book.objects.filter(is_active=True).values(
        "id", "title", "subtitle", "isbn", "cover_image_url"
    )
    matches = rank_book_matches(title, books)
    for match in matches:
        match["url"] = reverse("book_detail", args=(match["id"],))
    return JsonResponse({
        "title_estimate": ocr_result["title_estimate"],
        "matches": matches,
    })


@role_required("CUSTOMER")
def cart_view(request):
    customer = get_current_customer(request)
    items = CartItem.objects.filter(customer=customer).select_related("book").order_by("created_at")
    lines = []
    subtotal = Decimal("0")
    count = 0
    for item in items:
        stock = stock_for(item.book)
        line_total = item.book.list_price * item.quantity
        lines.append({"book": item.book, "quantity": item.quantity, "stock": stock, "line_total": line_total})
        subtotal += line_total
        count += item.quantity
    return render(request, "cart/index.html", {"lines": lines, "subtotal": subtotal, "count": count})


@role_required("CUSTOMER")
@require_POST
def cart_add(request):
    customer = get_current_customer(request)
    book = get_object_or_404(Book, pk=request.POST.get("bookId"), is_active=True)
    try:
        quantity = int(request.POST.get("quantity", 1))
    except ValueError:
        quantity = 0
    if quantity < 1 or quantity > 99:
        add_flash(request, "Quantity must be between 1 and 99", "error")
        return redirect("/cart")
    stock = stock_for(book)
    item = CartItem.objects.filter(customer=customer, book=book).first()
    current = item.quantity if item else 0
    if current + quantity > stock:
        add_flash(request, "Not enough stock", "error")
        return redirect("/cart")
    if item:
        item.quantity = current + quantity
        item.save(update_fields=["quantity", "updated_at"])
    else:
        CartItem.objects.create(customer=customer, book=book, quantity=quantity)
    add_flash(request, "Book added to your cart.")
    return redirect("/cart")


@role_required("CUSTOMER")
@require_POST
def cart_update(request):
    customer = get_current_customer(request)
    book = get_object_or_404(Book, pk=request.POST.get("bookId"))
    try:
        quantity = int(request.POST.get("quantity", 0))
    except ValueError:
        quantity = 0
    item = CartItem.objects.filter(customer=customer, book=book).first()
    if not item:
        add_flash(request, "This item is not in your cart", "error")
        return redirect("/cart")
    if quantity <= 0:
        item.delete()
    elif quantity > 99:
        add_flash(request, "Maximum quantity is 99", "error")
        return redirect("/cart")
    elif quantity > stock_for(book):
        add_flash(request, "Quantity exceeds available stock", "error")
        return redirect("/cart")
    else:
        item.quantity = quantity
        item.save(update_fields=["quantity", "updated_at"])
    add_flash(request, "Cart updated.")
    return redirect("/cart")


@role_required("CUSTOMER")
@require_POST
def cart_remove(request):
    customer = get_current_customer(request)
    CartItem.objects.filter(customer=customer, book_id=request.POST.get("bookId")).delete()
    add_flash(request, "Cart updated.")
    return redirect("/cart")


@role_required("CUSTOMER")
def wishlist_view(request):
    customer = get_current_customer(request)
    items = WishlistItem.objects.filter(customer=customer).select_related("book").order_by("-created_at")
    return render(request, "wishlist/index.html", {"items": items})


@role_required("CUSTOMER")
@require_POST
def wishlist_add(request, book_id):
    customer = get_current_customer(request)
    book = get_object_or_404(Book, pk=book_id, is_active=True)
    WishlistItem.objects.get_or_create(customer=customer, book=book)
    add_flash(request, "Book added to your wishlist.")
    return redirect("/wishlist")


@role_required("CUSTOMER")
@require_POST
def wishlist_remove(request, book_id):
    customer = get_current_customer(request)
    WishlistItem.objects.filter(customer=customer, book_id=book_id).delete()
    add_flash(request, "Book removed from your wishlist.")
    return redirect("/wishlist")


@role_required("CUSTOMER")
@require_POST
def wishlist_move_to_cart(request, book_id):
    customer = get_current_customer(request)
    book = get_object_or_404(Book, pk=book_id, is_active=True)
    stock = stock_for(book)
    item = CartItem.objects.filter(customer=customer, book=book).first()
    if stock <= (item.quantity if item else 0):
        add_flash(request, "Not enough stock", "error")
    else:
        if item:
            item.quantity += 1
            item.save(update_fields=["quantity", "updated_at"])
        else:
            CartItem.objects.create(customer=customer, book=book, quantity=1)
        WishlistItem.objects.filter(customer=customer, book=book).delete()
        add_flash(request, "Book moved to your cart.")
    return redirect("/wishlist")


@role_required("CUSTOMER")
def checkout_view(request):
    customer = get_current_customer(request)
    items = CartItem.objects.filter(customer=customer).select_related("book")
    if not items.exists():
        add_flash(request, "Your cart is empty", "error")
        return redirect("/cart")
    subtotal = sum((item.book.list_price * item.quantity for item in items), Decimal("0"))
    return render(request, "checkout/index.html", {"subtotal": subtotal})


@role_required("CUSTOMER")
@require_POST
@transaction.atomic
def checkout_submit(request):
    customer = get_current_customer(request)
    items = list(CartItem.objects.filter(customer=customer).select_related("book").select_for_update())
    if not items:
        add_flash(request, "Your cart is empty", "error")
        return redirect("/cart")
    recipient_name = request.POST.get("recipientName", "").strip()
    recipient_phone = request.POST.get("recipientPhone", "").strip()
    shipping_address = request.POST.get("shippingAddress", "").strip()
    shipping_city = request.POST.get("shippingCity", "").strip()
    shipping_postal = request.POST.get("shippingPostal", "").strip()
    shipping_country = request.POST.get("shippingCountry", "").strip() or "Vietnam"
    customer_note = request.POST.get("customerNote", "").strip()
    if not all((recipient_name, recipient_phone, shipping_address, shipping_city)):
        add_flash(request, "Please complete all required shipping fields", "error")
        return redirect("/checkout")
    for item in items:
        if item.quantity > stock_for(item.book):
            add_flash(request, f"Not enough stock for '{item.book.title}'", "error")
            return redirect("/checkout")
    order = SalesOrder.objects.create(
        customer=customer, recipient_name=recipient_name, recipient_phone=recipient_phone,
        shipping_address=shipping_address, shipping_city=shipping_city,
        shipping_postal=shipping_postal, shipping_country=shipping_country,
        customer_note=customer_note, shipping_fee=Decimal("0"), discount_amount=Decimal("0"),
    )
    for item in items:
        inventory = BookInventory.objects.select_for_update().get(book=item.book)
        inventory.quantity_on_hand -= item.quantity
        inventory.save(update_fields=["quantity_on_hand", "updated_at"])
        OrderDetail.objects.create(order=order, book=item.book, quantity=item.quantity,
                                   unit_price=item.book.list_price)
    CartItem.objects.filter(customer=customer).delete()
    AuditLog.objects.create(customer=customer, action="CREATE", entity_name="Order", entity_id=order.pk)
    add_flash(request, f"Order placed successfully. Order #{order.pk}")
    return redirect(f"/my/orders/{order.pk}")


@role_required("CUSTOMER")
def my_orders(request):
    customer = get_current_customer(request)
    orders = SalesOrder.objects.filter(customer=customer).order_by("-order_date")
    page = Paginator(orders, 10).get_page(request.GET.get("page", 1))
    return render(request, "order/list.html", {"orders": page})


@role_required("CUSTOMER")
def my_order_detail(request, order_id):
    customer = get_current_customer(request)
    order = get_object_or_404(SalesOrder, pk=order_id, customer=customer)
    details = OrderDetail.objects.filter(order=order).select_related("book")
    return render(request, "order/detail.html", {"order": order, "details": details})


@role_required("CUSTOMER")
@require_POST
@transaction.atomic
def cancel_my_order(request, order_id):
    customer = get_current_customer(request)
    order = SalesOrder.objects.select_for_update().get(pk=order_id, customer=customer)
    if order.order_status != "Pending":
        add_flash(request, "Only pending orders can be cancelled", "error")
        return redirect(f"/my/orders/{order.pk}")
    for detail in OrderDetail.objects.filter(order=order).select_for_update():
        inventory = BookInventory.objects.select_for_update().get(book=detail.book)
        inventory.quantity_on_hand += detail.quantity
        inventory.save(update_fields=["quantity_on_hand", "updated_at"])
    order.order_status = "Cancelled"
    order.save(update_fields=["order_status"])
    AuditLog.objects.create(customer=customer, action="STATUS", entity_name="Order", entity_id=order.pk)
    add_flash(request, "Order cancelled and stock restored.")
    return redirect(f"/my/orders/{order.pk}")


@role_required("CUSTOMER")
def purchased_books(request):
    customer = get_current_customer(request)
    books = Book.objects.filter(orderdetail__order__customer=customer,
                                orderdetail__order__order_status="Delivered").distinct()
    return render(request, "order/purchased.html", {"books": books})


@role_required("CUSTOMER")
def profile_view(request):
    customer = get_current_customer(request)
    return render(request, "profile/index.html", {"account": customer})


@role_required("CUSTOMER")
@require_POST
def profile_update(request):
    customer = get_current_customer(request)
    customer.first_name = request.POST.get("firstName", "").strip()
    customer.last_name = request.POST.get("lastName", "").strip()
    customer.phone = request.POST.get("phone", "").strip() or None
    customer.save(update_fields=["first_name", "last_name", "phone", "updated_at"])
    request.session["full_name"] = customer.full_name
    AuditLog.objects.create(customer=customer, action="UPDATE", entity_name="Customer", entity_id=customer.pk)
    add_flash(request, "Profile updated.")
    return redirect("/profile")


@role_required("CUSTOMER")
def password_view(request):
    return render(request, "profile/password.html")


@role_required("CUSTOMER")
@require_POST
def password_update(request):
    customer = get_current_customer(request)
    current = request.POST.get("currentPassword", "")
    new_password = request.POST.get("newPassword", "")
    confirm = request.POST.get("confirmPassword", "")
    if not check_password(current, customer.password_hash):
        add_flash(request, "Current password is incorrect", "error")
        return redirect("/profile/password")
    if len(new_password) < 8 or new_password != confirm:
        add_flash(request, "New password must be at least 8 characters and passwords must match", "error")
        return redirect("/profile/password")
    customer.password_hash = hash_password(new_password)
    customer.save(update_fields=["password_hash", "updated_at"])
    AuditLog.objects.create(customer=customer, action="UPDATE", entity_name="Customer", entity_id=customer.pk)
    add_flash(request, "Password changed.")
    return redirect("/profile")


@role_required("CUSTOMER")
@require_POST
@transaction.atomic
def review_create(request, book_id):
    customer = get_current_customer(request)
    delivered = SalesOrder.objects.filter(customer=customer, order_status="Delivered",
                                          orderdetail__book_id=book_id).exists()
    if not delivered:
        add_flash(request, "Only customers who have received this book can review it", "error")
        return redirect(f"/books/{book_id}")
    try:
        rating = int(request.POST.get("rating", 0))
    except ValueError:
        rating = 0
    if rating < 1 or rating > 5:
        add_flash(request, "Rating must be between 1 and 5", "error")
        return redirect(f"/books/{book_id}")
    if Review.objects.filter(customer=customer, book_id=book_id).exists():
        add_flash(request, "You have already reviewed this book", "error")
        return redirect(f"/books/{book_id}")
    Review.objects.create(customer=customer, book_id=book_id, rating=rating,
                          comment=request.POST.get("comment", "").strip())
    AuditLog.objects.create(customer=customer, action="CREATE", entity_name="Review", entity_id=book_id)
    add_flash(request, "Review submitted.")
    return redirect("/my/reviews")


@role_required("CUSTOMER")
def my_reviews(request):
    customer = get_current_customer(request)
    reviews = Review.objects.filter(customer=customer).select_related("book")
    return render(request, "review/my.html", {"reviews": reviews})


@role_required("CUSTOMER")
@require_POST
def review_update(request, review_id):
    customer = get_current_customer(request)
    review = get_object_or_404(Review, pk=review_id, customer=customer)
    try:
        review.rating = int(request.POST.get("rating", 0))
    except ValueError:
        review.rating = 0
    if review.rating < 1 or review.rating > 5:
        add_flash(request, "Rating must be between 1 and 5", "error")
        return redirect("/my/reviews")
    review.comment = request.POST.get("comment", "").strip()
    review.save(update_fields=["rating", "comment", "updated_at"])
    add_flash(request, "Review updated.")
    return redirect("/my/reviews")


@role_required("CUSTOMER")
@require_POST
def review_delete(request, review_id):
    customer = get_current_customer(request)
    Review.objects.filter(pk=review_id, customer=customer).delete()
    add_flash(request, "Review deleted.")
    return redirect("/my/reviews")


@role_required("MANAGER", "ADMIN")
def manager_orders(request):
    orders = SalesOrder.objects.all().select_related("customer").order_by("-order_date")
    status = request.GET.get("status")
    if status:
        orders = orders.filter(order_status=status)
    customer_query = request.GET.get("customer")
    if customer_query:
        orders = orders.filter(Q(customer__email__icontains=customer_query) |
                               Q(customer__first_name__icontains=customer_query) |
                               Q(customer__last_name__icontains=customer_query))
    page = Paginator(orders, 20).get_page(request.GET.get("page", 1))
    return render(request, "manager/orders.html", {
        "orders": page, "statuses": [choice[0] for choice in SalesOrder.STATUS_CHOICES],
        "status": status,
    })


@role_required("MANAGER", "ADMIN")
def manager_order_detail(request, order_id):
    order = get_object_or_404(SalesOrder, pk=order_id)
    details = OrderDetail.objects.filter(order=order).select_related("book")
    return render(request, "manager/order-detail.html", {
        "order": order, "details": details,
        "statuses": [choice[0] for choice in SalesOrder.STATUS_CHOICES],
    })


@role_required("MANAGER", "ADMIN")
@require_POST
@transaction.atomic
def manager_order_status(request, order_id):
    order = SalesOrder.objects.select_for_update().get(pk=order_id)
    next_status = request.POST.get("status")
    current = order.order_status
    allowed = {
        "Pending": ("Confirmed", "Cancelled"),
        "Confirmed": ("Processing", "Cancelled"),
        "Processing": ("Shipped", "Cancelled"),
        "Shipped": ("Delivered", "Returned"),
    }
    if next_status not in allowed.get(current, ()) and next_status != current:
        add_flash(request, f"Cannot change status from {current}", "error")
        return redirect(f"/manager/orders/{order.pk}")
    if next_status == "Cancelled" and current != "Cancelled":
        for detail in OrderDetail.objects.filter(order=order):
            inventory = BookInventory.objects.select_for_update().get(book=detail.book)
            inventory.quantity_on_hand += detail.quantity
            inventory.save(update_fields=["quantity_on_hand", "updated_at"])
    order.order_status = next_status
    if next_status == "Delivered":
        from django.utils import timezone
        order.completed_at = timezone.now()
    order.save(update_fields=["order_status", "completed_at"])
    add_flash(request, "Order status updated.")
    return redirect(f"/manager/orders/{order.pk}")


@role_required("MANAGER", "ADMIN")
def manager_books(request):
    books = Book.objects.all().select_related("category", "publisher").order_by("title")
    page = Paginator(books, 20).get_page(request.GET.get("page", 1))
    return render(request, "manager/books.html", {"books": page})


@role_required("MANAGER", "ADMIN")
def manager_book_form(request, book_id=None):
    book = get_object_or_404(Book, pk=book_id) if book_id else None
    if request.method == "POST":
        isbn = request.POST.get("isbn", "").strip() or None
        if isbn and Book.objects.filter(isbn__iexact=isbn).exclude(pk=book_id).exists():
            add_flash(request, "ISBN is already used by another book", "error")
        else:
            fields = {
                "title": request.POST.get("title", "").strip(),
                "isbn": isbn,
                "subtitle": request.POST.get("subtitle", "").strip() or None,
                "description": request.POST.get("description", "").strip() or None,
                "category_id": request.POST.get("categoryId"),
                "publisher_id": request.POST.get("publisherId"),
                "publication_date": request.POST.get("publicationDate") or None,
                "edition": request.POST.get("edition", "").strip() or None,
                "language": request.POST.get("language", "Vietnamese").strip(),
                "page_count": request.POST.get("pageCount") or None,
                "format": request.POST.get("format", "").strip() or None,
                "list_price": request.POST.get("listPrice", "0"),
                "weight_grams": request.POST.get("weightGrams") or None,
                "is_active": True,
            }
            if book:
                for key, value in fields.items():
                    setattr(book, key, value)
                book.save()
            else:
                book = Book.objects.create(**fields)
            quantity = int(request.POST.get("quantityOnHand", 0))
            inventory = BookInventory.objects.filter(book=book).first()
            if inventory:
                inventory.quantity_on_hand = quantity
                inventory.save(update_fields=["quantity_on_hand", "updated_at"])
            else:
                BookInventory.objects.create(book=book, quantity_on_hand=quantity)
            cover = request.FILES.get("coverImage")
            if cover:
                from django.conf import settings
                import os
                os.makedirs(settings.MEDIA_ROOT, exist_ok=True)
                safe_name = cover.name.replace("/", "_").replace("\\", "_")
                path = settings.MEDIA_ROOT / safe_name
                with open(path, "wb+") as destination:
                    for chunk in cover.chunks():
                        destination.write(chunk)
                book.cover_image_url = f"/uploads/{safe_name}"
                book.save(update_fields=["cover_image_url"])
            BookAuthor.objects.filter(book=book).delete()
            for index, author_id in enumerate(request.POST.getlist("authorIds"), 1):
                if Author.objects.filter(pk=author_id).exists():
                    BookAuthor.objects.create(book=book, author_id=author_id, author_order=index)
            add_flash(request, "Book saved.")
            return redirect("/manager/books")
    selected_authors = BookAuthor.objects.filter(book=book).values_list("author_id", flat=True) if book else []
    return render(request, "manager/book-form.html", {
        "book": book, "categories": Category.objects.all(), "publishers": Publisher.objects.all(),
        "authors": Author.objects.all(), "selectedAuthors": list(selected_authors),
    })


@role_required("MANAGER", "ADMIN")
@require_POST
def manager_book_delete(request, book_id):
    book = get_object_or_404(Book, pk=book_id)
    book.is_active = False
    book.save(update_fields=["is_active", "updated_at"])
    add_flash(request, "Book deactivated.")
    return redirect("/manager/books")


@role_required("MANAGER", "ADMIN")
def manager_categories(request):
    return render(request, "manager/categories.html", {"items": Category.objects.all()})


@role_required("MANAGER", "ADMIN")
@require_POST
def manager_category_save(request, category_id=None):
    name = request.POST.get("name", "").strip()
    description = request.POST.get("description", "").strip()
    if not name:
        add_flash(request, "Category name is required", "error")
        return redirect("/manager/categories")
    if category_id:
        category = get_object_or_404(Category, pk=category_id)
        category.name = name
        category.description = description
        category.save(update_fields=["name", "description"])
    else:
        Category.objects.create(name=name, description=description)
    add_flash(request, "Category saved.")
    return redirect("/manager/categories")


@role_required("MANAGER", "ADMIN")
@require_POST
def manager_category_delete(request, category_id):
    Category.objects.filter(pk=category_id).delete()
    add_flash(request, "Category deleted.")
    return redirect("/manager/categories")


@role_required("MANAGER", "ADMIN")
def manager_authors(request):
    return render(request, "manager/authors.html", {"items": Author.objects.all()})


@role_required("MANAGER", "ADMIN")
@require_POST
def manager_author_save(request, author_id=None):
    values = {
        "first_name": request.POST.get("firstName", "").strip(),
        "last_name": request.POST.get("lastName", "").strip(),
        "biography": request.POST.get("biography", "").strip() or None,
        "country": request.POST.get("country", "").strip() or None,
    }
    if author_id:
        author = get_object_or_404(Author, pk=author_id)
        for key, value in values.items():
            setattr(author, key, value)
        author.save()
    else:
        Author.objects.create(**values)
    add_flash(request, "Author saved.")
    return redirect("/manager/authors")


@role_required("MANAGER", "ADMIN")
@require_POST
def manager_author_delete(request, author_id):
    Author.objects.filter(pk=author_id).delete()
    add_flash(request, "Author deleted.")
    return redirect("/manager/authors")


@role_required("MANAGER", "ADMIN")
def manager_publishers(request):
    return render(request, "manager/publishers.html", {"items": Publisher.objects.all()})


@role_required("MANAGER", "ADMIN")
@require_POST
def manager_publisher_save(request, publisher_id=None):
    values = {
        "name": request.POST.get("name", "").strip(),
        "email": request.POST.get("email", "").strip() or None,
        "phone": request.POST.get("phone", "").strip() or None,
        "website": request.POST.get("website", "").strip() or None,
        "address_line": request.POST.get("addressLine", "").strip() or None,
        "city": request.POST.get("city", "").strip() or None,
        "country": request.POST.get("country", "").strip() or None,
    }
    if publisher_id:
        publisher = get_object_or_404(Publisher, pk=publisher_id)
        for key, value in values.items():
            setattr(publisher, key, value)
        publisher.save()
    else:
        Publisher.objects.create(**values)
    add_flash(request, "Publisher saved.")
    return redirect("/manager/publishers")


@role_required("MANAGER", "ADMIN")
@require_POST
def manager_publisher_delete(request, publisher_id):
    Publisher.objects.filter(pk=publisher_id).delete()
    add_flash(request, "Publisher deleted.")
    return redirect("/manager/publishers")


def recommendations_api(request):
    customer = get_current_customer(request)
    books = Book.objects.filter(is_active=True).order_by("-created_at")[:8]
    if customer:
        viewed = ViewHistory.objects.filter(customer=customer).values_list("book_id", flat=True).order_by("-viewed_at")[:20]
        if viewed:
            books = Book.objects.filter(is_active=True).exclude(pk__in=viewed).order_by("-created_at")[:8]
    data = []
    for book in books:
        data.append({
            "id": book.pk,
            "title": book.title,
            "coverImageUrl": book.cover_image_url,
            "categoryName": book.category.name,
            "price": str(book.list_price),
            "availableStock": stock_for(book),
        })
    return JsonResponse(data, safe=False)


@role_required("ADMIN")
def admin_users(request):
    customers = list(Customer.objects.all().order_by("email"))
    employees = list(Employee.objects.all().order_by("email"))
    lock_emails = dict(LoginLock.objects.values_list("email", "locked_until"))
    users = [{"account_type": "CUSTOMER", "account_id": item.pk, "email": item.email,
              "full_name": item.full_name, "role": "CUSTOMER", "is_active": item.is_active,
              "locked_until": lock_emails.get(item.email)} for item in customers]
    users += [{"account_type": "EMPLOYEE", "account_id": item.pk, "email": item.email,
               "full_name": item.full_name, "role": item.role, "is_active": item.is_active,
               "locked_until": lock_emails.get(item.email)} for item in employees]
    return render(request, "admin/users/list.html", {"users": users})


@role_required("ADMIN")
@require_POST
def admin_user_lock(request, account_type, account_id):
    model = Customer if account_type == "C" else Employee
    account = get_object_or_404(model, pk=account_id)
    account.is_active = False
    account.save(update_fields=["is_active", "updated_at"])
    AuditLog.objects.create(employee=Employee.objects.filter(pk=request.session["account_id"]).first(),
                            action="STATUS", entity_name="Account", entity_id=account.pk)
    add_flash(request, "Account locked.")
    return redirect("/admin/users")


@role_required("ADMIN")
@require_POST
def admin_employee_role(request, employee_id):
    employee = get_object_or_404(Employee, pk=employee_id)
    role = request.POST.get("role")
    if role not in ("MANAGER", "ADMIN"):
        add_flash(request, "Invalid role", "error")
        return redirect("/admin/users")
    employee.role = role
    employee.save(update_fields=["role", "updated_at"])
    add_flash(request, "Employee role changed.")
    return redirect("/admin/users")


@role_required("ADMIN")
def admin_audit(request):
    logs = AuditLog.objects.all().select_related("employee", "customer").order_by("-created_at")
    page = Paginator(logs, 50).get_page(request.GET.get("page", 1))
    return render(request, "admin/audit.html", {"logs": page})


@role_required("ADMIN")
def admin_reports(request):
    from django.utils import timezone
    from datetime import datetime
    rows = (OrderDetail.objects.filter(order__order_status__in=("Delivered", "Processing", "Shipped", "Confirmed"))
            .values("book__category__name")
            .annotate(units=Sum("quantity"), revenue=Sum(django_models.F("quantity") * django_models.F("unit_price")))
            .order_by("-units"))
    categories = Category.objects.all()
    total_units = sum(row["units"] or 0 for row in rows)
    total_revenue = sum(row["revenue"] or Decimal("0") for row in rows)
    low_stock = BookInventory.objects.filter(quantity_on_hand__lte=django_models.F("reorder_level")).select_related("book")
    return render(request, "admin/reports.html", {
        "categories": categories, "rows": rows, "bestSelling": list(rows[:5]),
        "slowSelling": list(reversed(list(rows))[:5]),
        "totalUnits": total_units, "totalRevenue": total_revenue,
        "lowStockBooks": low_stock, "from": request.GET.get("from", timezone.now().date().replace(day=1)),
        "to": request.GET.get("to", timezone.now().date()),
    })


@role_required("ADMIN")
def admin_reports_export(request):
    rows = (OrderDetail.objects.filter(order__order_status__in=("Delivered", "Processing", "Shipped", "Confirmed"))
            .values("book__category__name")
            .annotate(units=Sum("quantity"), revenue=Sum(django_models.F("quantity") * django_models.F("unit_price")))
            .order_by("-units"))
    workbook = Workbook()
    sheet = workbook.active
    sheet.title = "Sales by category"
    sheet.append(["Category", "Units sold", "Revenue (VND)"])
    for row in rows:
        sheet.append([row["book__category__name"], row["units"], float(row["revenue"] or 0)])
    response = HttpResponse(content_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    response["Content-Disposition"] = 'attachment; filename="sales-report.xlsx"'
    workbook.save(response)
    return response
