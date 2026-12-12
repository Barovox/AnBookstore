package com.bookstore.repository;

import com.bookstore.entity.BookInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookInventoryRepository extends JpaRepository<BookInventory, Long> {

    List<BookInventory> findAllByBookIdIn(Collection<Long> bookIds);

    Optional<BookInventory> findByBookId(Long bookId);

    @Modifying
    @Query("""
            update BookInventory inventory
            set inventory.quantityOnHand = inventory.quantityOnHand - :quantity,
                inventory.updatedAt = CURRENT_TIMESTAMP
            where inventory.bookId = :bookId
              and inventory.quantityOnHand - inventory.quantityReserved >= :quantity
            """)
    int decreaseAvailable(@Param("bookId") Long bookId, @Param("quantity") int quantity);

    @Modifying
    @Query("""
            update BookInventory inventory
            set inventory.quantityOnHand = inventory.quantityOnHand + :quantity,
                inventory.updatedAt = CURRENT_TIMESTAMP
            where inventory.bookId = :bookId
            """)
    int increaseOnHand(@Param("bookId") Long bookId, @Param("quantity") int quantity);

    /** Books at or below their reorder level, lowest stock first (used by the admin report). */
    @Query("""
            SELECT i FROM BookInventory i JOIN FETCH i.book
            WHERE i.quantityOnHand <= i.reorderLevel
            ORDER BY i.quantityOnHand ASC
            """)
    List<BookInventory> findLowStock();
}
