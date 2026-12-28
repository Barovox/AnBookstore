import os
from pathlib import Path
from urllib.parse import urlparse

from .env import load_env

BASE_DIR = Path(__file__).resolve().parent.parent
load_env(BASE_DIR / ".env", BASE_DIR.parent / ".env")

SECRET_KEY = os.getenv("DJANGO_SECRET_KEY", "development-only-change-this-secret")
DEBUG = os.getenv("DJANGO_DEBUG", "true").lower() == "true"
ALLOWED_HOSTS = [h.strip() for h in os.getenv("ALLOWED_HOSTS", "*").split(",") if h.strip()]

# OCR runs inside this process; see ocr/service.py.
OCR_DETECTOR = os.getenv("OCR_DETECTOR", "paddle")
OCR_DEVICE = os.getenv("OCR_DEVICE", "cpu")
OCR_MODEL_DIR = Path(os.getenv("OCR_MODEL_DIR", str(BASE_DIR / "ocr_models")))
OCR_YOLO_WEIGHTS = os.getenv("OCR_YOLO_WEIGHTS", "")
OCR_MAX_PENDING = int(os.getenv("OCR_MAX_PENDING", "3"))
OCR_PRELOAD = os.getenv("OCR_PRELOAD", "false").lower() == "true"

DATA_UPLOAD_MAX_MEMORY_SIZE = 10 * 1024 * 1024

INSTALLED_APPS = [
    "django.contrib.admin",
    "django.contrib.auth",
    "django.contrib.contenttypes",
    "django.contrib.sessions",
    "django.contrib.messages",
    "django.contrib.staticfiles",
    "rest_framework",
    "ocr",
    "store",
]

MIDDLEWARE = [
    "django.middleware.security.SecurityMiddleware",
    "whitenoise.middleware.WhiteNoiseMiddleware",
    "django.contrib.sessions.middleware.SessionMiddleware",
    "django.middleware.common.CommonMiddleware",
    "django.middleware.csrf.CsrfViewMiddleware",
    "django.contrib.auth.middleware.AuthenticationMiddleware",
    "django.contrib.messages.middleware.MessageMiddleware",
    "django.middleware.clickjacking.XFrameOptionsMiddleware",
    "store.middleware.AccountStatusMiddleware",
    "store.middleware.SecurityHeadersMiddleware",
]

ROOT_URLCONF = "bookstore_project.urls"
TEMPLATES = [
    {
        "BACKEND": "django.template.backends.django.DjangoTemplates",
        "DIRS": [BASE_DIR / "templates"],
        "APP_DIRS": True,
        "OPTIONS": {
            "context_processors": [
                "django.template.context_processors.request",
                "django.contrib.messages.context_processors.messages",
                "django.contrib.auth.context_processors.auth",
            ],
        },
    },
]

WSGI_APPLICATION = "bookstore_project.wsgi.application"

db_url = os.getenv("DB_URL", "")
if db_url.startswith("jdbc:postgresql://"):
    db_url = db_url[len("jdbc:"):]
if db_url.startswith("postgresql://") or db_url.startswith("postgres://"):
    parsed = urlparse(db_url)
    DATABASES = {
        "default": {
            "ENGINE": "django.db.backends.postgresql",
            "NAME": parsed.path.lstrip("/") or os.getenv("DB_NAME", "postgres"),
            "USER": os.getenv("DB_USERNAME", parsed.username or ""),
            "PASSWORD": os.getenv("DB_PASSWORD", parsed.password or ""),
            "HOST": parsed.hostname or "",
            "PORT": str(parsed.port or 5432),
            "OPTIONS": {"sslmode": "require" if "sslmode=require" in db_url else "prefer",
                        "options": "-c search_path=bookstore,public"},
        }
    }
else:
    DATABASES = {
        "default": {
            "ENGINE": "django.db.backends.sqlite3",
            "NAME": BASE_DIR / "db.sqlite3",
        }
    }

LANGUAGE_CODE = "en-us"
TIME_ZONE = os.getenv("APP_TIME_ZONE", "Asia/Ho_Chi_Minh")
USE_I18N = True
USE_TZ = True

STATIC_URL = "/static/"
STATICFILES_DIRS = [BASE_DIR / "static"]
STATIC_ROOT = BASE_DIR / "staticfiles"

MEDIA_URL = "/uploads/covers/"
MEDIA_ROOT = Path(os.getenv("APP_FILE_STORAGE_COVERS_DIR", str(BASE_DIR / "uploads" / "covers")))

REST_FRAMEWORK = {
    # Sign-in uses the application's own session keys, not django.contrib.auth.
    "DEFAULT_AUTHENTICATION_CLASSES": [],
    "DEFAULT_PERMISSION_CLASSES": ["rest_framework.permissions.AllowAny"],
    "DEFAULT_RENDERER_CLASSES": ["rest_framework.renderers.JSONRenderer"],
    "DEFAULT_THROTTLE_RATES": {"ocr": os.getenv("OCR_RATE_LIMIT", "20/min")},
    "EXCEPTION_HANDLER": "store.api.errors.api_exception_handler",
}

# BookAuthor and OrderDetail map composite-key tables; see store/models.py.
SILENCED_SYSTEM_CHECKS = ["fields.W342"]

TEST_RUNNER = "bookstore_project.test_runner.BookstoreTestRunner"
DEFAULT_AUTO_FIELD = "django.db.models.BigAutoField"
SESSION_COOKIE_HTTPONLY = True
SESSION_COOKIE_SAMESITE = "Lax"
SESSION_COOKIE_AGE = 30 * 60
CSRF_COOKIE_SAMESITE = "Lax"

