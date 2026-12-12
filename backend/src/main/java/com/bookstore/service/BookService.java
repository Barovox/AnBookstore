package com.bookstore.service;

import com.bookstore.dto.BookCatalogItem;
import com.bookstore.dto.BookForm;
import com.bookstore.dto.BookSearchForm;
import com.bookstore.entity.Author;
import com.bookstore.entity.Book;
import com.bookstore.entity.BookInventory;
import com.bookstore.exception.BusinessException;
import com.bookstore.exception.NotFoundException;
import com.bookstore.repository.AuthorRepository;
import com.bookstore.repository.BookInventoryRepository;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.CategoryRepository;
import com.bookstore.repository.PublisherRepository;
import com.bookstore.repository.ReviewRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class BookService {

    private final BookRepository books;
    private final BookInventoryRepository inventory;
    private final CategoryRepository categories;
    private final AuthorRepository authors;
    private final PublisherRepository publishers;
    private final ReviewRepository reviews;
    private final FileStorageService fileStorage;
    private final AuditService audit;

    public BookService(BookRepository books, BookInventoryRepository inventory, CategoryRepository categories,
                       AuthorRepository authors, PublisherRepository publishers, ReviewRepository reviews,
                       FileStorageService fileStorage, AuditService audit) {
        this.books = books;
        this.inventory = inventory;
        this.categories = categories;
        this.authors = authors;
        this.publishers = publishers;
        this.reviews = reviews;
        this.fileStorage = fileStorage;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<BookCatalogItem> search(BookSearchForm search, Pageable pageable) {
        validatePriceRange(search);
        return toCatalogItems(books.findAll(BookSpecifications.catalog(search), pageable));
    }

    @Transactional(readOnly = true)
    public Page<BookCatalogItem> searchManager(BookSearchForm search, Pageable pageable) {
        validatePriceRange(search);
        return toCatalogItems(books.findAll(BookSpecifications.manager(search), pageable));
    }

    @Transactional(readOnly = true)
    public Book getActive(Long id) {
        return books.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sách hoặc sách đã ngừng kinh doanh"));
    }

    @Transactional(readOnly = true)
    public BookCatalogItem getActiveDetails(Long id) {
        Book book = getActive(id);
        return toCatalogItem(book, inventory.findByBookId(id).map(BookInventory::getAvailableQuantity).orElse(0),
                reviews.averageRating(id), reviews.countByBook_Id(id));
    }

    @Transactional(readOnly = true)
    public Book getForManager(Long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy sách"));
    }

    @Transactional(readOnly = true)
    public int getAvailableStock(Long bookId) {
        return inventory.findByBookId(bookId).map(BookInventory::getAvailableQuantity).orElse(0);
    }

    public Book create(BookForm form) {
        Book book = new Book();
        apply(book, form);
        book.setActive(true);
        Book saved = books.saveAndFlush(book);
        saveInventory(saved, form.getQuantityOnHand());
        audit.log("CREATE", "Book", saved.getId());
        return saved;
    }

    public Book update(Long id, BookForm form) {
        Book book = getForManager(id);
        apply(book, form);
        Book saved = books.saveAndFlush(book);
        saveInventory(saved, form.getQuantityOnHand());
        audit.log("UPDATE", "Book", saved.getId());
        return saved;
    }

    public void deactivate(Long id) {
        Book book = getForManager(id);
        if (!book.isActive()) {
            return;
        }
        book.setActive(false);
        books.save(book);
        audit.log("DELETE", "Book", id);
    }

    public void decreaseStock(Long bookId, int quantity) {
        if (quantity < 1) {
            throw new BusinessException("INVALID_QUANTITY", "Số lượng không hợp lệ");
        }
        if (inventory.decreaseAvailable(bookId, quantity) == 0) {
            if (!books.existsById(bookId)) {
                throw new NotFoundException("Không tìm thấy sách #" + bookId);
            }
            throw new BusinessException("OUT_OF_STOCK", "Sách không đủ tồn kho");
        }
    }

    public void increaseStock(Long bookId, int quantity) {
        if (quantity < 1) {
            throw new BusinessException("INVALID_QUANTITY", "Số lượng không hợp lệ");
        }
        if (inventory.increaseOnHand(bookId, quantity) == 0) {
            throw new NotFoundException("Không tìm thấy tồn kho của sách #" + bookId);
        }
    }

    @Transactional(readOnly = true)
    public BookForm toForm(Long id) {
        Book book = getForManager(id);
        BookForm form = new BookForm();
        form.setTitle(book.getTitle());
        form.setIsbn(book.getIsbn());
        form.setSubtitle(book.getSubtitle());
        form.setDescription(book.getDescription());
        form.setCategoryId(book.getCategory().getId());
        form.setPublisherId(book.getPublisher().getId());
        form.setAuthorIds(book.getBookAuthors().stream().map(link -> link.getAuthor().getId()).toList());
        form.setPublicationDate(book.getPublicationDate());
        form.setEdition(book.getEdition());
        form.setLanguage(book.getLanguage());
        form.setPageCount(book.getPageCount());
        form.setFormat(book.getFormat());
        form.setListPrice(book.getListPrice());
        form.setWeightGrams(book.getWeightGrams());
        form.setQuantityOnHand(inventory.findByBookId(id).map(BookInventory::getQuantityOnHand).orElse(0));
        return form;
    }

    private void apply(Book book, BookForm form) {
        String isbn = blankToNull(form.getIsbn());
        if (isbn != null && (book.getId() == null
                ? books.existsByIsbnIgnoreCase(isbn)
                : books.existsByIsbnIgnoreCaseAndIdNot(isbn, book.getId()))) {
            throw new BusinessException("ISBN_EXISTS", "ISBN đã được sử dụng cho sách khác");
        }
        book.setTitle(form.getTitle().trim());
        book.setIsbn(isbn);
        book.setSubtitle(blankToNull(form.getSubtitle()));
        book.setDescription(blankToNull(form.getDescription()));
        book.setCategory(categories.findById(form.getCategoryId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy thể loại")));
        book.setPublisher(publishers.findById(form.getPublisherId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhà xuất bản")));
        List<Author> selectedAuthors = authors.findAllById(form.getAuthorIds());
        if (selectedAuthors.size() != form.getAuthorIds().stream().distinct().count()) {
            throw new NotFoundException("Có tác giả không tồn tại");
        }
        book.replaceAuthors(selectedAuthors);
        book.setPublicationDate(form.getPublicationDate());
        book.setEdition(blankToNull(form.getEdition()));
        book.setLanguage(form.getLanguage().trim());
        book.setPageCount(form.getPageCount());
        book.setFormat(blankToNull(form.getFormat()));
        book.setListPrice(form.getListPrice());
        book.setWeightGrams(form.getWeightGrams());
        MultipartFile cover = form.getCoverImage();
        if (cover != null && !cover.isEmpty()) {
            book.setCoverImageUrl(fileStorage.storeCover(cover));
        }
    }

    private void saveInventory(Book book, int quantity) {
        BookInventory stock = inventory.findByBookId(book.getId()).orElseGet(BookInventory::new);
        stock.setBook(book);
        stock.setQuantityOnHand(quantity);
        inventory.save(stock);
    }

    private Page<BookCatalogItem> toCatalogItems(Page<Book> page) {
        List<Long> ids = page.getContent().stream().map(Book::getId).toList();
        Map<Long, Integer> stockByBook = new HashMap<>();
        if (!ids.isEmpty()) {
            inventory.findAllByBookIdIn(ids).forEach(item ->
                    stockByBook.put(item.getBookId(), item.getAvailableQuantity()));
        }
        Map<Long, double[]> ratingStats = ratingStats(ids);
        return page.map(book -> {
            double[] stats = ratingStats.getOrDefault(book.getId(), new double[]{0, 0});
            return catalogItem(book, stockByBook.getOrDefault(book.getId(), 0), stats[0], (long) stats[1]);
        });
    }

    private Map<Long, double[]> ratingStats(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<Object[]> rows = reviews.findRatingStats(List.copyOf(ids));
        Map<Long, double[]> result = new HashMap<>();
        for (Object[] row : rows) {
            result.put(((Number) row[0]).longValue(),
                    new double[]{((Number) row[1]).doubleValue(), ((Number) row[2]).longValue()});
        }
        return result;
    }

    private BookCatalogItem toCatalogItem(Book book, int stock, Double average, long count) {
        return catalogItem(book, stock, average == null ? 0 : average, count);
    }

    private BookCatalogItem catalogItem(Book book, int stock, double average, long count) {
        return new BookCatalogItem(book.getId(), book.getTitle(), book.getIsbn(), book.getSubtitle(),
                book.getDescription(), book.getCoverImageUrl(), book.getCategory().getName(),
                book.getPublisher().getName(), book.getAuthorNames(), book.getListPrice(),
                book.getPublicationDate(), book.isActive(), stock, average, count);
    }

    private void validatePriceRange(BookSearchForm search) {
        BigDecimal min = search.getMinPrice();
        BigDecimal max = search.getMaxPrice();
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0)) {
            throw new BusinessException("INVALID_PRICE", "Khoảng giá không được âm");
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new BusinessException("INVALID_PRICE_RANGE", "Giá tối thiểu không được lớn hơn giá tối đa");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Books at or below their reorder level (admin report and LowStockJob). */
    @Transactional(readOnly = true)
    public List<BookInventory> findLowStock() {
        return inventory.findLowStock();
    }
}
