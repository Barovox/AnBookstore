package com.bookstore.entity;

/** Stored as text in the database. */
public enum Role {
    CUSTOMER("Customer"),
    MANAGER("Manager"),
    ADMIN("Administrator");

    // Display name for the UI
    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
