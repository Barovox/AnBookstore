package com.bookstore.entity;

import com.bookstore.exception.NotFoundException;

/** Which table an account lives in. */
public enum AccountType {
    CUSTOMER,
    EMPLOYEE;

    /** Lowercase name used in URLs, e.g. /admin/users/customer/5/lock. */
    public String getPath() {
        return name().toLowerCase();
    }

    public static AccountType fromPath(String path) {
        for (AccountType type : values()) {
            if (type.getPath().equals(path)) {
                return type;
            }
        }
        throw new NotFoundException("Loại tài khoản không hợp lệ: " + path);
    }
}
