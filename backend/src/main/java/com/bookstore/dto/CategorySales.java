package com.bookstore.dto;

import java.math.BigDecimal;

/**
 * [TEMPORARY STUB - Person 3's file] Result DTO of sumByCategory, as agreed by the team:
 * CategorySales(categoryName, units, revenue).
 * When Person 3 merges the real file, use theirs and delete this one.
 */
public record CategorySales(String categoryName, Long units, BigDecimal revenue) {
}
