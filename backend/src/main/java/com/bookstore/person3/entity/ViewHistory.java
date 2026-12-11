package com.bookstore.person3.entity;

import com.bookstore.entity.Customer;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name="view_history")
public class ViewHistory {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="view_history_id") private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="customer_id", nullable=false) private Customer customer;
    @Column(name="book_id", nullable=false) private Long bookId;
    @Column(name="viewed_at", nullable=false) private OffsetDateTime viewedAt;
    @PrePersist void onCreate(){if(viewedAt==null)viewedAt=OffsetDateTime.now();}
    public Long getId(){return id;} public Customer getCustomer(){return customer;} public void setCustomer(Customer v){customer=v;}
    public Long getBookId(){return bookId;} public void setBookId(Long v){bookId=v;} public OffsetDateTime getViewedAt(){return viewedAt;}
}
