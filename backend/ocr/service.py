"""In-process OCR shared by every request of this Django process.

Paddle's static executor keeps thread-local state, so the models are loaded and used on
one dedicated thread. A bounded number of requests may wait for it; the rest get an
immediate 503, which keeps web threads free for ordinary pages.
"""
import logging
from concurrent.futures import ThreadPoolExecutor
from threading import BoundedSemaphore, Lock

from django.conf import settings

from .errors import OCRBusy, OCRError, OCRUnavailable
from .images import decode_image
from .pipeline import OcrPipeline

logger = logging.getLogger(__name__)


def load_pipeline():
    return OcrPipeline.load(
        detector=settings.OCR_DETECTOR,
        device=settings.OCR_DEVICE,
        model_dir=settings.OCR_MODEL_DIR,
        yolo_weights=settings.OCR_YOLO_WEIGHTS,
    )


class OcrService:
    def __init__(self, loader=load_pipeline, max_pending=3):
        self._loader = loader
        self._slots = BoundedSemaphore(max_pending)
        self._executor = None
        self._executor_lock = Lock()
        self._pipeline = None
        self._state = "not_loaded"

    @property
    def state(self):
        return self._state

    def _submit(self, function, *args):
        # Created on first use, so a server that forks never inherits a dead thread.
        with self._executor_lock:
            if self._executor is None:
                self._executor = ThreadPoolExecutor(max_workers=1, thread_name_prefix="ocr")
        return self._executor.submit(function, *args)

    def _ensure_loaded(self):
        if self._pipeline is None:
            self._state = "loading"
            try:
                self._pipeline = self._loader()
            except Exception as error:
                # Not cached: the next request retries, e.g. after a network failure.
                self._state = "failed"
                logger.exception("Could not load the OCR models")
                raise OCRUnavailable("OCR models are not available on this server.") from error
            self._state = "ready"
        return self._pipeline

    def _run(self, image):
        return self._ensure_loaded().recognize(image)

    def preload(self):
        """Start loading in the background; failures are logged and visible in `state`."""
        return self._submit(self._ensure_loaded)

    def recognize(self, stream):
        if not self._slots.acquire(blocking=False):
            raise OCRBusy("OCR is busy. Try again shortly.")
        try:
            image = decode_image(stream)
            return self._submit(self._run, image).result()
        except OCRError:
            raise
        except Exception as error:
            logger.exception("OCR inference failed")
            failure = OCRError("OCR failed on this image.")
            raise failure from error
        finally:
            self._slots.release()


ocr_service = OcrService(max_pending=settings.OCR_MAX_PENDING)
