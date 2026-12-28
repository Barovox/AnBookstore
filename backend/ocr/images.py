import warnings

from PIL import Image, ImageOps, UnidentifiedImageError

from .errors import ImageTooLarge, InvalidImage, UnsupportedImage

IMAGE_FORMATS = {"JPEG", "PNG", "WEBP"}
MAX_IMAGE_PIXELS = 50_000_000  # phones take 12, 24 or 48 megapixel photos
OCR_PIXELS = 12_000_000  # larger photos are scaled down to this before OCR


def decode_image(stream):
    """Validate by content (not by file name) and return an upright RGB image."""
    try:
        with warnings.catch_warnings():
            # The explicit limit below is stricter than Pillow's warning threshold.
            warnings.simplefilter("ignore", Image.DecompressionBombWarning)
            with Image.open(stream) as source:
                if source.format not in IMAGE_FORMATS:
                    raise UnsupportedImage("Upload a JPEG, PNG or WebP image.")
                if source.width * source.height > MAX_IMAGE_PIXELS:
                    raise ImageTooLarge("Image exceeds 50 megapixels.")
                if getattr(source, "is_animated", False):
                    raise UnsupportedImage("Upload a single-frame image.")
                pixels = source.width * source.height
                if pixels > OCR_PIXELS:
                    scale = (OCR_PIXELS / pixels) ** 0.5
                    source.thumbnail((int(source.width * scale), int(source.height * scale)))
                return ImageOps.exif_transpose(source).convert("RGB")
    except Image.DecompressionBombError as error:
        raise ImageTooLarge("Image exceeds 50 megapixels.") from error
    except (UnidentifiedImageError, OSError, ValueError, SyntaxError) as error:
        raise InvalidImage("The uploaded file is not a valid image.") from error
