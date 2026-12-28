from datetime import datetime, time, timedelta

from django.db.models import DecimalField, ExpressionWrapper, F, Sum
from django.utils import timezone

from .models import BookInventory, OrderDetail


def category_sales(start, end, category=None):
    """Units and revenue per category for orders placed in [start, end], both inclusive."""
    def midnight(day):
        return timezone.make_aware(datetime.combine(day, time.min))

    details = OrderDetail.objects.filter(
        order__order_date__gte=midnight(start), order__order_date__lt=midnight(end + timedelta(days=1)),
    ).exclude(order__order_status__in=("Cancelled", "Returned"))
    if category:
        details = details.filter(book__category=category)
    revenue = ExpressionWrapper(
        F("quantity") * F("unit_price") * (100 - F("discount_percent")) / 100,
        output_field=DecimalField(max_digits=16, decimal_places=2))
    return list(details.values(categoryName=F("book__category__name")).annotate(
        units=Sum("quantity"), revenue=Sum(revenue)).order_by("categoryName"))


def low_stock():
    return BookInventory.objects.filter(
        quantity_on_hand__lte=F("reorder_level"),
    ).select_related("book").order_by("quantity_on_hand", "book__title")
