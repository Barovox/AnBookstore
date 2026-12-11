package com.bookstore.repository;

import com.bookstore.entity.BookInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * [STUB TẠM - file của Người 2]. Khi Người 2 merge bản thật thì dùng bản của Người 2, bỏ file này.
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
