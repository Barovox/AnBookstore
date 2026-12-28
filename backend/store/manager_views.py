from datetime import datetime, time, timedelta

from django.contrib import messages
from django.db import transaction
from django.db.models import DecimalField, Exists, ExpressionWrapper, F, OuterRef, Q, Sum, Value
from django.db.models.functions import Coalesce, Concat
from django.http import Http404
from django.shortcuts import get_object_or_404, redirect, render
from django.utils import timezone
from django.views.decorators.http import require_POST

from .audit import audit
from .auth import role_required
from .covers import store_cover
from .forms import AuthorForm, BookForm, CategoryForm, OrderFilterForm, PublisherForm
from .models import Author, Book, BookAuthor, BookInventory, Category, OrderDetail, Publisher, SalesOrder
from .orders import cancel_order
from .views import paginate

manager_only = role_required("MANAGER", "ADMIN")

NEXT_STATUSES = {
    "Pending": ("Confirmed", "Cancelled"),
    "Confirmed": ("Processing", "Cancelled"),
    "Processing": ("Shipped", "Cancelled"),
    "Shipped": ("Delivered", "Returned"),
}


def midnight(day):
    return timezone.make_aware(datetime.combine(day, time.min))


# --- Orders ------------------------------------------------------------------

@manager_only
def orders(request):
    form = OrderFilterForm(request.GET)
    if not form.is_valid():
        return render(request, "error.html", {"error": form.first_error()}, status=400)
    filters = form.cleaned_data
    items = SalesOrder.objects.select_related("customer").order_by("-order_date", "-pk")
    if filters["status"]:
        items = items.filter(order_status=filters["status"])
    if filters["from"]:
        items = items.filter(order_date__gte=midnight(filters["from"]))
    if filters["to"]:
        items = items.filter(order_date__lt=midnight(filters["to"] + timedelta(days=1)))
    if filters["customer"]:
        items = items.annotate(
            customer_name=Concat("customer__last_name", Value(" "), "customer__first_name"),
        ).filter(Q(customer__email__icontains=filters["customer"]) | Q(customer_name__icontains=filters["customer"]))
    if filters["min"] is not None or filters["max"] is not None:
        money = DecimalField(max_digits=16, decimal_places=2)
        lines = Sum(ExpressionWrapper(
            F("orderdetail__quantity") * F("orderdetail__unit_price")
            * (100 - F("orderdetail__discount_percent")) / 100, output_field=money))
        items = items.annotate(total=ExpressionWrapper(
            Coalesce(lines, Value(0), output_field=money) + F("shipping_fee") - F("discount_amount"),
            output_field=money))
        if filters["min"] is not None:
            items = items.filter(total__gte=filters["min"])
        if filters["max"] is not None:
            items = items.filter(total__lte=filters["max"])
    return render(request, "manager/orders.html", {"form": form, "orders": paginate(request, items, 20)})


@manager_only
def order_detail(request, order_id):
    order = get_object_or_404(SalesOrder.objects.select_related("customer"), pk=order_id)
    return render(request, "manager/order-detail.html", {
        "order": order,
        "details": OrderDetail.objects.filter(order=order).select_related("book").order_by("book__title"),
        "statuses": NEXT_STATUSES.get(order.order_status, ()),
    })


@manager_only
@require_POST
@transaction.atomic
def order_status(request, order_id):
    order = get_object_or_404(SalesOrder.objects.select_for_update(), pk=order_id)
    status = request.POST.get("status")
    if status not in NEXT_STATUSES.get(order.order_status, ()):
        messages.error(request, f"Cannot change status from {order.order_status} to {status}")
        return redirect("manager_order_detail", order_id)
    if status == "Cancelled":
        cancel_order(order)
    else:
        order.order_status = status
        if status == "Delivered":
            order.completed_at = timezone.now()
        order.save(update_fields=["order_status", "completed_at"])
    audit(request, "STATUS", "Order", order.pk)
    messages.success(request, "Order status updated.")
    return redirect("manager_order_detail", order_id)


# --- Books -------------------------------------------------------------------

