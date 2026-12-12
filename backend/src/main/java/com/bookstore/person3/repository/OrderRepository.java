package com.bookstore.person3.repository;
import com.bookstore.person3.entity.Order;
import com.bookstore.person3.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
public interface OrderRepository extends JpaRepository<Order,Long>, JpaSpecificationExecutor<Order> {
 Page<Order> findByCustomerIdOrderByOrderDateDesc(Long customerId, Pageable pageable);
 Optional<Order> findByIdAndCustomerId(Long id, Long customerId);
 List<Order> findByStatusAndOrderDateBefore(OrderStatus status, OffsetDateTime before);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select o from SalesOrder o where o.id=:id") Optional<Order> findByIdForUpdate(@Param("id") Long id);
 @Query(value="select exists(select 1 from bookstore.order_details od join bookstore.sales_order so on so.order_id=od.order_id where so.customer_id=:userId and od.book_id=:bookId and so.order_status='Delivered')",nativeQuery=true)
 boolean hasDeliveredBook(@Param("userId") Long userId,@Param("bookId") Long bookId);
}
