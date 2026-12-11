package com.bookstore.person3.dto;

import com.bookstore.person3.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
public record OrderSummary(Long id, String customerName, String customerEmail, OffsetDateTime orderDate, OrderStatus status, BigDecimal total) {}
