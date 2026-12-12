package com.bookstore.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "book_author")
public class BookAuthor {

    @EmbeddedId
    private BookAuthorId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("bookId")
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("authorId")
    @JoinColumn(name = "author_id", nullable = false)
    private Author author;

    @jakarta.persistence.Column(name = "author_order", nullable = false)
    private short authorOrder = 1;

    @jakarta.persistence.Column(nullable = false, length = 50)
    private String contribution = "Author";

    protected BookAuthor() {}

    public BookAuthor(Book book, Author author, short authorOrder) {
        this.book = book;
        this.author = author;
        this.authorOrder = authorOrder;
        this.id = new BookAuthorId(book.getId(), author.getId());
    }

    public BookAuthorId getId() { return id; }
    public Book getBook() { return book; }
    public Author getAuthor() { return author; }
    public short getAuthorOrder() { return authorOrder; }
    public String getContribution() { return contribution; }
}
