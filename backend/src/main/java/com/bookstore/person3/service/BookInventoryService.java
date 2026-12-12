package com.bookstore.person3.service;

import com.bookstore.entity.Book;
import com.bookstore.person3.dto.BookSummary;
import com.bookstore.service.BookService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps Person 3's existing DTO contract while using the shared catalog service. */
@Service
public class BookInventoryService {
    private final BookService books;

    public BookInventoryService(BookService books) {
        this.books = books;
    }

    @Transactional(readOnly=true)
    public BookSummary getActive(Long bookId) {
        Book book = books.getActive(bookId);
        return new BookSummary(book.getId(), book.getTitle(), book.getCategory().getName(),
                book.getListPrice(), book.getCoverImageUrl(), books.getAvailableStock(bookId));
    }

    @Transactional
    public void decreaseStock(Long bookId, int quantity) {
        books.decreaseStock(bookId, quantity);
    }

    @Transactional
    public void increaseStock(Long bookId, int quantity) {
        books.increaseStock(bookId, quantity);
    }
}
