package com.bookstore.person3.dto;

import java.math.BigDecimal;
public record BookSummary(Long id, String title, String categoryName, BigDecimal price, String coverImageUrl, int availableStock) {}
