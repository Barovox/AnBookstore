from django.urls import path

from ..views import recommendations_api
from . import views

urlpatterns = [
    path("health", views.HealthView.as_view(), name="api_health"),
    path("books", views.BookListView.as_view(), name="api_books"),
    path("books/image-search", views.BookImageSearchView.as_view(), name="image_book_search"),
    path("books/<int:book_id>", views.BookDetailView.as_view(), name="api_book_detail"),
    path("books/<int:book_id>/reviews", views.BookReviewsView.as_view(), name="api_book_reviews"),
    path("categories", views.CategoryListView.as_view(), name="api_categories"),
    path("authors", views.AuthorListView.as_view(), name="api_authors"),
    path("publishers", views.PublisherListView.as_view(), name="api_publishers"),
    path("ocr", views.OcrView.as_view(), name="api_ocr"),
    path("recommendations", recommendations_api, name="recommendations_api"),
    path("reports/categories", views.CategorySalesView.as_view(), name="api_category_sales"),
]
