package com.bookstore.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * [STUB TẠM - file của Người 2] Tồn kho (bảng book_inventory của Barovox), dùng cho LowStockJob của Người 1.
 * Khi Người 2 merge bản thật thì dùng bản của Người 2, bỏ file này.
 */
@Entity
@Table(name = "book_inventory")
public class BookInventory {

    @Id
    @Column(name = "book_id")
    private Long bookId;

    @MapsId
    @OneToOne
    @JoinColumn(name = "book_id")
    private Book book;

    @Column(name = "quantity_on_hand", nullable = false)
    private int quantityOnHand;

    @Column(name = "reorder_level", nullable = false)
    private int reorderLevel;

    public Long getBookId() {
        return bookId;
    }

    public Book getBook() {
        return book;
    }

    public int getQuantityOnHand() {
        return quantityOnHand;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }
}
