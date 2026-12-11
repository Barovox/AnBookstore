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
 * [STUB TẠM - file của Người 3] Có sẵn query sumByCategory để Người 1 chạy thử báo cáo.
 * Quy ước đề xuất: from tính cả, to KHÔNG tính (from <= order_date < to); bỏ đơn Cancelled/Returned;
 * doanh thu = quantity * unit_price * (100 - discount_percent) / 100.
 * Khi Người 3 merge bản thật thì dùng bản của Người 3, bỏ file này.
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
