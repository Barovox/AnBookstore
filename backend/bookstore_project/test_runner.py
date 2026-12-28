from django.core.management import call_command
from django.test.runner import DiscoverRunner


class BookstoreTestRunner(DiscoverRunner):
    """Adds the unmanaged bookstore tables, which Django migrations do not create."""

    def setup_databases(self, **kwargs):
        result = super().setup_databases(**kwargs)
        call_command("init_bookstore_schema", verbosity=0)
        return result
