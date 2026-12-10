package com.bookstore.dto;

/**
 * Cấu trúc JSON trả về khi API bị lỗi, ví dụ:
 * {"code": "INVALID_DATE_RANGE", "message": "Ngày bắt đầu phải trước hoặc bằng ngày kết thúc"}
 */
public record ApiError(String code, String message) {
}
