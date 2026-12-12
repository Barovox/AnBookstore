package com.bookstore.person3.dto;

import java.math.BigDecimal;

/** One row of the order detail page: the book title is joined in so pages do not show a raw book id. */
public record OrderLine(Long bookId, String title, int quantity, BigDecimal unitPrice) {
}
