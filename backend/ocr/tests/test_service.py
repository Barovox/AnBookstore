import logging
from io import BytesIO
from threading import Event, Thread, get_ident
from types import SimpleNamespace
from unittest import TestCase
from unittest.mock import patch

from PIL import Image

from ocr.errors import ImageTooLarge, InvalidImage, OCRBusy, OCRError, OCRUnavailable, UnsupportedImage
from ocr.fusion import Candidate
from ocr.images import decode_image
from ocr.pipeline import OcrPipeline
from ocr.service import OcrService


def photo(image_format="PNG", size=(40, 30)):
    stream = BytesIO()
    Image.new("RGB", size, "white").save(stream, image_format)
    stream.seek(0)
    return stream


def fake_pipeline(polygons=([[2, 2], [38, 2], [38, 24], [2, 24]],)):
    def model(name, text, confidence):
        return SimpleNamespace(name=name, recognize=lambda image: Candidate(name, text, confidence))

    detector = SimpleNamespace(name="paddle", detect=lambda image: list(polygons))
    return OcrPipeline(detector, [model("vietocr", "Tiếng Việt", .8), model("paddleocr", "Tiếng Việt", .9),
                                  model("easyocr", "Tieng Viet", .2)])


class PipelineTests(TestCase):
    def test_result_contains_title_and_every_candidate(self):
        with Image.new("RGB", (40, 30), "white") as image:
            result = fake_pipeline().recognize(image)
        self.assertEqual(result["title_estimate"], "Tiếng Việt")
        self.assertEqual(result["image"], {"width": 40, "height": 30})
        self.assertEqual([row["mean_confidence"] for row in result["models"]], [.8, .9, .2])
        region, = result["regions"]
        self.assertTrue(region["is_title"])
        self.assertEqual(region["bbox"], [2, 2, 38, 24])

    def test_cover_without_text_is_not_an_error(self):
        with Image.new("RGB", (40, 30), "white") as image:
            result = fake_pipeline(polygons=()).recognize(image)
        self.assertEqual((result["regions"], result["text"], result["title_estimate"]), ([], "", ""))


class DecodeTests(TestCase):
    def test_rejects_by_content(self):
        with self.assertRaises(InvalidImage):
            decode_image(BytesIO(b"not an image"))
        with self.assertRaises(UnsupportedImage):
            decode_image(photo("GIF"))
        with patch("ocr.images.MAX_IMAGE_PIXELS", 100), self.assertRaises(ImageTooLarge):
            decode_image(photo())

    def test_large_phone_photo_is_scaled_down_and_kept_upright(self):
        stream, exif = BytesIO(), Image.Exif()
        exif[0x0112] = 6  # stored sideways, as phones do
        Image.new("RGB", (400, 300), "white").save(stream, "JPEG", exif=exif)
        with patch("ocr.images.OCR_PIXELS", 30_000):
            self.assertEqual(decode_image(stream).size, (150, 200))


class ServiceTests(TestCase):
    def setUp(self):
        logging.disable(logging.CRITICAL)
        self.addCleanup(logging.disable, logging.NOTSET)

    def test_loads_once_and_infers_on_one_dedicated_thread(self):
        threads = []
        pipeline = fake_pipeline()
        recognize = pipeline.recognize
        pipeline.recognize = lambda image: threads.append(get_ident()) or recognize(image)

        def load():
            threads.append(get_ident())
            return pipeline

        service = OcrService(load)
        self.assertEqual(service.state, "not_loaded")
        for _ in range(2):
            self.assertEqual(service.recognize(photo())["title_estimate"], "Tiếng Việt")
        self.assertEqual(service.state, "ready")
        self.assertEqual(len(threads), 3)
        self.assertEqual(len(set(threads)), 1)
        self.assertNotEqual(threads[0], get_ident())

    def test_excess_requests_are_rejected_and_slots_are_released(self):
        started, finish = Event(), Event()
        pipeline = fake_pipeline()
        recognize = pipeline.recognize

        def held(image):
            started.set()
            finish.wait(5)
            return recognize(image)

        pipeline.recognize = held
        service = OcrService(lambda: pipeline, max_pending=1)
        worker = Thread(target=service.recognize, args=(photo(),))
        worker.start()
        try:
            self.assertTrue(started.wait(5))
            with self.assertRaises(OCRBusy):
                service.recognize(photo())
        finally:
            finish.set()
            worker.join(5)
        with self.assertRaises(InvalidImage):
            service.recognize(BytesIO(b"bad"))
        self.assertEqual(service.recognize(photo())["title_estimate"], "Tiếng Việt")

    def test_failed_load_is_reported_then_retried(self):
        outcomes = [RuntimeError("secret path"), fake_pipeline()]

        def load():
            outcome = outcomes.pop(0)
            if isinstance(outcome, Exception):
                raise outcome
            return outcome

        service = OcrService(load)
        with self.assertRaises(OCRUnavailable) as caught:
            service.recognize(photo())
        self.assertNotIn("secret", caught.exception.message)
        self.assertEqual(service.state, "failed")
        self.assertEqual(service.recognize(photo())["title_estimate"], "Tiếng Việt")

    def test_inference_failure_hides_details(self):
        pipeline = fake_pipeline()
        pipeline.recognize = lambda image: 1 / 0
        with self.assertRaises(OCRError) as caught:
            OcrService(lambda: pipeline).recognize(photo())
        self.assertEqual(caught.exception.message, "OCR failed on this image.")
