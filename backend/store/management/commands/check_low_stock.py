from django.core.management.base import BaseCommand

from store.reports import low_stock


class Command(BaseCommand):
    help = "List the books at or below their reorder level."

    def handle(self, *args, **options):
        items = list(low_stock())
        if not items:
            self.stdout.write("Stock check: no books are running low")
            return
        self.stdout.write(self.style.WARNING(f"{len(items)} book(s) at or below their reorder level"))
        for item in items:
            self.stdout.write(f"Low stock: '{item.book.title}' (id={item.book_id}) has "
                              f"{item.quantity_on_hand} left, reorder level {item.reorder_level}")
