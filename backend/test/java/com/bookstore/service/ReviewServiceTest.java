package com.bookstore.service;

import com.bookstore.dto.ReviewForm;
import com.bookstore.entity.Customer;
import com.bookstore.exception.BusinessException;
import com.bookstore.person3.service.OrderService;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock private ReviewRepository reviews;
    @Mock private BookRepository books;
    @Mock private OrderService orders;
    @Mock private AuditService audit;

    private ReviewService service;

    @BeforeEach
    void setUp() {
        service = new ReviewService(reviews, books, orders, audit);
    }

    @Test
    void reviewEligibilityRequiresDeliveredOrderAndNoExistingReview() {
        when(orders.hasDelivered(5L, 8L)).thenReturn(false);
        assertFalse(service.canReview(5L, 8L));
        verify(reviews, never()).existsByCustomer_IdAndBook_Id(5L, 8L);

        when(orders.hasDelivered(5L, 9L)).thenReturn(true);
        when(reviews.existsByCustomer_IdAndBook_Id(5L, 9L)).thenReturn(false);
        assertTrue(service.canReview(5L, 9L));
    }

    @Test
    void createRejectsReviewWhenCustomerHasNotReceivedBook() {
        Customer customer = new Customer();
        customer.setId(5L);
        when(orders.hasDelivered(5L, 8L)).thenReturn(false);

        assertThrows(BusinessException.class, () -> service.create(customer, 8L, new ReviewForm()));
        verify(books, never()).findByIdAndActiveTrue(8L);
    }
}
