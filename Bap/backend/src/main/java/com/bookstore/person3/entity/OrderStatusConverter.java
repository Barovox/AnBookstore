package com.bookstore.person3.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class OrderStatusConverter implements AttributeConverter<OrderStatus, String> {
    @Override public String convertToDatabaseColumn(OrderStatus value) {
        if (value == null) return null;
        String s = value.name().toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
    @Override public OrderStatus convertToEntityAttribute(String value) {
        return value == null ? null : OrderStatus.valueOf(value.trim().toUpperCase());
    }
}
