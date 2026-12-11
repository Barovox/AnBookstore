package com.bookstore.person3.repository;
import com.bookstore.person3.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface CartItemRepository extends JpaRepository<CartItem,Long> {
 List<CartItem> findByCustomerIdOrderByCreatedAtAsc(Long customerId);
 Optional<CartItem> findByCustomerIdAndBookId(Long customerId, Long bookId);
 void deleteByCustomerId(Long customerId);
}
