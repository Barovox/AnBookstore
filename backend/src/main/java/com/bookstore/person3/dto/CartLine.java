package com.bookstore.person3.dto;

import java.math.BigDecimal;
public record CartLine(Long bookId, String title, String coverImageUrl, BigDecimal unitPrice, int quantity, int availableStock, BigDecimal lineTotal) {}
