package com.bookstore.person3.service;

import com.bookstore.entity.Customer;
import com.bookstore.exception.BusinessException;
import com.bookstore.person3.dto.BookSummary;
import com.bookstore.person3.dto.CheckoutForm;
import com.bookstore.person3.entity.CartItem;
import com.bookstore.person3.entity.Order;
import com.bookstore.person3.entity.OrderDetail;
import com.bookstore.person3.entity.OrderStatus;
import com.bookstore.person3.repository.CartItemRepository;
import com.bookstore.person3.repository.OrderDetailRepository;
import com.bookstore.person3.repository.OrderRepository;
import com.bookstore.service.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock private OrderRepository orders;
    @Mock private OrderDetailRepository details;
    @Mock private CartItemRepository carts;
    @Mock private BookInventoryService books;
    @Mock private AuditService audit;

    private OrderService service;

    @BeforeEach
    void setUp() {
        service = new OrderService(orders, details, carts, books, audit);
    }

    @Test
    void checkoutRejectsQuantityAboveAvailableStock() {
        Customer customer = new Customer();
        customer.setId(10L);
        CartItem item = new CartItem();
        item.setCustomer(customer);
        item.setBookId(55L);
        item.setQuantity(3);
        when(carts.findByCustomerIdOrderByCreatedAtAsc(10L)).thenReturn(List.of(item));
        when(books.getActive(55L)).thenReturn(new BookSummary(55L, "Test book", "Fiction", new BigDecimal("100000"), null, 2));

        assertThrows(BusinessException.class, () -> service.checkout(customer, new CheckoutForm()));
        verify(orders, never()).saveAndFlush(any(Order.class));
        verify(books, never()).decreaseStock(anyLong(), anyInt());
    }

    @Test
    void cancellingPendingOrderRestoresStock() {
        Customer customer = new Customer();
        customer.setId(10L);
        Order order = new Order();
        order.setCustomer(customer);
        order.setStatus(OrderStatus.PENDING);
        ReflectionTestUtils.setField(order, "id", 700L);
        OrderDetail detail = new OrderDetail(order, 55L, 2, new BigDecimal("100000"));

        when(orders.findByIdForUpdate(700L)).thenReturn(Optional.of(order));
        when(details.findByOrderId(700L)).thenReturn(List.of(detail));

        service.cancelByCustomer(customer, 700L);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(books).increaseStock(55L, 2);
        verify(audit).log("STATUS", "Order", 700L);
    }
}
