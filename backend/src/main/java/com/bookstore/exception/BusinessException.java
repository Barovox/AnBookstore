package com.bookstore.exception;

/**
 * Ném ra khi vi phạm quy tắc nghiệp vụ, ví dụ: email đã tồn tại, hết hàng, xoá thể loại còn sách.
 * code: mã lỗi ngắn gọn (EMAIL_EXISTS, OUT_OF_STOCK...), message: câu báo lỗi cho người dùng đọc.
 */
public class BusinessException extends RuntimeException {

    private final String code;

    public BusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
