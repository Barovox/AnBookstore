package com.bookstore.person3.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name="order_details")
public class OrderDetail {
    @EmbeddedId private OrderDetailId id;
    @MapsId("orderId") @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="order_id") private Order salesOrder;
    @Column(name="book_id", insertable=false, updatable=false) private Long bookId;
    @Column(nullable=false) private int quantity;
    @Column(name="unit_price", nullable=false, precision=12, scale=2) private BigDecimal unitPrice;
    @Column(name="discount_percent", nullable=false, precision=5, scale=2) private BigDecimal discountPercent=BigDecimal.ZERO;
    protected OrderDetail(){}
    public OrderDetail(Order order, Long bookId, int quantity, BigDecimal unitPrice){this.salesOrder=order;this.bookId=bookId;this.id=new OrderDetailId(salesOrder.getId(),bookId);this.quantity=quantity;this.unitPrice=unitPrice;this.discountPercent=BigDecimal.ZERO;}
    @PrePersist void ensureId(){if(id==null && salesOrder!=null && salesOrder.getId()!=null)id=new OrderDetailId(salesOrder.getId(),bookId);}
    public OrderDetailId getId(){return id;} public Order getOrder(){return salesOrder;} public Long getBookId(){return bookId;}
    public int getQuantity(){return quantity;} public BigDecimal getUnitPrice(){return unitPrice;} public BigDecimal getDiscountPercent(){return discountPercent;}
}
