from rest_framework import status
from rest_framework.exceptions import APIException, NotFound, Throttled
from rest_framework.response import Response
from rest_framework.views import exception_handler

from ocr.errors import OCRError


class BadParameter(APIException):
    status_code = status.HTTP_400_BAD_REQUEST
    default_code = "INVALID_PARAMETER"


def api_exception_handler(exc, context):
    """Every API error has the body {"code": ..., "message": ...}."""
    if isinstance(exc, OCRError):
        response = Response({"code": exc.code, "message": exc.message}, status=exc.status_code)
        if exc.status_code == status.HTTP_503_SERVICE_UNAVAILABLE:
            response["Retry-After"] = "2"
        return response
    response = exception_handler(exc, context)
    if response is None:
        return None
    if isinstance(exc, APIException):
        code, message = str(exc.get_codes()), str(exc.detail)
    else:
        code, message = "not_found", str(NotFound.default_detail)  # Http404 from a lookup
    if isinstance(exc, Throttled):
        message = "Too many requests. Try again later."
    response.data = {"code": code.upper(), "message": message}
    return response
