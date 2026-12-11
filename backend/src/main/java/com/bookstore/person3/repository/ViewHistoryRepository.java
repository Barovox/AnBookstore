package com.bookstore.person3.repository;
import com.bookstore.person3.entity.ViewHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
public interface ViewHistoryRepository extends JpaRepository<ViewHistory,Long> {
 @Query("select vh.bookId from ViewHistory vh where vh.customer.id=:customerId order by vh.viewedAt desc")
 List<Long> findRecentBookIds(@Param("customerId") Long customerId);
}
