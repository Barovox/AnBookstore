package com.bookstore.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/**
 * [TEMPORARY STUB - Person 3's file] Only the fields the report query needs (Barovox's sales_order table).
 * When Person 3 merges the real file, use theirs and delete this one.
 */
@Entity
@Table(name = "sales_order")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    private Long id;

    @Column(name = "order_date", nullable = false)
    private OffsetDateTime orderDate;

    // Pending, Confirmed, Processing, Shipped, Delivered, Cancelled, Returned
    @Column(name = "order_status", nullable = false, length = 20)
    private String status;

    public Long getId() {
        return id;
    }

    public OffsetDateTime getOrderDate() {
        return orderDate;
    }

    public String getStatus() {
        return status;
    }
}
