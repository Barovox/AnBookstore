package com.bookstore.repository;

import com.bookstore.entity.Book;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {
    @EntityGraph(attributePaths = {"category", "publisher", "bookAuthors", "bookAuthors.author"})
    Optional<Book> findByIdAndActiveTrue(Long id);

    @EntityGraph(attributePaths = {"category", "publisher", "bookAuthors", "bookAuthors.author"})
    Optional<Book> findById(Long id);

    boolean existsByCategory_IdAndActiveTrue(Long categoryId);
    boolean existsByCategory_Id(Long categoryId);
    boolean existsByPublisher_Id(Long publisherId);
    boolean existsByIsbnIgnoreCaseAndIdNot(String isbn, Long id);
    boolean existsByIsbnIgnoreCase(String isbn);
    boolean existsByBookAuthors_Author_Id(Long authorId);
    boolean existsByBookAuthors_Author_IdAndActiveTrue(Long authorId);
}
