import os

from django.core.management.base import BaseCommand

from store.auth import hash_password
from store.models import Customer, Employee


class Command(BaseCommand):
    help = ("Create one test account per role, with passwords from TEST_ADMIN_PASSWORD, "
            "TEST_MANAGER_PASSWORD and TEST_CUSTOMER_PASSWORD. Existing accounts are not changed.")

    def handle(self, *args, **options):
        for role in ("ADMIN", "MANAGER", "CUSTOMER"):
            email = f"{role.lower()}@test.com"
            password = os.getenv(f"TEST_{role}_PASSWORD", "")
            if any(model.objects.filter(email__iexact=email).exists() for model in (Customer, Employee)):
                self.stdout.write(f"{email} already exists; not changed")
            elif not password.strip():
                self.stdout.write(self.style.WARNING(f"Skipped {email}: TEST_{role}_PASSWORD is not set"))
            else:
                fields = {"last_name": role.title(), "first_name": "Test", "email": email,
                          "password_hash": hash_password(password)}
                if role == "CUSTOMER":
                    Customer.objects.create(**fields)
                else:
                    Employee.objects.create(role=role, **fields)
                self.stdout.write(self.style.SUCCESS(f"Created {email} ({role})"))
