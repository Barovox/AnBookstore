package com.bookstore.person3.dto;

import java.math.BigDecimal;
public record CategorySales(String categoryName, Long units, BigDecimal revenue) {}
