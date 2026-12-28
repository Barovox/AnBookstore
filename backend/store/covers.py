import uuid

from django.conf import settings

from ocr.errors import OCRError
from ocr.images import decode_image

MAX_COVER_BYTES = 2 * 1024 * 1024


def store_cover(upload):
    """Validate and save a cover; returns its public URL. Raises ValueError with a user message.

    Only decoded and re-encoded pixels are stored, under a random name, so an upload can
    neither overwrite another cover nor be served as anything but an image.
    """
    if upload.size > MAX_COVER_BYTES:
        raise ValueError("Cover image must not exceed 2 MB")
    try:
        image = decode_image(upload)
    except OCRError as error:
        raise ValueError(error.message) from error
    settings.MEDIA_ROOT.mkdir(parents=True, exist_ok=True)
    name = f"{uuid.uuid4()}.jpg"
    image.save(settings.MEDIA_ROOT / name, "JPEG", quality=90)
    return f"{settings.MEDIA_URL}{name}"
