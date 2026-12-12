package com.bookstore.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BookCatalogItem(
        Long id,
        String title,
        String isbn,
        String subtitle,
        String description,
        String coverImageUrl,
        String categoryName,
        String publisherName,
        String authorNames,
        BigDecimal listPrice,
        LocalDate publicationDate,
        boolean active,
        int availableStock,
        double averageRating,
        long reviewCount) {
}
