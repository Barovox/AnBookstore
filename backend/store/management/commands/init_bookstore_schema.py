from pathlib import Path

from django.core.management.base import BaseCommand
from django.db import connection, transaction

SQL_DIR = Path(__file__).resolve().parents[2] / "sql"


class Command(BaseCommand):
    help = "Create the bookstore tables in an empty PostgreSQL database (formerly done by Flyway)."

    def handle(self, *args, **options):
        if connection.vendor != "postgresql":
            if options["verbosity"]:
                self.stdout.write("Skipped: the bookstore schema needs PostgreSQL.")
            return
        with transaction.atomic(), connection.cursor() as cursor:
            cursor.execute("SELECT to_regclass('bookstore.book')")
            if cursor.fetchone()[0]:
                self.stdout.write("The bookstore schema already exists; nothing changed.")
                return
            cursor.execute("CREATE SCHEMA IF NOT EXISTS bookstore")
            for path in sorted(SQL_DIR.glob("V*.sql")):
                cursor.execute(path.read_text(encoding="utf-8"))
                if options["verbosity"]:
                    self.stdout.write(f"Applied {path.name}")
