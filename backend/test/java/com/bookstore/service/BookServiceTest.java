package com.bookstore.service;

import com.bookstore.exception.BusinessException;
import com.bookstore.repository.AuthorRepository;
import com.bookstore.repository.BookInventoryRepository;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.CategoryRepository;
import com.bookstore.repository.PublisherRepository;
import com.bookstore.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock private BookRepository books;
    @Mock private BookInventoryRepository inventory;
    @Mock private CategoryRepository categories;
    @Mock private AuthorRepository authors;
    @Mock private PublisherRepository publishers;
    @Mock private ReviewRepository reviews;
    @Mock private FileStorageService fileStorage;
    @Mock private AuditService audit;

    private BookService service;

    @BeforeEach
    void setUp() {
        service = new BookService(books, inventory, categories, authors, publishers, reviews, fileStorage, audit);
    }

    @Test
    void stockDecrementRejectsInsufficientAvailableQuantity() {
        when(inventory.decreaseAvailable(20L, 3)).thenReturn(0);
        when(books.existsById(20L)).thenReturn(true);

        assertThrows(BusinessException.class, () -> service.decreaseStock(20L, 3));
        verify(inventory).decreaseAvailable(20L, 3);
    }

    @Test
    void stockDecrementRejectsNonPositiveQuantityBeforeUpdatingInventory() {
        assertThrows(BusinessException.class, () -> service.decreaseStock(20L, 0));
    }
}
