package com.bookstore.service;

import com.bookstore.dto.ReferenceForm;
import com.bookstore.entity.Author;
import com.bookstore.entity.Category;
import com.bookstore.entity.Publisher;
import com.bookstore.exception.BusinessException;
import com.bookstore.exception.NotFoundException;
import com.bookstore.repository.AuthorRepository;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.CategoryRepository;
import com.bookstore.repository.PublisherRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ManagerReferenceService {

    private final CategoryRepository categories;
    private final AuthorRepository authors;
    private final PublisherRepository publishers;
    private final BookRepository books;
    private final AuditService audit;

    public ManagerReferenceService(CategoryRepository categories, AuthorRepository authors,
                                   PublisherRepository publishers, BookRepository books, AuditService audit) {
        this.categories = categories;
        this.authors = authors;
        this.publishers = publishers;
        this.books = books;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Category> categories() { return categories.findAllByOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public List<Author> authors() { return authors.findAllByOrderByLastNameAscFirstNameAsc(); }

    @Transactional(readOnly = true)
    public List<Publisher> publishers() { return publishers.findAllByOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public ReferenceForm categoryForm(Long id) {
        Category category = categories.findById(id).orElseThrow(() -> new NotFoundException("Category not found"));
        ReferenceForm form = new ReferenceForm();
        form.setName(category.getName());
        form.setDescription(category.getDescription());
        form.setParentId(category.getParent() == null ? null : category.getParent().getId());
        return form;
    }

    @Transactional(readOnly = true)
    public ReferenceForm authorForm(Long id) {
        Author author = authors.findById(id).orElseThrow(() -> new NotFoundException("Author not found"));
        ReferenceForm form = new ReferenceForm();
        form.setFirstName(author.getFirstName());
        form.setLastName(author.getLastName());
        form.setBiography(author.getBiography());
        form.setDateOfBirth(author.getDateOfBirth());
        form.setCountry(author.getCountry());
        return form;
    }

    @Transactional(readOnly = true)
    public ReferenceForm publisherForm(Long id) {
        Publisher publisher = publishers.findById(id).orElseThrow(() -> new NotFoundException("Publisher not found"));
        ReferenceForm form = new ReferenceForm();
        form.setName(publisher.getName());
        form.setEmail(publisher.getEmail());
        form.setPhone(publisher.getPhone());
        form.setWebsite(publisher.getWebsite());
        form.setAddressLine(publisher.getAddressLine());
        form.setCity(publisher.getCity());
        form.setCountry(publisher.getCountry());
        return form;
    }

    public Category saveCategory(Long id, ReferenceForm form) {
        String name = bounded(required(form.getName(), "Category name"), "Category name", 100);
        if (id == null ? categories.existsByNameIgnoreCase(name)
                : categories.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessException("CATEGORY_EXISTS", "Category name already exists");
        }
        Category category = id == null
                ? new Category()
                : categories.findById(id).orElseThrow(() -> new NotFoundException("Category not found"));
        category.setName(name);
        category.setDescription(blankToNull(form.getDescription()));
        if (form.getParentId() == null) {
            category.setParent(null);
        } else {
            Category parent = categories.findById(form.getParentId())
                    .orElseThrow(() -> new NotFoundException("Parent category not found"));
            ensureNoCategoryCycle(category.getId(), parent);
            category.setParent(parent);
        }
        Category saved = categories.save(category);
        audit.log(id == null ? "CREATE" : "UPDATE", "Category", saved.getId());
        return saved;
    }

    public Author saveAuthor(Long id, ReferenceForm form) {
        Author author = id == null
                ? new Author()
                : authors.findById(id).orElseThrow(() -> new NotFoundException("Author not found"));
        author.setFirstName(bounded(required(form.getFirstName(), "First name"), "First name", 100));
        author.setLastName(bounded(required(form.getLastName(), "Last name"), "Last name", 100));
        author.setBiography(blankToNull(form.getBiography()));
        author.setDateOfBirth(form.getDateOfBirth());
        author.setCountry(bounded(blankToNull(form.getCountry()), "Country", 100));
        Author saved = authors.save(author);
        audit.log(id == null ? "CREATE" : "UPDATE", "Author", saved.getId());
        return saved;
    }

    public Publisher savePublisher(Long id, ReferenceForm form) {
        String name = bounded(required(form.getName(), "Publisher name"), "Publisher name", 150);
        if (id == null ? publishers.existsByNameIgnoreCase(name)
                : publishers.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessException("PUBLISHER_EXISTS", "Publisher name already exists");
        }
        Publisher publisher = id == null
                ? new Publisher()
                : publishers.findById(id).orElseThrow(() -> new NotFoundException("Publisher not found"));
        publisher.setName(name);
        String email = bounded(blankToNull(form.getEmail()), "Email", 254);
        if (email != null && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new BusinessException("INVALID_EMAIL", "Invalid publisher email");
        }
        String website = bounded(blankToNull(form.getWebsite()), "Website", 255);
        if (website != null && !website.matches("^https?://[^\\s]+$")) {
            throw new BusinessException("INVALID_WEBSITE", "Website must start with http:// or https://");
        }
        publisher.setEmail(email);
        publisher.setPhone(bounded(blankToNull(form.getPhone()), "Phone", 30));
        publisher.setWebsite(website);
        publisher.setAddressLine(bounded(blankToNull(form.getAddressLine()), "Address", 255));
        publisher.setCity(bounded(blankToNull(form.getCity()), "City", 100));
        publisher.setCountry(bounded(blankToNull(form.getCountry()), "Country", 100));
        Publisher saved = publishers.save(publisher);
        audit.log(id == null ? "CREATE" : "UPDATE", "Publisher", saved.getId());
        return saved;
    }

    public void deleteCategory(Long id) {
        Category category = categories.findById(id)
                .orElseThrow(() -> new NotFoundException("Category not found"));
        if (books.existsByCategory_IdAndActiveTrue(id)) {
            throw new BusinessException("CATEGORY_HAS_ACTIVE_BOOKS", "Cannot delete a category that still has active books");
        }
        if (books.existsByCategory_Id(id)) {
            throw new BusinessException("CATEGORY_HAS_BOOKS", "Move the inactive books out of this category first");
        }
        categories.delete(category);
        audit.log("DELETE", "Category", id);
    }

    public void deleteAuthor(Long id) {
        if (!authors.existsById(id)) {
            throw new NotFoundException("Author not found");
        }
        if (books.existsByBookAuthors_Author_Id(id)) {
            throw new BusinessException("AUTHOR_HAS_BOOKS", "Cannot delete an author who is assigned to a book");
        }
        authors.deleteById(id);
        audit.log("DELETE", "Author", id);
    }

    public void deletePublisher(Long id) {
        if (!publishers.existsById(id)) {
            throw new NotFoundException("Publisher not found");
        }
        if (books.existsByPublisher_Id(id)) {
            throw new BusinessException("PUBLISHER_HAS_BOOKS", "Cannot delete a publisher that is assigned to a book");
        }
        publishers.deleteById(id);
        audit.log("DELETE", "Publisher", id);
    }

    private void ensureNoCategoryCycle(Long categoryId, Category candidateParent) {
        Category current = candidateParent;
        while (current != null) {
            if (categoryId != null && categoryId.equals(current.getId())) {
                throw new BusinessException("CATEGORY_CYCLE", "A subcategory cannot be used as the parent category");
            }
            current = current.getParent();
        }
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("REQUIRED_FIELD", field + " is required");
        }
        return value.trim();
    }

    private static String bounded(String value, String field, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw new BusinessException("FIELD_TOO_LONG", field + " must not exceed " + maxLength + " characters");
        }
        return value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
