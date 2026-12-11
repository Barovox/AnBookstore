package com.bookstore.person3.entity;

import com.bookstore.entity.Customer;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name="cart_items", uniqueConstraints=@UniqueConstraint(name="uq_cart_customer_book", columnNames={"customer_id","book_id"}))
public class CartItem {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="cart_item_id") private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="customer_id", nullable=false) private Customer customer;
    @Column(name="book_id", nullable=false) private Long bookId;
    @Column(nullable=false) private int quantity;
    @Column(name="created_at", nullable=false) private OffsetDateTime createdAt;
    @Column(name="updated_at", nullable=false) private OffsetDateTime updatedAt;
    @PrePersist void onCreate(){ OffsetDateTime now=OffsetDateTime.now(); createdAt=now; updatedAt=now; }
    @PreUpdate void onUpdate(){ updatedAt=OffsetDateTime.now(); }
    public Long getId(){return id;} public Customer getCustomer(){return customer;} public void setCustomer(Customer v){customer=v;}
    public Long getBookId(){return bookId;} public void setBookId(Long v){bookId=v;} public int getQuantity(){return quantity;} public void setQuantity(int v){quantity=v;}
}
