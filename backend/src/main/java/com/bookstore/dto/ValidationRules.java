package com.bookstore.dto;

/** Validation patterns shared by several forms. */
public final class ValidationRules {

    // 8-64 chars with lowercase, uppercase, digit and special character
    public static final String STRONG_PASSWORD_REGEX =
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,64}$";
    public static final String STRONG_PASSWORD_MESSAGE =
            "Mật khẩu 8–64 ký tự, gồm chữ hoa, chữ thường, chữ số và ký tự đặc biệt";

    // Vietnamese phone: starts with 0, 10-11 digits; empty is allowed
    public static final String PHONE_REGEX = "^$|^0\\d{9,10}$";
    public static final String PHONE_MESSAGE = "Số điện thoại phải bắt đầu bằng 0 và có 10–11 chữ số";

    private ValidationRules() {
    }
}
