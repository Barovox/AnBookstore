package com.bookstore.service;

import com.bookstore.dto.ReviewForm;
import com.bookstore.entity.Book;
import com.bookstore.entity.Customer;
import com.bookstore.entity.Review;
import com.bookstore.exception.BusinessException;
import com.bookstore.exception.NotFoundException;
import com.bookstore.person3.service.OrderService;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.ReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ReviewService {

    private final ReviewRepository reviews;
    private final BookRepository books;
    private final OrderService orders;
    private final AuditService audit;

    public ReviewService(ReviewRepository reviews, BookRepository books, OrderService orders, AuditService audit) {
        this.reviews = reviews;
        this.books = books;
        this.orders = orders;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public boolean canReview(Long customerId, Long bookId) {
        return orders.hasDelivered(customerId, bookId)
                && !reviews.existsByCustomer_IdAndBook_Id(customerId, bookId);
    }

    public Review create(Customer customer, Long bookId, ReviewForm form) {
        if (!orders.hasDelivered(customer.getId(), bookId)) {
            throw new BusinessException("REVIEW_NOT_ELIGIBLE", "Bạn chỉ có thể đánh giá sách đã nhận hàng");
        }
        if (reviews.existsByCustomer_IdAndBook_Id(customer.getId(), bookId)) {
            throw new BusinessException("REVIEW_EXISTS", "Bạn đã đánh giá sách này");
        }
        Book book = books.findByIdAndActiveTrue(bookId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sách"));
        Review review = reviews.save(new Review(book, customer, form.getRating(), normalizeComment(form.getComment())));
        audit.log("CREATE", "Review", review.getId());
        return review;
    }

    @Transactional(readOnly = true)
    public List<Review> forBook(Long bookId) {
        return reviews.findByBook_IdOrderByCreatedAtDesc(bookId);
    }

    @Transactional(readOnly = true)
    public List<Review> forCustomer(Long customerId) {
        return reviews.findByCustomer_IdOrderByCreatedAtDesc(customerId);
    }

    public void update(Customer customer, Long reviewId, ReviewForm form) {
        Review review = reviews.findByIdAndCustomer_Id(reviewId, customer.getId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đánh giá"));
        if (!orders.hasDelivered(customer.getId(), review.getBook().getId())) {
            throw new BusinessException("REVIEW_NOT_ELIGIBLE", "Bạn chỉ có thể sửa đánh giá cho sách đã nhận hàng");
        }
        review.setRating(form.getRating());
        review.setComment(normalizeComment(form.getComment()));
        audit.log("UPDATE", "Review", reviewId);
    }

    public void delete(Customer customer, Long reviewId) {
        Review review = reviews.findByIdAndCustomer_Id(reviewId, customer.getId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đánh giá"));
        reviews.delete(review);
        audit.log("DELETE", "Review", reviewId);
    }

    private static String normalizeComment(String comment) {
        return comment == null || comment.isBlank() ? null : comment.trim();
    }
}