@manager_only
def books(request):
    query = request.GET.get("q", "").strip()
    items = Book.objects.select_related("category", "bookinventory").prefetch_related("bookauthor_set__author")
    if query:
        items = items.filter(
            Q(title__icontains=query) | Q(isbn__icontains=query) |
            Exists(BookAuthor.objects.filter(book=OuterRef("pk")).filter(
                Q(author__first_name__icontains=query) | Q(author__last_name__icontains=query))))
    return render(request, "manager/books.html", {
        "books": paginate(request, items.order_by("-created_at", "-pk"), 20), "q": query})


def save_authors(book, chosen):
    """Keep the order of authors already on the book; append the new ones."""
    current = list(BookAuthor.objects.filter(book=book).order_by("author_order")
                   .values_list("author_id", "contribution"))
    contributions = dict(current)
    ordered = [pk for pk, _ in current if pk in chosen] + [pk for pk in chosen if pk not in contributions]
    BookAuthor.objects.filter(book=book).delete()
    BookAuthor.objects.bulk_create([
        BookAuthor(book=book, author_id=pk, author_order=order, contribution=contributions.get(pk, "Author"))
        for order, pk in enumerate(ordered, 1)])


@manager_only
def book_form(request, book_id=None):
    book = get_object_or_404(Book, pk=book_id) if book_id else None
    form = BookForm(request.POST or None, request.FILES or None, book=book)
    cover_url = None
    if form.is_valid() and form.cleaned_data["coverImage"]:
        try:
            cover_url = store_cover(form.cleaned_data["coverImage"])
        except ValueError as error:
            form.add_error("coverImage", str(error))
    if form.is_valid():
        saved = book or Book()
        for name, column in BookForm.COLUMNS.items():
            setattr(saved, column, form.cleaned_data[name])
        if cover_url:
            saved.cover_image_url = cover_url
        with transaction.atomic():
            saved.save()
            BookInventory.objects.update_or_create(
                book=saved, defaults={"quantity_on_hand": form.cleaned_data["quantityOnHand"]})
            save_authors(saved, [author.pk for author in form.cleaned_data["authorIds"]])
            audit(request, "UPDATE" if book else "CREATE", "Book", saved.pk)
        messages.success(request, "Book updated." if book else "Book added.")
        return redirect("manager_books")
    return render(request, "manager/book-form.html", {"form": form, "book": book})


@manager_only
@require_POST
def book_delete(request, book_id):
    book = get_object_or_404(Book, pk=book_id)
    if book.is_active:
        book.is_active = False
        book.save(update_fields=["is_active", "updated_at"])
        audit(request, "DELETE", "Book", book.pk)
    messages.success(request, "Book deactivated.")
    return redirect("manager_books")


# --- Categories, authors, publishers -----------------------------------------

REFERENCES = {
    "categories": (Category, CategoryForm, Category.objects.select_related("parent")),
    "authors": (Author, AuthorForm, Author.objects.all()),
    "publishers": (Publisher, PublisherForm, Publisher.objects.order_by("name")),
}


def reference(kind):
    if kind not in REFERENCES:
        raise Http404
    return REFERENCES[kind]


@manager_only
def references(request, kind, item_id=None):
    model, form_class, items = reference(kind)
    editing = get_object_or_404(model, pk=item_id) if item_id else None
    form = form_class(request.POST or None, instance=editing)
    if form.is_valid():
        with transaction.atomic():
            saved = form.save()
            audit(request, "UPDATE" if editing else "CREATE", model.__name__, saved.pk)
        messages.success(request, f"{model.__name__} saved.")
        return redirect("manager_references", kind)
    return render(request, f"manager/{kind}.html", {
        "items": items.all(), "form": form, "editing": editing, "kind": kind})


@manager_only
@require_POST
def reference_delete(request, kind, item_id):
    model = reference(kind)[0]
    item = get_object_or_404(model, pk=item_id)
    name = model.__name__
    links = {"categories": Book.objects.filter(category_id=item_id),
             "authors": BookAuthor.objects.filter(author_id=item_id),
             "publishers": Book.objects.filter(publisher_id=item_id)}[kind]
    if links.exists():
        messages.error(request, f"Cannot delete this {name.lower()}: books (active or inactive) still use it")
    else:
        with transaction.atomic():
            item.delete()
            audit(request, "DELETE", name, item_id)
        messages.success(request, f"{name} deleted.")
    return redirect("manager_references", kind)
