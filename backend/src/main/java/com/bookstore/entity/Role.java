package com.bookstore.entity;

/** Stored as text in the database. */
public enum Role {
    CUSTOMER("Khách hàng"),
    MANAGER("Quản lý"),
    ADMIN("Quản trị viên");

    // Display name for the UI
    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
