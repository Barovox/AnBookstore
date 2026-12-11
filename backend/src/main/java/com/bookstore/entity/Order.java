package com.bookstore.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/**
 * [STUB TẠM - file của Người 3] Chỉ đủ trường để query báo cáo chạy thử (bảng sales_order của Barovox).
 * Khi Người 3 merge bản thật thì dùng bản của Người 3, bỏ file này.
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
