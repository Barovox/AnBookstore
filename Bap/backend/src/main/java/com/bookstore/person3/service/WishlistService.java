package com.bookstore.person3.service;

import com.bookstore.entity.Customer;
import com.bookstore.person3.dto.BookSummary;
import com.bookstore.person3.entity.WishlistItem;
import com.bookstore.person3.repository.WishlistItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service @Transactional
public class WishlistService {
 private final WishlistItemRepository items; private final BookInventoryService books; private final CartService cart;
 public WishlistService(WishlistItemRepository items,BookInventoryService books,CartService cart){this.items=items;this.books=books;this.cart=cart;}
 @Transactional(readOnly=true) public List<BookSummary> list(Customer c){return items.findByCustomerIdOrderByCreatedAtDesc(c.getId()).stream().map(i->books.getActive(i.getBookId())).toList();}
 public void add(Customer c,Long bookId){books.getActive(bookId);if(items.findByCustomerIdAndBookId(c.getId(),bookId).isEmpty()){WishlistItem i=new WishlistItem();i.setCustomer(c);i.setBookId(bookId);items.save(i);}}
 public void remove(Customer c,Long bookId){items.deleteByCustomerIdAndBookId(c.getId(),bookId);}
 public void moveToCart(Customer c,Long bookId){if(items.findByCustomerIdAndBookId(c.getId(),bookId).isEmpty())return;cart.add(c,bookId,1);remove(c,bookId);}
}
