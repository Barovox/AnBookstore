package com.bookstore.person3.dto;

import java.math.BigDecimal;
import java.util.List;
public record CartView(List<CartLine> items, BigDecimal subtotal, int totalQuantity) {}
