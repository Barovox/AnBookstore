package com.bookstore.service;

import com.bookstore.entity.Category;
import com.bookstore.exception.BusinessException;
import com.bookstore.repository.AuthorRepository;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.CategoryRepository;
import com.bookstore.repository.PublisherRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManagerReferenceServiceTest {

    @Mock private CategoryRepository categories;
    @Mock private AuthorRepository authors;
    @Mock private PublisherRepository publishers;
    @Mock private BookRepository books;
    @Mock private AuditService audit;

    private ManagerReferenceService service;

    @BeforeEach
    void setUp() {
        service = new ManagerReferenceService(categories, authors, publishers, books, audit);
    }

    @Test
    void categoryWithActiveBooksCannotBeDeleted() {
        when(categories.findById(3L)).thenReturn(Optional.of(new Category()));
        when(books.existsByCategory_IdAndActiveTrue(3L)).thenReturn(true);

        assertThrows(BusinessException.class, () -> service.deleteCategory(3L));
        verify(categories, never()).delete(org.mockito.ArgumentMatchers.any(Category.class));
    }
}
