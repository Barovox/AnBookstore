package com.bookstore.person3.service;

import com.bookstore.entity.Customer;
import com.bookstore.repository.CustomerRepository;
import com.bookstore.person3.entity.ViewHistory;
import com.bookstore.person3.repository.ViewHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional
public class ViewHistoryService {
 private final ViewHistoryRepository history; private final BookInventoryService books; private final CustomerRepository customers;
 public ViewHistoryService(ViewHistoryRepository history,BookInventoryService books,CustomerRepository customers){this.history=history;this.books=books;this.customers=customers;}
 public void record(Long userId,Long bookId){
  // The userId contract is the customer_id in the current authentication schema.
  Customer customer=customers.getReferenceById(userId);
  books.getActive(bookId); ViewHistory v=new ViewHistory();v.setCustomer(customer);v.setBookId(bookId);history.save(v);
 }
 public void record(Customer customer,Long bookId){books.getActive(bookId);ViewHistory v=new ViewHistory();v.setCustomer(customer);v.setBookId(bookId);history.save(v);}
}
