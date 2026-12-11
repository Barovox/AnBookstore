package com.bookstore.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Failed-login counter for one email (customer or employee). */
@Entity
@Table(name = "login_lock")
public class LoginLock {

    @Id
    @Column(length = 254)
    private String email;

    @Column(name = "failed_count", nullable = false)
    private int failedCount = 0;

    // Non-null and in the future = temporarily locked
    @Column(name = "locked_until")
    private OffsetDateTime lockedUntil;

    // Required by JPA
    protected LoginLock() {
    }

    public LoginLock(String email) {
        this.email = email;
    }

    public boolean isTemporarilyLocked() {
        return lockedUntil != null && lockedUntil.isAfter(OffsetDateTime.now());
    }

    public String getEmail() {
        return email;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(int failedCount) {
        this.failedCount = failedCount;
    }

    public OffsetDateTime getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(OffsetDateTime lockedUntil) {
        this.lockedUntil = lockedUntil;
    }
}
