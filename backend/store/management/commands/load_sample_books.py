from django.conf import settings
from django.core.management.base import BaseCommand, CommandError
from django.db import connection

from store.models import Book


class Command(BaseCommand):
    help = "Load the 50 sample books, only when the catalog is still empty."

    def handle(self, *args, **options):
        if Book.objects.exists():
            self.stdout.write("The catalog already has books; nothing loaded")
            return
        path = settings.BASE_DIR.parent / "database" / "sql" / "sample_books.sql"
        if not path.is_file():
            raise CommandError(f"{path} not found")
        with connection.cursor() as cursor:
            cursor.execute(path.read_text(encoding="utf-8"))
        self.stdout.write(self.style.SUCCESS(f"Loaded {Book.objects.count()} sample books"))
