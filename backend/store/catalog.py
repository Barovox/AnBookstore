"""Catalog search shared by the HTML pages and the REST API."""
import re
import unicodedata

from django import forms
from django.db.models import Avg, Count, Exists, F, OuterRef, Q
from rapidfuzz import fuzz

from .models import Book, BookAuthor, BookInventory

PAGE_SIZES = (10, 20, 50, 100)
# Below this the best match is often wrong. Measured on 89 covers: it flags 82% of the searches
# for a book that is not in the catalog, and 11% of the correct ones.
CONFIDENT_SCORE = 60
SORTS = {
    "title": "title", "title_desc": "-title", "price_asc": "list_price",
    "price_desc": "-list_price", "newest": "-created_at",
    "publication_date": "-publication_date",
}


class BookSearchForm(forms.Form):
    q = forms.CharField(required=False, max_length=255)
    categoryId = forms.IntegerField(required=False, min_value=1)
    authorId = forms.IntegerField(required=False, min_value=1)
    publisherId = forms.IntegerField(required=False, min_value=1)
    minPrice = forms.DecimalField(required=False, min_value=0)
    maxPrice = forms.DecimalField(required=False, min_value=0)
    inStock = forms.ChoiceField(required=False, choices=[("", ""), ("true", "true"), ("false", "false")])
    sort = forms.ChoiceField(required=False, choices=[(key, key) for key in SORTS])
    page = forms.IntegerField(required=False, min_value=0)
    size = forms.TypedChoiceField(required=False, coerce=int, empty_value=10,
                                  choices=[(size, size) for size in PAGE_SIZES])

    def clean(self):
        data = super().clean()
        low, high = data.get("minPrice"), data.get("maxPrice")
        if low is not None and high is not None and low > high:
            self.add_error("minPrice", "Minimum price must not exceed maximum price")
        return data

    def first_error(self):
        field, errors = next(iter(self.errors.items()))
        return f"{field}: {errors[0]}"


def search_books(filters):
    """Active books matching the cleaned data of a valid BookSearchForm."""
    books = Book.objects.filter(is_active=True).select_related("category", "publisher")
    authors = BookAuthor.objects.filter(book=OuterRef("pk"))
    query = filters["q"].strip()
    if query:
        books = books.filter(
            Q(title__icontains=query) | Q(isbn__icontains=query) |
            Exists(authors.filter(Q(author__first_name__icontains=query) |
                                  Q(author__last_name__icontains=query))))
    if filters["categoryId"]:
        books = books.filter(category_id=filters["categoryId"])
    if filters["publisherId"]:
        books = books.filter(publisher_id=filters["publisherId"])
    if filters["authorId"]:
        books = books.filter(Exists(authors.filter(author_id=filters["authorId"])))
    if filters["minPrice"] is not None:
        books = books.filter(list_price__gte=filters["minPrice"])
    if filters["maxPrice"] is not None:
        books = books.filter(list_price__lte=filters["maxPrice"])
    if filters["inStock"]:
        in_stock = Exists(BookInventory.objects.filter(
            book=OuterRef("pk"), quantity_on_hand__gt=F("quantity_reserved")))
        books = books.filter(in_stock if filters["inStock"] == "true" else ~in_stock)
    return books.order_by(SORTS[filters["sort"] or "title"], "pk")


def with_details(books):
    """Load what the API serializers need, without one query per book."""
    return books.select_related("category", "publisher", "bookinventory").prefetch_related(
        "bookauthor_set__author",
    ).annotate(average_rating=Avg("review__rating"), review_count=Count("review"))


def normalize_title(value):
    value = value.casefold().replace("đ", "d")
    value = unicodedata.normalize("NFKD", value)
    value = "".join(char for char in value if not unicodedata.combining(char))
    return " ".join(re.findall(r"[a-z0-9]+", value))


def _compact(value):
    # OCR often loses spaces, so they carry no weight in the comparison.
    return normalize_title(value).replace(" ", "")


def rank_book_matches(title, books, cover_text="", limit=5):
    """Rank catalog rows against OCR output, ignoring accents, case and spacing.

    The estimated title alone fails when the wrong lines were picked as the title, so the
    score averages it with how well the book's title appears anywhere on the cover.
    """
    title = _compact(title)
    cover_text = _compact(cover_text) or title
    title = title or cover_text
    if not title:
        return []

    matches = []
    for book in books:
        names = {_compact(book["title"]), _compact(f"{book['title']} {book.get('subtitle') or ''}")}
        score = max((
            (fuzz.ratio(title, name) + fuzz.partial_ratio(name, cover_text)) / 2
            for name in names if name), default=0)
        matches.append({
            "id": book["id"],
            "title": book["title"],
            "isbn": book.get("isbn"),
            "cover_image_url": book.get("cover_image_url"),
            "score": round(score, 1),
        })
    return sorted(matches, key=lambda match: (-match["score"], match["title"]))[:limit]
