from unittest.mock import Mock, patch

from django.core.files.uploadedfile import SimpleUploadedFile
from django.test import SimpleTestCase

from .ocr import rank_book_matches, recognize_cover


class PublicRouteTests(SimpleTestCase):
    def test_login_page(self):
        response = self.client.get("/login")
        self.assertEqual(response.status_code, 200)

    def test_register_page(self):
        response = self.client.get("/register")
        self.assertEqual(response.status_code, 200)


class OCRIntegrationTests(SimpleTestCase):
    def test_ocr_client_sends_image_as_multipart_and_reads_title(self):
        image = SimpleUploadedFile("cover.png", b"image bytes", content_type="image/png")
        response = Mock(ok=True)
        response.json.return_value = {"title_estimate": "KHÔNG GIA ĐÌNH"}

        with patch("store.ocr.requests.post", return_value=response) as post:
            result = recognize_cover(image)

        self.assertEqual(result["title_estimate"], "KHÔNG GIA ĐÌNH")
        self.assertEqual(post.call_args.kwargs["files"]["image"][0], "cover.png")
        self.assertEqual(post.call_args.kwargs["files"]["image"][2], "image/png")
        self.assertEqual(post.call_args.kwargs["timeout"], 90)

    def test_ocr_title_ranks_correct_vietnamese_book_first(self):
        books = [
            {"id": 1, "title": "Truyện Kiều"},
            {"id": 2, "title": "Không Gia Đình"},
            {"id": 3, "title": "Đất Rừng Phương Nam"},
        ]

        matches = rank_book_matches("Khöng BiaDinh", books)

        self.assertEqual(matches[0]["id"], 2)
        self.assertGreater(matches[0]["score"], matches[1]["score"])

    def test_image_search_endpoint_returns_ranked_catalog_matches(self):
        upload = SimpleUploadedFile("cover.png", b"image bytes", content_type="image/png")
        books = [{
            "id": 12,
            "title": "Không Gia Đình",
            "subtitle": "",
            "isbn": "123",
            "cover_image_url": "/covers/book.png",
        }]
        queryset = Mock()
        queryset.values.return_value = books

        with patch("store.views.recognize_cover", return_value={"title_estimate": "Khöng BiaDinh"}), \
                patch("store.views.Book.objects.filter", return_value=queryset):
            response = self.client.post("/api/v1/books/image-search", {"image": upload})

        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["title_estimate"], "Khöng BiaDinh")
        self.assertEqual(response.json()["matches"][0]["id"], 12)
        self.assertEqual(response.json()["matches"][0]["url"], "/books/12")

    def test_image_search_requires_upload_and_rejects_oversized_file(self):
        missing = self.client.post("/api/v1/books/image-search")
        oversized = SimpleUploadedFile("cover.png", b"x" * (9 * 1024 * 1024 + 1), content_type="image/png")
        too_large = self.client.post("/api/v1/books/image-search", {"image": oversized})
        multiple = self.client.post("/api/v1/books/image-search", {
            "image": [
                SimpleUploadedFile("cover1.png", b"one", content_type="image/png"),
                SimpleUploadedFile("cover2.png", b"two", content_type="image/png"),
            ]
        })

        self.assertEqual(missing.status_code, 400)
        self.assertEqual(too_large.status_code, 413)
        self.assertEqual(multiple.status_code, 400)

