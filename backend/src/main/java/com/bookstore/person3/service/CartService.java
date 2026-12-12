package com.bookstore.person3.service;

import com.bookstore.entity.Customer;
import com.bookstore.exception.BusinessException;
import com.bookstore.person3.dto.*;
import com.bookstore.person3.entity.CartItem;
import com.bookstore.person3.repository.CartItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service @Transactional
public class CartService {
 private final CartItemRepository carts; private final BookInventoryService books;
 public CartService(CartItemRepository carts,BookInventoryService books){this.carts=carts;this.books=books;}
 @Transactional(readOnly=true) public CartView getCart(Customer customer){
  List<CartLine> lines=new ArrayList<>(); BigDecimal subtotal=BigDecimal.ZERO; int count=0;
  for(CartItem item:carts.findByCustomerIdOrderByCreatedAtAsc(customer.getId())){
   BookSummary b=books.getActive(item.getBookId()); BigDecimal line=b.price().multiply(BigDecimal.valueOf(item.getQuantity()));
   lines.add(new CartLine(b.id(),b.title(),b.coverImageUrl(),b.price(),item.getQuantity(),b.availableStock(),line)); subtotal=subtotal.add(line); count+=item.getQuantity();
  }
  return new CartView(lines,subtotal,count);
 }
 public void add(Customer customer,Long bookId,int quantity){
  if(quantity<1||quantity>99)throw new BusinessException("INVALID_QUANTITY","Quantity must be between 1 and 99");
  BookSummary book=books.getActive(bookId); if(book.availableStock()<quantity)throw new BusinessException("OUT_OF_STOCK","Not enough stock");
  CartItem item=carts.findByCustomerIdAndBookId(customer.getId(),bookId).orElseGet(()->{CartItem x=new CartItem();x.setCustomer(customer);x.setBookId(bookId);x.setQuantity(0);return x;});
  if(item.getQuantity()+quantity>book.availableStock())throw new BusinessException("OUT_OF_STOCK","Total quantity in the cart exceeds available stock");
  item.setQuantity(item.getQuantity()+quantity);carts.save(item);
 }
 public void update(Customer customer,Long bookId,int quantity){
  CartItem item=carts.findByCustomerIdAndBookId(customer.getId(),bookId).orElseThrow(()->new BusinessException("CART_ITEM_NOT_FOUND","This item is not in your cart"));
  if(quantity<=0){carts.delete(item);return;} if(quantity>99)throw new BusinessException("INVALID_QUANTITY","Maximum quantity is 99");
  BookSummary b=books.getActive(bookId);if(quantity>b.availableStock())throw new BusinessException("OUT_OF_STOCK","Quantity exceeds available stock");item.setQuantity(quantity);
 }
 public void remove(Customer customer,Long bookId){carts.findByCustomerIdAndBookId(customer.getId(),bookId).ifPresent(carts::delete);}
 public void clear(Customer customer){carts.deleteByCustomerId(customer.getId());}
}
