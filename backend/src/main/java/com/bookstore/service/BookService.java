package com.bookstore.service;

import com.bookstore.entity.BookInventory;
import com.bookstore.repository.BookInventoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * [STUB TẠM - file của Người 2] Chỉ có hàm Người 1 cần.
 * Cần nhờ Người 2 thêm hàm findLowStock() vào BookService thật.
 */
@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookInventoryRepository bookInventoryRepository;

    public BookService(BookInventoryRepository bookInventoryRepository) {
        this.bookInventoryRepository = bookInventoryRepository;
    }

    /** Sách có quantity_on_hand <= reorder_level, ít nhất lên đầu. */
    public List<BookInventory> findLowStock() {
        return bookInventoryRepository.findLowStock();
    }
}
