package com.bookstore.person3.repository;

import com.bookstore.person3.entity.Order;
import com.bookstore.person3.entity.OrderDetail;
import com.bookstore.person3.entity.OrderStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Locale;

/**
 * Filters for the manager order list. Each filter is only added when its value is present,
 * so PostgreSQL never receives untyped null parameters (the old "(:x is null or ...)" JPQL
 * failed with "function lower(bytea) does not exist").
 */
public final class OrderSpecifications {

    private OrderSpecifications() {
    }

    public static Specification<Order> managerSearch(OrderStatus status, OffsetDateTime fromDate, OffsetDateTime toDate,
                                                     String keyword, BigDecimal minAmount, BigDecimal maxAmount) {
        Specification<Order> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (fromDate != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("orderDate"), fromDate));
        }
        if (toDate != null) {
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("orderDate"), toDate));
        }
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> {
                var customer = root.join("customer");
                Expression<String> fullName = cb.concat(cb.concat(customer.get("lastName"), " "), customer.get("firstName"));
                return cb.or(cb.like(cb.lower(customer.get("email")), pattern),
                        cb.like(cb.lower(fullName), pattern));
            });
        }
        if (minAmount != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(orderTotal(root, query, cb), minAmount));
        }
        if (maxAmount != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(orderTotal(root, query, cb), maxAmount));
        }
        return spec;
    }

    /** sum(quantity * unit_price * (1 - discount_percent / 100)) + shipping_fee - discount_amount */
    private static Expression<BigDecimal> orderTotal(Root<Order> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        Subquery<BigDecimal> lines = query.subquery(BigDecimal.class);
        Root<OrderDetail> detail = lines.from(OrderDetail.class);
        Expression<BigDecimal> quantity = detail.<Integer>get("quantity").as(BigDecimal.class);
        Expression<BigDecimal> discountRate = cb.quot(detail.<BigDecimal>get("discountPercent"), new BigDecimal("100"))
                .as(BigDecimal.class);
        Expression<BigDecimal> lineTotal = cb.prod(cb.prod(quantity, detail.<BigDecimal>get("unitPrice")),
                cb.diff(BigDecimal.ONE, discountRate));
        lines.select(cb.sum(lineTotal)).where(cb.equal(detail.get("salesOrder"), root));
        return cb.diff(cb.sum(cb.coalesce(lines, BigDecimal.ZERO), root.<BigDecimal>get("shippingFee")),
                root.<BigDecimal>get("discountAmount"));
    }
}
