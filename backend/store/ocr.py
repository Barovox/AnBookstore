import re
import unicodedata
from difflib import SequenceMatcher
from pathlib import Path

import requests
from django.conf import settings


class OCRServiceError(Exception):
    def __init__(self, status_code, message):
        self.status_code = status_code
        self.message = message
        super().__init__(message)


def recognize_cover(upload):
    upload.seek(0)
    try:
        response = requests.post(
            f"{settings.OCR_API_URL.rstrip('/')}/api/v1/ocr",
            files={
                "image": (
                    Path(upload.name).name,
                    upload,
                    getattr(upload, "content_type", None) or "application/octet-stream",
                )
            },
            timeout=settings.OCR_API_TIMEOUT_SECONDS,
        )
    except requests.Timeout as error:
        raise OCRServiceError(504, "The OCR service timed out.") from error
    except requests.RequestException as error:
        raise OCRServiceError(502, "Could not connect to the OCR service.") from error

    try:
        result = response.json()
    except requests.exceptions.JSONDecodeError as error:
        raise OCRServiceError(502, "The OCR service returned invalid JSON.") from error

    if not response.ok:
        error = result.get("error", {}) if isinstance(result, dict) else {}
        if isinstance(error, dict):
            message = error.get("message", "The OCR service rejected the image.")
        else:
            message = "The OCR service rejected the image."
        raise OCRServiceError(response.status_code, message)
    if not isinstance(result, dict) or not isinstance(result.get("title_estimate"), str):
        raise OCRServiceError(502, "The OCR service response is missing title_estimate.")
    return result


def _normalize_title(value):
    value = value.casefold().replace("đ", "d")
    value = unicodedata.normalize("NFKD", value)
    value = "".join(char for char in value if not unicodedata.combining(char))
    return " ".join(re.findall(r"[a-z0-9]+", value))


def rank_book_matches(title, books, limit=5):
    normalized_title = _normalize_title(title)
    if not normalized_title:
        return []

    compact_title = normalized_title.replace(" ", "")
    matches = []
    for book in books:
        book_title = book["title"]
        subtitle = book.get("subtitle") or ""
        normalized_book_title = _normalize_title(book_title)
        normalized_full_title = _normalize_title(f"{book_title} {subtitle}")
        score = max(
            SequenceMatcher(None, compact_title, normalized_book_title.replace(" ", "")).ratio(),
            SequenceMatcher(None, compact_title, normalized_full_title.replace(" ", "")).ratio(),
        )
        matches.append({
            "id": book["id"],
            "title": book_title,
            "isbn": book.get("isbn"),
            "cover_image_url": book.get("cover_image_url"),
            "score": round(score * 100, 1),
        })

    return sorted(matches, key=lambda match: (-match["score"], match["title"]))[:limit]
