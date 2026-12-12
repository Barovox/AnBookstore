package com.bookstore.service;

import com.bookstore.dto.BookSearchForm;
import com.bookstore.entity.Book;
import com.bookstore.entity.BookInventory;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class BookSpecifications {

    private BookSpecifications() {}

    public static Specification<Book> catalog(BookSearchForm search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            addFilters(root, query, cb, search, predicates);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<Book> manager(BookSearchForm search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            addFilters(root, query, cb, search, predicates);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void addFilters(Root<Book> root, jakarta.persistence.criteria.CriteriaQuery<?> query,
                                   jakarta.persistence.criteria.CriteriaBuilder cb,
                                   BookSearchForm search, List<Predicate> predicates) {
        if (search.getQ() != null && !search.getQ().isBlank()) {
            String pattern = "%" + search.getQ().trim().toLowerCase() + "%";
            Join<Object, Object> bookAuthor = root.join("bookAuthors", JoinType.LEFT);
            Join<Object, Object> author = bookAuthor.join("author", JoinType.LEFT);
            predicates.add(cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("isbn")), pattern),
                    cb.like(cb.lower(author.get("firstName")), pattern),
                    cb.like(cb.lower(author.get("lastName")), pattern)));
            query.distinct(true);
        }
        if (search.getCategoryId() != null) {
            predicates.add(cb.equal(root.get("category").get("id"), search.getCategoryId()));
        }
        if (search.getAuthorId() != null) {
            Join<Object, Object> bookAuthor = root.join("bookAuthors", JoinType.INNER);
            predicates.add(cb.equal(bookAuthor.get("author").get("id"), search.getAuthorId()));
            query.distinct(true);
        }
        if (search.getPublisherId() != null) {
            predicates.add(cb.equal(root.get("publisher").get("id"), search.getPublisherId()));
        }
        if (search.getMinPrice() != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("listPrice"), search.getMinPrice()));
        }
        if (search.getMaxPrice() != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("listPrice"), search.getMaxPrice()));
        }
        if (search.getInStock() != null) {
            Subquery<Long> inventoryBooks = query.subquery(Long.class);
            Root<BookInventory> inventory = inventoryBooks.from(BookInventory.class);
            inventoryBooks.select(inventory.get("bookId")).where(
                    cb.equal(inventory.get("bookId"), root.get("id")),
                    cb.greaterThan(inventory.get("quantityOnHand"), inventory.get("quantityReserved")));
            predicates.add(search.getInStock() ? cb.exists(inventoryBooks) : cb.not(cb.exists(inventoryBooks)));
        }
    }
}
