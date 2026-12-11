package com.bookstore.person3.repository;
import com.bookstore.person3.entity.WishlistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface WishlistItemRepository extends JpaRepository<WishlistItem,Long> {
 List<WishlistItem> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
 Optional<WishlistItem> findByCustomerIdAndBookId(Long customerId, Long bookId);
 void deleteByCustomerIdAndBookId(Long customerId, Long bookId);
}
