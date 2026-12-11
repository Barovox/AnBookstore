package com.bookstore.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * [TEMPORARY STUB - Person 2's file] Stock levels (Barovox's book_inventory table), used by Person 1's LowStockJob.
 * When Person 2 merges the real file, use theirs and delete this one.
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
