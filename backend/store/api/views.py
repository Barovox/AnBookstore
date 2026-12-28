from datetime import timedelta

from django import forms
from django.core.paginator import Paginator
from django.shortcuts import get_object_or_404
from django.urls import reverse
from django.utils import timezone
from rest_framework.parsers import MultiPartParser
from rest_framework.permissions import BasePermission
from rest_framework.response import Response
from rest_framework.throttling import ScopedRateThrottle
from rest_framework.views import APIView

from ocr.errors import ImageTooLarge
from ocr.service import ocr_service

from ..forms import ReportForm
from ..catalog import CONFIDENT_SCORE, BookSearchForm, rank_book_matches, search_books, with_details
from ..models import Author, Book, Category, Publisher, Review
from ..reports import category_sales
from .errors import BadParameter
from .serializers import (
    AuthorSerializer, BookDetailSerializer, BookSerializer, CategorySerializer,
    PublisherSerializer, ReviewSerializer,
)

MAX_IMAGE_BYTES = 20 * 1024 * 1024


class PageForm(forms.Form):
    page = forms.IntegerField(required=False, min_value=0)


def paged(queryset, number, size, serializer):
    paginator = Paginator(queryset, size)
    number = number or 0
    items = paginator.page(number + 1).object_list if number < paginator.num_pages else []
    return Response({
        "items": serializer(items, many=True).data,
        "page": number,
        "size": size,
        "totalItems": paginator.count,
        "totalPages": paginator.num_pages,
    })


class HealthView(APIView):
    """Reports liveness only: OCR state is information, not a reason to restart the app."""

    def get(self, request):
        return Response({"status": "ok", "ocr": ocr_service.state})


class BookListView(APIView):
    def get(self, request):
        form = BookSearchForm(request.query_params)
        if not form.is_valid():
            raise BadParameter(form.first_error())
        filters = form.cleaned_data
        return paged(with_details(search_books(filters)), filters["page"], filters["size"], BookSerializer)


class BookDetailView(APIView):
    def get(self, request, book_id):
        book = get_object_or_404(with_details(Book.objects.filter(is_active=True)), pk=book_id)
        return Response(BookDetailSerializer(book).data)


class BookReviewsView(APIView):
    def get(self, request, book_id):
        form = PageForm(request.query_params)
        if not form.is_valid():
            raise BadParameter("page: Enter a whole number from 0.")
        book = get_object_or_404(Book, pk=book_id, is_active=True)
        reviews = Review.objects.filter(book=book).select_related("customer").order_by("-created_at", "pk")
        return paged(reviews, form.cleaned_data["page"], 20, ReviewSerializer)


class ReferenceListView(APIView):
    model = serializer = None

    def get(self, request):
        return Response(self.serializer(self.model.objects.all(), many=True).data)


class CategoryListView(ReferenceListView):
    model, serializer = Category, CategorySerializer


class AuthorListView(ReferenceListView):
    model, serializer = Author, AuthorSerializer


class PublisherListView(ReferenceListView):
    model, serializer = Publisher, PublisherSerializer


class OcrView(APIView):
    """Full OCR output for one image: title, text, and every model's reading per region."""

    parser_classes = [MultiPartParser]
    throttle_classes = [ScopedRateThrottle]
    throttle_scope = "ocr"

    def recognize(self, request):
        uploads = request.FILES.getlist("image")
        if len(uploads) != 1:
            raise BadParameter("Upload exactly one file in the 'image' field.")
        if uploads[0].size > MAX_IMAGE_BYTES:
            raise ImageTooLarge("Image must not exceed 20 MiB.")
        return ocr_service.recognize(uploads[0])

    def post(self, request):
        return Response(self.recognize(request))


class BookImageSearchView(OcrView):
    """Find catalog books from a photo of a cover."""

    def post(self, request):
        result = self.recognize(request)
        books = Book.objects.filter(is_active=True).values(
            "id", "title", "subtitle", "isbn", "cover_image_url")
        matches = rank_book_matches(result["title_estimate"], books, result["text"])
        for match in matches:
            match["url"] = reverse("book_detail", args=(match["id"],))
        return Response({
            "title_estimate": result["title_estimate"],
            "confident": bool(matches) and matches[0]["score"] >= CONFIDENT_SCORE,
            "matches": matches,
        })


class IsAdmin(BasePermission):
    message = "Administrator sign-in required."

    def has_permission(self, request, view):
        return request.session.get("role") == "ADMIN"


class CategorySalesView(APIView):
    permission_classes = [IsAdmin]

    def get(self, request):
        form = ReportForm(request.query_params)
        if not form.is_valid():
            raise BadParameter(f"Invalid parameter '{next(iter(form.errors))}'")
        today = timezone.localdate()
        start = form.cleaned_data["from"] or today - timedelta(days=30)
        end = form.cleaned_data["to"] or today
        if start > end:
            raise BadParameter("Start date must be on or before the end date", code="INVALID_DATE_RANGE")
        return Response(category_sales(start, end, form.cleaned_data["categoryId"]))
