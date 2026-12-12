package com.bookstore.person3.repository;
import com.bookstore.person3.dto.CategorySales;
import com.bookstore.person3.dto.OrderLine;
import com.bookstore.person3.entity.OrderDetail;
import com.bookstore.person3.entity.OrderDetailId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
public interface OrderDetailRepository extends JpaRepository<OrderDetail,OrderDetailId> {
 @Query("select d from OrderDetail d where d.salesOrder.id=:orderId")
 List<OrderDetail> findByOrderId(@Param("orderId") Long orderId);
 @Query("select new com.bookstore.person3.dto.OrderLine(d.bookId, b.title, d.quantity, d.unitPrice) " +
 "from OrderDetail d join Book b on b.id=d.bookId where d.salesOrder.id=:orderId order by b.title")
 List<OrderLine> findLinesByOrderId(@Param("orderId") Long orderId);
 @Query(value="select c.category_name, sum(od.quantity), sum(od.quantity * od.unit_price * (1 - od.discount_percent / 100.0)) " +
 "from bookstore.order_details od join bookstore.book b on b.book_id=od.book_id " +
 "join bookstore.category c on c.category_id=b.category_id join bookstore.sales_order so on so.order_id=od.order_id " +
 "where so.order_date>=:fromDate and so.order_date<:toDate and so.order_status not in ('Cancelled','Returned') " +
 "group by c.category_name order by c.category_name", nativeQuery=true)
 List<Object[]> sumByCategoryRaw(@Param("fromDate") OffsetDateTime fromDate,@Param("toDate") OffsetDateTime toDate);
 default List<CategorySales> sumByCategory(OffsetDateTime fromDate, OffsetDateTime toDate) {
  return sumByCategoryRaw(fromDate,toDate).stream().map(r -> new CategorySales((String)r[0], ((Number)r[1]).longValue(), (BigDecimal)r[2])).toList();
 }
}
