package com.bookstore.repository;

import com.bookstore.entity.Review;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    @EntityGraph(attributePaths = "customer")
    List<Review> findByBook_IdOrderByCreatedAtDesc(Long bookId);

    @EntityGraph(attributePaths = {"book", "book.category"})
    List<Review> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    Optional<Review> findByIdAndCustomer_Id(Long id, Long customerId);

    boolean existsByCustomer_IdAndBook_Id(Long customerId, Long bookId);

    @Query("""
            select review.book.id, avg(review.rating), count(review.id)
            from Review review
            where review.book.id in :bookIds
            group by review.book.id
            """)
    List<Object[]> findRatingStats(@Param("bookIds") List<Long> bookIds);

    @Query("""
            select avg(review.rating)
            from Review review
            where review.book.id = :bookId
            """)
    Double averageRating(@Param("bookId") Long bookId);

    long countByBook_Id(Long bookId);
}
