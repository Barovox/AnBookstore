package com.bookstore.exception;

/** Business rule violation: short code (e.g. EMAIL_EXISTS) + user-facing message. */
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
