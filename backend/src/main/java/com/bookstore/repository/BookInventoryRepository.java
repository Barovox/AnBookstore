package com.bookstore.repository;

import com.bookstore.entity.BookInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * [TEMPORARY STUB - Person 2's file]. When Person 2 merges the real file, use theirs and delete this one.
 */
public interface BookInventoryRepository extends JpaRepository<BookInventory, Long> {

    /** Stock at or below the reorder level, lowest first. */
    @Query("""
            SELECT i FROM BookInventory i JOIN FETCH i.book
            WHERE i.quantityOnHand <= i.reorderLevel
            ORDER BY i.quantityOnHand ASC
            """)
    List<BookInventory> findLowStock();
}
