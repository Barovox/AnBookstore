from datetime import timedelta
from decimal import Decimal

from django.core.paginator import Paginator
from django.db import transaction
from django.http import JsonResponse
from django.shortcuts import get_object_or_404, redirect, render
from django.views.decorators.http import require_POST

from .auth import check_password, hash_password, role_required
from .catalog import BookSearchForm, search_books
from .forms import RegisterForm
from .models import (
    AuditLog, Author, Book, BookAuthor, BookInventory, CartItem, Category,
    Customer, Employee, LoginLock, OrderDetail, Publisher, Review, SalesOrder,
    WishlistItem, ViewHistory,
)
from .orders import cancel_order


def get_current_customer(request):
    if request.session.get("account_type") != "CUSTOMER":
        return None
    return Customer.objects.filter(pk=request.session.get("account_id"), is_active=True).first()


def paginate(request, items, size):
    """The page named by ?page= (from 0); a missing or bad number gives the nearest valid page."""
    try:
        number = max(int(request.GET.get("page", 0)), 0)
    except ValueError:
        number = 0
    return Paginator(items, size).get_page(number + 1)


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
    form = RegisterForm(request.POST or None)
    if form.is_valid():
        data = form.cleaned_data
        Customer.objects.create(
            last_name=data["lastName"], first_name=data["firstName"], email=data["email"], phone=data["phone"],
            date_of_birth=data["dateOfBirth"], password_hash=hash_password(data["password"]))
        add_flash(request, "Registration successful! Please log in.", "success")
        return redirect("/login")
    return render(request, "auth/register.html", {"form": form})


def catalog_list(request):
    form = BookSearchForm(request.GET)
    if not form.is_valid():
        return render(request, "error.html", {"error": form.first_error()}, status=400)
    filters = form.cleaned_data
    page = Paginator(search_books(filters), filters["size"]).get_page((filters["page"] or 0) + 1)
    return render(request, "catalog/list.html", {
        "books": page,
        "categories": Category.objects.all(),
        "authors": Author.objects.all(),
        "publishers": Publisher.objects.all(),
        "pageSize": filters["size"],
        "sort": filters["sort"] or "title",
        "search": {name: request.GET.get(name, "") for name in (
            "q", "categoryId", "authorId", "publisherId", "inStock", "minPrice", "maxPrice")},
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
    page = paginate(request, SalesOrder.objects.filter(customer=customer).order_by("-order_date"), 10)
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
    order = get_object_or_404(SalesOrder.objects.select_for_update(), pk=order_id, customer=customer)
    if order.order_status != "Pending":
        add_flash(request, "Only pending orders can be cancelled", "error")
        return redirect(f"/my/orders/{order.pk}")
    cancel_order(order)
    AuditLog.objects.create(customer=customer, action="STATUS", entity_name="Order", entity_id=order.pk)
    add_flash(request, "Order cancelled and stock restored.")
    return redirect(f"/my/orders/{order.pk}")


@role_required("CUSTOMER")
def purchased_books(request):
    customer = get_current_customer(request)
    books = Book.objects.filter(orderdetail__order__customer=customer,
                                orderdetail__order__order_status="Delivered").select_related("category").distinct().order_by("title")
    return render(request, "order/purchased.html", {"books": books})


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


def forbidden(request, exception=None):
    return render(request, "error/403.html", status=403)


def not_found(request, exception=None):
    return render(request, "error/404.html", status=404)


def server_error(request):
    # Without the request: reading the session could fail again if the database is down.
    return render(None, "error/500.html", status=500)
