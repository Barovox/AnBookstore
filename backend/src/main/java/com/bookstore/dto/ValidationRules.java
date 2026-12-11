package com.bookstore.dto;

/** Validation patterns shared by several forms. */
public final class ValidationRules {

    // 8-64 chars with lowercase, uppercase, digit and special character
    public static final String STRONG_PASSWORD_REGEX =
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,64}$";
    public static final String STRONG_PASSWORD_MESSAGE =
            "Password must be 8–64 characters with uppercase, lowercase, a digit and a special character";

    // Vietnamese phone: starts with 0, 10-11 digits; empty is allowed
    public static final String PHONE_REGEX = "^$|^0\\d{9,10}$";
    public static final String PHONE_MESSAGE = "Phone number must start with 0 and have 10–11 digits";

    private ValidationRules() {
    }
}
