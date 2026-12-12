package com.bookstore.repository;

import com.bookstore.dto.CategorySales;
import com.bookstore.entity.OrderDetail;
import com.bookstore.entity.OrderDetailId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * [TEMPORARY STUB - Person 3's file] Provides sumByCategory so Person 1 can test the report.
 * Proposed contract: from is inclusive, to is EXCLUSIVE (from <= order_date < to); skip Cancelled/Returned orders;
 * doanh thu = quantity * unit_price * (100 - discount_percent) / 100.
 * When Person 3 merges the real file, use theirs and delete this one.
 */
public interface OrderDetailRepository extends JpaRepository<OrderDetail, OrderDetailId> {

    @Query("""
            SELECT new com.bookstore.dto.CategorySales(c.name, SUM(od.quantity),
                   ROUND(SUM(od.quantity * od.unitPrice * (100 - od.discountPercent)) / 100, 2))
            FROM OrderDetail od
            JOIN od.book b
            JOIN b.category c
            JOIN od.order o
            WHERE o.orderDate >= :from AND o.orderDate < :to
              AND o.status NOT IN ('Cancelled', 'Returned')
            GROUP BY c.name
            ORDER BY SUM(od.quantity) DESC
            """)
    List<CategorySales> sumByCategory(@Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to);
}
