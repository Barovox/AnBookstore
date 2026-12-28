class OCRError(Exception):
    """A failure the API can report: HTTP status, stable code and safe message."""

    status_code = 500
    code = "OCR_ERROR"

    def __init__(self, message):
        self.message = message
        super().__init__(message)


class InvalidImage(OCRError):
    status_code = 400
    code = "INVALID_IMAGE"


class UnsupportedImage(OCRError):
    status_code = 415
    code = "UNSUPPORTED_IMAGE"


class ImageTooLarge(OCRError):
    status_code = 413
    code = "IMAGE_TOO_LARGE"


class OCRBusy(OCRError):
    status_code = 503
    code = "OCR_BUSY"


class OCRUnavailable(OCRError):
    status_code = 503
    code = "OCR_UNAVAILABLE"
