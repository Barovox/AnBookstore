package com.bookstore.service;

import com.bookstore.entity.BookInventory;
import com.bookstore.repository.BookInventoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * [TEMPORARY STUB - Person 2's file] Only what Person 1 needs.
 * Person 2 needs to add findLowStock() to the real BookService.
 */
@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookInventoryRepository bookInventoryRepository;

    public BookService(BookInventoryRepository bookInventoryRepository) {
        this.bookInventoryRepository = bookInventoryRepository;
    }

    /** Books with quantity_on_hand <= reorder_level, lowest first. */
    public List<BookInventory> findLowStock() {
        return bookInventoryRepository.findLowStock();
    }
}
