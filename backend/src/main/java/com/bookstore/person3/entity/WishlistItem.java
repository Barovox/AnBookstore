package com.bookstore.person3.entity;

import com.bookstore.entity.Customer;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name="wishlist_items", uniqueConstraints=@UniqueConstraint(name="uq_wishlist_customer_book", columnNames={"customer_id","book_id"}))
public class WishlistItem {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="wishlist_item_id") private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="customer_id", nullable=false) private Customer customer;
    @Column(name="book_id", nullable=false) private Long bookId;
    @Column(name="created_at", nullable=false) private OffsetDateTime createdAt;
    @PrePersist void onCreate(){createdAt=OffsetDateTime.now();}
    public Long getId(){return id;} public Customer getCustomer(){return customer;} public void setCustomer(Customer v){customer=v;}
    public Long getBookId(){return bookId;} public void setBookId(Long v){bookId=v;}
}
