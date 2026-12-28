from django.db.models import F
from django.utils import timezone

from .models import BookInventory, OrderDetail


def cancel_order(order):
    """Return the books to stock and cancel. Call in a transaction with the order row locked."""
    for detail in OrderDetail.objects.filter(order=order).order_by("book_id"):
        BookInventory.objects.filter(book_id=detail.book_id).update(
            quantity_on_hand=F("quantity_on_hand") + detail.quantity, updated_at=timezone.now())
    order.order_status = "Cancelled"
    order.save(update_fields=["order_status"])
