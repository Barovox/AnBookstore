import logging
from datetime import timedelta

from django.core.management.base import BaseCommand, CommandError
from django.db import transaction
from django.utils import timezone

from store.audit import audit
from store.models import SalesOrder
from store.orders import cancel_order

logger = logging.getLogger(__name__)


class Command(BaseCommand):
    help = "Cancel orders that stayed Pending too long and return their books to stock."

    def add_arguments(self, parser):
        parser.add_argument("--hours", type=int, default=24, help="Age limit in hours (default: 24)")
        parser.add_argument("--dry-run", action="store_true", help="Only list the orders")

    def handle(self, *args, hours, dry_run, **options):
        if hours < 1:
            raise CommandError("--hours must be at least 1")
        expired = SalesOrder.objects.filter(
            order_status="Pending", order_date__lt=timezone.now() - timedelta(hours=hours))
        cancelled, failed = 0, []
        for order_id in list(expired.order_by("pk").values_list("pk", flat=True)):
            if dry_run:
                self.stdout.write(f"Would cancel order #{order_id}")
                continue
            try:
                with transaction.atomic():
                    # Check again under the lock: it may have been confirmed or cancelled meanwhile.
                    order = expired.select_for_update().filter(pk=order_id).first()
                    if order:
                        cancel_order(order)
                        audit(None, "STATUS", "Order", order_id)
                        cancelled += 1
            except Exception:  # one bad order must not block the others
                logger.exception("Could not cancel order #%s", order_id)
                failed.append(order_id)
        if not dry_run:
            self.stdout.write(f"Cancelled {cancelled} expired order(s)")
        if failed:
            raise CommandError(f"Could not cancel: {', '.join(f'#{pk}' for pk in failed)}")
