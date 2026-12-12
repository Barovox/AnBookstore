package com.bookstore.controller;

import com.bookstore.dto.BookForm;
import com.bookstore.dto.BookSearchForm;
import com.bookstore.exception.BusinessException;
import com.bookstore.repository.AuthorRepository;
import com.bookstore.repository.CategoryRepository;
import com.bookstore.repository.PublisherRepository;
import com.bookstore.service.BookService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/manager/books")
public class ManagerBookController {

    private final BookService books;
    private final CategoryRepository categories;
    private final AuthorRepository authors;
    private final PublisherRepository publishers;

    public ManagerBookController(BookService books, CategoryRepository categories,
                                 AuthorRepository authors, PublisherRepository publishers) {
        this.books = books;
        this.categories = categories;
        this.authors = authors;
        this.publishers = publishers;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        if (page < 0) {
            throw new BusinessException("INVALID_PAGE", "Số trang không hợp lệ");
        }
        BookSearchForm search = new BookSearchForm();
        search.setQ(q);
        model.addAttribute("books", books.searchManager(search,
                PageRequest.of(page, 20, Sort.by("createdAt").descending())));
        model.addAttribute("q", q);
        return "manager/books";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("form", new BookForm());
        addFormChoices(model);
        return "manager/book-form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") BookForm form, BindingResult result,
                         Model model, RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            addFormChoices(model);
            return "manager/book-form";
        }
        books.create(form);
        redirectAttributes.addFlashAttribute("success", "Đã thêm sách.");
        return "redirect:/manager/books";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", books.toForm(id));
        model.addAttribute("bookId", id);
        model.addAttribute("currentCover", books.getForManager(id).getCoverImageUrl());
        addFormChoices(model);
        return "manager/book-form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") BookForm form,
                         BindingResult result, Model model, RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            model.addAttribute("bookId", id);
            model.addAttribute("currentCover", books.getForManager(id).getCoverImageUrl());
            addFormChoices(model);
            return "manager/book-form";
        }
        books.update(id, form);
        redirectAttributes.addFlashAttribute("success", "Đã cập nhật sách.");
        return "redirect:/manager/books";
    }

    @PostMapping("/{id}/delete")
    public String deactivate(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        books.deactivate(id);
        redirectAttributes.addFlashAttribute("success", "Đã ngừng kinh doanh sách.");
        return "redirect:/manager/books";
    }

    private void addFormChoices(Model model) {
        model.addAttribute("categories", categories.findAllByOrderByNameAsc());
        model.addAttribute("authors", authors.findAllByOrderByLastNameAscFirstNameAsc());
        model.addAttribute("publishers", publishers.findAllByOrderByNameAsc());
    }
}
