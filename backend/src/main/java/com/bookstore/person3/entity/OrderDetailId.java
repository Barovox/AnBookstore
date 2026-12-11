package com.bookstore.person3.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class OrderDetailId implements Serializable {
    @Column(name="order_id") private Long orderId;
    @Column(name="book_id") private Long bookId;
    public OrderDetailId(){}
    public OrderDetailId(Long orderId, Long bookId){this.orderId=orderId;this.bookId=bookId;}
    public Long getOrderId(){return orderId;} public Long getBookId(){return bookId;}
    @Override public boolean equals(Object o){if(this==o)return true;if(!(o instanceof OrderDetailId x))return false;return Objects.equals(orderId,x.orderId)&&Objects.equals(bookId,x.bookId);}
    @Override public int hashCode(){return Objects.hash(orderId,bookId);}
}
