package com.bookstore.controller;

import com.bookstore.dto.BookSearchForm;
import com.bookstore.entity.Customer;
import com.bookstore.entity.Review;
import com.bookstore.exception.BusinessException;
import com.bookstore.person3.service.ViewHistoryService;
import com.bookstore.repository.AuthorRepository;
import com.bookstore.repository.CategoryRepository;
import com.bookstore.repository.PublisherRepository;
import com.bookstore.service.BookService;
import com.bookstore.service.ReviewService;
import com.bookstore.service.UserService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/books")
public class CatalogController {

    private static final Set<Integer> PAGE_SIZES = Set.of(10, 20, 50, 100);
    private static final Map<String, Sort> SORTS = Map.of(
            "title", Sort.by("title").ascending(),
            "title_desc", Sort.by("title").descending(),
            "price_asc", Sort.by("listPrice").ascending(),
            "price_desc", Sort.by("listPrice").descending(),
            "newest", Sort.by("createdAt").descending(),
            "publication_date", Sort.by("publicationDate").descending());

    private final BookService books;
    private final ReviewService reviews;
    private final UserService users;
    private final ViewHistoryService viewHistory;
    private final CategoryRepository categories;
    private final AuthorRepository authors;
    private final PublisherRepository publishers;

    public CatalogController(BookService books, ReviewService reviews, UserService users,
                             ViewHistoryService viewHistory, CategoryRepository categories,
                             AuthorRepository authors, PublisherRepository publishers) {
        this.books = books;
        this.reviews = reviews;
        this.users = users;
        this.viewHistory = viewHistory;
        this.categories = categories;
        this.authors = authors;
        this.publishers = publishers;
    }

    @GetMapping
    public String list(@ModelAttribute("search") BookSearchForm search,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @RequestParam(defaultValue = "title") String sort,
                       Model model) {
        Sort sortBy = SORTS.get(sort);
        if (sortBy == null) {
            throw new BusinessException("INVALID_SORT", "Tiêu chí sắp xếp không hợp lệ");
        }
        if (!PAGE_SIZES.contains(size)) {
            throw new BusinessException("INVALID_PAGE_SIZE", "Số dòng mỗi trang phải là 10, 20, 50 hoặc 100");
        }
        if (page < 0) {
            throw new BusinessException("INVALID_PAGE", "Số trang không hợp lệ");
        }
        var result = books.search(search, PageRequest.of(page, size, sortBy));
        model.addAttribute("books", result);
        model.addAttribute("categories", categories.findAllByOrderByNameAsc());
        model.addAttribute("authors", authors.findAllByOrderByLastNameAscFirstNameAsc());
        model.addAttribute("publishers", publishers.findAllByOrderByNameAsc());
        model.addAttribute("pageSize", size);
        model.addAttribute("sort", sort);
        return "catalog/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        var item = books.getActiveDetails(id);
        Customer customer = null;
        try {
            customer = users.getCurrentCustomer();
            viewHistory.record(customer, id);
        } catch (AccessDeniedException ignored) {
            // Viewing a public catalog page does not require an account.
        }
        Customer signedInCustomer = customer;
        var bookReviews = reviews.forBook(id);
        model.addAttribute("item", item);
        model.addAttribute("reviews", bookReviews);
        model.addAttribute("canReview", signedInCustomer != null && reviews.canReview(signedInCustomer.getId(), id));
        model.addAttribute("alreadyReviewed", signedInCustomer != null && bookReviews.stream()
                .map(Review::getCustomer)
                .anyMatch(reviewCustomer -> reviewCustomer.getId().equals(signedInCustomer.getId())));
        model.addAttribute("reviewForm", new com.bookstore.dto.ReviewForm());
        return "catalog/detail";
    }
}
