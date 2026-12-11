package com.bookstore.dto;

import java.math.BigDecimal;

/**
 * [STUB TẠM - file của Người 3] DTO kết quả query sumByCategory theo hợp đồng của nhóm:
 * CategorySales(categoryName, units, revenue).
 * Khi Người 3 merge bản thật thì dùng bản của Người 3, bỏ file này.
 */
public record CategorySales(String categoryName, Long units, BigDecimal revenue) {
}
