package com.bookstore.exception;

/**
 * Ném ra khi không tìm thấy dữ liệu (sách, user, đơn hàng...). Sẽ hiển thị trang 404.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
