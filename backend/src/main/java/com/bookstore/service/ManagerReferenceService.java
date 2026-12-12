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
        Category category = categories.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy thể loại"));
        ReferenceForm form = new ReferenceForm();
        form.setName(category.getName());
        form.setDescription(category.getDescription());
        form.setParentId(category.getParent() == null ? null : category.getParent().getId());
        return form;
    }

    @Transactional(readOnly = true)
    public ReferenceForm authorForm(Long id) {
        Author author = authors.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy tác giả"));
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
        Publisher publisher = publishers.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy nhà xuất bản"));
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
        String name = bounded(required(form.getName(), "Tên thể loại"), "Tên thể loại", 100);
        if (id == null ? categories.existsByNameIgnoreCase(name)
                : categories.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessException("CATEGORY_EXISTS", "Tên thể loại đã tồn tại");
        }
        Category category = id == null
                ? new Category()
                : categories.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy thể loại"));
        category.setName(name);
        category.setDescription(blankToNull(form.getDescription()));
        if (form.getParentId() == null) {
            category.setParent(null);
        } else {
            Category parent = categories.findById(form.getParentId())
                    .orElseThrow(() -> new NotFoundException("Không tìm thấy thể loại cha"));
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
                : authors.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy tác giả"));
        author.setFirstName(bounded(required(form.getFirstName(), "Tên"), "Tên", 100));
        author.setLastName(bounded(required(form.getLastName(), "Họ"), "Họ", 100));
        author.setBiography(blankToNull(form.getBiography()));
        author.setDateOfBirth(form.getDateOfBirth());
        author.setCountry(bounded(blankToNull(form.getCountry()), "Quốc gia", 100));
        Author saved = authors.save(author);
        audit.log(id == null ? "CREATE" : "UPDATE", "Author", saved.getId());
        return saved;
    }

    public Publisher savePublisher(Long id, ReferenceForm form) {
        String name = bounded(required(form.getName(), "Tên nhà xuất bản"), "Tên nhà xuất bản", 150);
        if (id == null ? publishers.existsByNameIgnoreCase(name)
                : publishers.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessException("PUBLISHER_EXISTS", "Tên nhà xuất bản đã tồn tại");
        }
        Publisher publisher = id == null
                ? new Publisher()
                : publishers.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy nhà xuất bản"));
        publisher.setName(name);
        String email = bounded(blankToNull(form.getEmail()), "Email", 254);
        if (email != null && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new BusinessException("INVALID_EMAIL", "Email nhà xuất bản không hợp lệ");
        }
        String website = bounded(blankToNull(form.getWebsite()), "Website", 255);
        if (website != null && !website.matches("^https?://[^\\s]+$")) {
            throw new BusinessException("INVALID_WEBSITE", "Website phải bắt đầu bằng http:// hoặc https://");
        }
        publisher.setEmail(email);
        publisher.setPhone(bounded(blankToNull(form.getPhone()), "Điện thoại", 30));
        publisher.setWebsite(website);
        publisher.setAddressLine(bounded(blankToNull(form.getAddressLine()), "Địa chỉ", 255));
        publisher.setCity(bounded(blankToNull(form.getCity()), "Thành phố", 100));
        publisher.setCountry(bounded(blankToNull(form.getCountry()), "Quốc gia", 100));
        Publisher saved = publishers.save(publisher);
        audit.log(id == null ? "CREATE" : "UPDATE", "Publisher", saved.getId());
        return saved;
    }

    public void deleteCategory(Long id) {
        Category category = categories.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy thể loại"));
        if (books.existsByCategory_IdAndActiveTrue(id)) {
            throw new BusinessException("CATEGORY_HAS_ACTIVE_BOOKS", "Không thể xoá thể loại còn sách đang kinh doanh");
        }
        if (books.existsByCategory_Id(id)) {
            throw new BusinessException("CATEGORY_HAS_BOOKS", "Hãy gỡ các sách đã ngừng kinh doanh khỏi thể loại trước");
        }
        categories.delete(category);
        audit.log("DELETE", "Category", id);
    }

    public void deleteAuthor(Long id) {
        if (!authors.existsById(id)) {
            throw new NotFoundException("Không tìm thấy tác giả");
        }
        if (books.existsByBookAuthors_Author_Id(id)) {
            throw new BusinessException("AUTHOR_HAS_BOOKS", "Không thể xoá tác giả đang được gán cho sách");
        }
        authors.deleteById(id);
        audit.log("DELETE", "Author", id);
    }

    public void deletePublisher(Long id) {
        if (!publishers.existsById(id)) {
            throw new NotFoundException("Không tìm thấy nhà xuất bản");
        }
        if (books.existsByPublisher_Id(id)) {
            throw new BusinessException("PUBLISHER_HAS_BOOKS", "Không thể xoá nhà xuất bản đang được gán cho sách");
        }
        publishers.deleteById(id);
        audit.log("DELETE", "Publisher", id);
    }

    private void ensureNoCategoryCycle(Long categoryId, Category candidateParent) {
        Category current = candidateParent;
        while (current != null) {
            if (categoryId != null && categoryId.equals(current.getId())) {
                throw new BusinessException("CATEGORY_CYCLE", "Không thể chọn thể loại con làm thể loại cha");
            }
            current = current.getParent();
        }
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("REQUIRED_FIELD", field + " không được để trống");
        }
        return value.trim();
    }

    private static String bounded(String value, String field, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw new BusinessException("FIELD_TOO_LONG", field + " không được vượt quá " + maxLength + " ký tự");
        }
        return value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
