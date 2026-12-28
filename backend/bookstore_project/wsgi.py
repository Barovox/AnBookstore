import os
from django.core.wsgi import get_wsgi_application

os.environ.setdefault("DJANGO_SETTINGS_MODULE", "bookstore_project.settings")
application = get_wsgi_application()

from django.conf import settings  # noqa: E402

if settings.OCR_PRELOAD:
    from ocr.service import ocr_service

    ocr_service.preload()
