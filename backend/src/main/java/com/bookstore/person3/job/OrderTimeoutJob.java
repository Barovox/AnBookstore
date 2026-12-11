package com.bookstore.person3.job;
import com.bookstore.person3.service.OrderService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component
public class OrderTimeoutJob {
 private final OrderService orders;
 public OrderTimeoutJob(OrderService orders){this.orders=orders;}
 @Scheduled(fixedDelayString="${app.order-timeout.fixed-delay-ms:900000}")
 public void cancelExpiredOrders(){orders.cancelExpiredPending();}
}
