package com.bookstore.person3.entity;

import com.bookstore.entity.Customer;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity(name="SalesOrder")
@Table(name="sales_order")
public class Order {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="order_id") private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="customer_id", nullable=false) private Customer customer;
    @Column(name="order_date", nullable=false) private OffsetDateTime orderDate;
    @Convert(converter=OrderStatusConverter.class) @Column(name="order_status", nullable=false, length=20) private OrderStatus status=OrderStatus.PENDING;
    @Column(name="recipient_name", nullable=false, length=150) private String recipientName;
    @Column(name="recipient_phone", nullable=false, length=30) private String recipientPhone;
    @Column(name="shipping_address", nullable=false, length=255) private String shippingAddress;
    @Column(name="shipping_city", nullable=false, length=100) private String shippingCity;
    @Column(name="shipping_postal", length=20) private String shippingPostal;
    @Column(name="shipping_country", nullable=false, length=100) private String shippingCountry="Vietnam";
    @Column(name="shipping_fee", nullable=false, precision=12, scale=2) private BigDecimal shippingFee=BigDecimal.ZERO;
    @Column(name="discount_amount", nullable=false, precision=12, scale=2) private BigDecimal discountAmount=BigDecimal.ZERO;
    @Column(name="customer_note", columnDefinition="text") private String customerNote;
    @Column(name="completed_at") private OffsetDateTime completedAt;
    @PrePersist void onCreate(){if(orderDate==null)orderDate=OffsetDateTime.now();}
    public Long getId(){return id;} public Customer getCustomer(){return customer;} public void setCustomer(Customer v){customer=v;}
    public OffsetDateTime getOrderDate(){return orderDate;} public OrderStatus getStatus(){return status;} public void setStatus(OrderStatus v){status=v;}
    public String getRecipientName(){return recipientName;} public void setRecipientName(String v){recipientName=v;}
    public String getRecipientPhone(){return recipientPhone;} public void setRecipientPhone(String v){recipientPhone=v;}
    public String getShippingAddress(){return shippingAddress;} public void setShippingAddress(String v){shippingAddress=v;}
    public String getShippingCity(){return shippingCity;} public void setShippingCity(String v){shippingCity=v;}
    public String getShippingPostal(){return shippingPostal;} public void setShippingPostal(String v){shippingPostal=v;}
    public String getShippingCountry(){return shippingCountry;} public void setShippingCountry(String v){shippingCountry=v;}
    public BigDecimal getShippingFee(){return shippingFee;} public void setShippingFee(BigDecimal v){shippingFee=v;}
    public BigDecimal getDiscountAmount(){return discountAmount;} public void setDiscountAmount(BigDecimal v){discountAmount=v;}
    public String getCustomerNote(){return customerNote;} public void setCustomerNote(String v){customerNote=v;}
    public OffsetDateTime getCompletedAt(){return completedAt;} public void setCompletedAt(OffsetDateTime v){completedAt=v;}
}
