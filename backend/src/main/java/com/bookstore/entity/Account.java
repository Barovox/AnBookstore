package com.bookstore.entity;

import java.time.OffsetDateTime;

/** Common view of a login account: a Customer or an Employee. */
public interface Account {

    Long getId();

    String getEmail();

    String getFirstName();

    void setFirstName(String firstName);

    String getLastName();

    void setLastName(String lastName);

    String getPhone();

    void setPhone(String phone);

    String getPasswordHash();

    void setPasswordHash(String passwordHash);

    Role getRole();

    boolean isActive();

    OffsetDateTime getCreatedAt();

    AccountType getAccountType();

    /** Vietnamese order: last name (họ) then first name (tên). */
    default String getFullName() {
        return getLastName() + " " + getFirstName();
    }
}
