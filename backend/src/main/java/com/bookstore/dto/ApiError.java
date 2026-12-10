package com.bookstore.dto;

/** JSON error body, e.g. {"code": "INVALID_DATE_RANGE", "message": "..."} */
public record ApiError(String code, String message) {
}
