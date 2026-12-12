package com.bookstore.person3.service;

import com.bookstore.entity.Customer;
import com.bookstore.exception.BusinessException;
import com.bookstore.exception.NotFoundException;
import com.bookstore.person3.dto.*;
import com.bookstore.person3.entity.*;
import com.bookstore.person3.repository.*;
import com.bookstore.service.AuditService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service @Transactional
public class OrderService {
 private final OrderRepository orders; private final OrderDetailRepository details; private final CartItemRepository carts;
 private final BookInventoryService books; private final AuditService audit;
 public OrderService(OrderRepository orders,OrderDetailRepository details,CartItemRepository carts,BookInventoryService books,AuditService audit){this.orders=orders;this.details=details;this.carts=carts;this.books=books;this.audit=audit;}
 public Order checkout(Customer customer,CheckoutForm form){
  List<CartItem> items=carts.findByCustomerIdOrderByCreatedAtAsc(customer.getId()); if(items.isEmpty())throw new BusinessException("EMPTY_CART","Giỏ hàng đang trống");
  List<BookSummary> snapshots=new ArrayList<>();for(CartItem i:items){BookSummary b=books.getActive(i.getBookId());if(i.getQuantity()>b.availableStock())throw new BusinessException("OUT_OF_STOCK","Sách '"+b.title()+"' không đủ tồn kho");snapshots.add(b);}
  Order order=new Order();order.setCustomer(customer);order.setRecipientName(form.getRecipientName().trim());order.setRecipientPhone(form.getRecipientPhone().trim());order.setShippingAddress(form.getShippingAddress().trim());order.setShippingCity(form.getShippingCity().trim());order.setShippingPostal(form.getShippingPostal());order.setShippingCountry(form.getShippingCountry()==null||form.getShippingCountry().isBlank()?"Vietnam":form.getShippingCountry().trim());order.setCustomerNote(form.getCustomerNote());order.setShippingFee(BigDecimal.ZERO);order.setDiscountAmount(BigDecimal.ZERO);
  orders.saveAndFlush(order);
  for(int n=0;n<items.size();n++){CartItem item=items.get(n);BookSummary b=snapshots.get(n);books.decreaseStock(item.getBookId(),item.getQuantity());details.save(new OrderDetail(order,item.getBookId(),item.getQuantity(),b.price()));}
  carts.deleteByCustomerId(customer.getId());audit.log("CREATE","Order",order.getId());return order;
 }
 @Transactional(readOnly=true) public Page<Order> myOrders(Customer c,Pageable p){return orders.findByCustomerIdOrderByOrderDateDesc(c.getId(),p);}
 @Transactional(readOnly=true) public Order getMyOrder(Customer c,Long id){return orders.findByIdAndCustomerId(id,c.getId()).orElseThrow(()->new NotFoundException("Không tìm thấy đơn hàng"));}
 public void cancelByCustomer(Customer c,Long id){Order o=orders.findByIdForUpdate(id).orElseThrow(()->new NotFoundException("Không tìm thấy đơn hàng"));if(!o.getCustomer().getId().equals(c.getId()))throw new NotFoundException("Không tìm thấy đơn hàng");if(o.getStatus()!=OrderStatus.PENDING)throw new BusinessException("ORDER_CANNOT_CANCEL","Chỉ đơn Pending mới được huỷ");cancelAndRestock(o);}
 public void updateStatus(Long id,OrderStatus next){Order o=orders.findByIdForUpdate(id).orElseThrow(()->new NotFoundException("Không tìm thấy đơn hàng"));OrderStatus current=o.getStatus();
  if(current==next)return;
  boolean allowed=switch(current){case PENDING->next==OrderStatus.CONFIRMED||next==OrderStatus.CANCELLED;case CONFIRMED->next==OrderStatus.PROCESSING||next==OrderStatus.CANCELLED;case PROCESSING->next==OrderStatus.SHIPPED||next==OrderStatus.CANCELLED;case SHIPPED->next==OrderStatus.DELIVERED||next==OrderStatus.RETURNED;default->false;};
  if(!allowed)throw new BusinessException("INVALID_ORDER_TRANSITION","Không thể chuyển trạng thái từ "+current+" sang "+next);
  if(next==OrderStatus.CANCELLED)restock(o);o.setStatus(next);if(next==OrderStatus.DELIVERED)o.setCompletedAt(OffsetDateTime.now());audit.log("STATUS","Order",id);
 }
 private void cancelAndRestock(Order o){restock(o);o.setStatus(OrderStatus.CANCELLED);audit.log("STATUS","Order",o.getId());}
 private void restock(Order o){for(OrderDetail d:details.findByOrderId(o.getId()))books.increaseStock(d.getBookId(),d.getQuantity());}
 @Transactional(readOnly=true) public boolean hasDelivered(Long userId,Long bookId){return orders.hasDeliveredBook(userId,bookId);}
 @Transactional(readOnly=true) public Page<Order> managerSearch(OrderStatus status,LocalDate from,LocalDate to,BigDecimal minAmount,BigDecimal maxAmount,String keyword,Pageable p){if(from!=null&&to!=null&&from.isAfter(to))throw new BusinessException("INVALID_DATE_RANGE","Ngày bắt đầu không được sau ngày kết thúc");if(minAmount!=null&&minAmount.signum()<0||maxAmount!=null&&maxAmount.signum()<0)throw new BusinessException("INVALID_AMOUNT","Giá trị lọc không được âm");if(minAmount!=null&&maxAmount!=null&&minAmount.compareTo(maxAmount)>0)throw new BusinessException("INVALID_AMOUNT_RANGE","Giá trị tối thiểu không được lớn hơn tối đa");OffsetDateTime f=from==null?null:from.atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime();OffsetDateTime t=to==null?null:to.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime();return orders.findAll(OrderSpecifications.managerSearch(status,f,t,keyword,minAmount,maxAmount),PageRequest.of(p.getPageNumber(),p.getPageSize(),Sort.by(Sort.Direction.DESC,"orderDate")));}
 @Transactional(readOnly=true) public Order findManagerOrder(Long id){return orders.findById(id).orElseThrow(()->new NotFoundException("Không tìm thấy đơn hàng"));}
 @Transactional(readOnly=true) public List<OrderDetail> details(Long orderId){return details.findByOrderId(orderId);}
 public void cancelExpiredPending(){List<Order> expired=orders.findByStatusAndOrderDateBefore(OrderStatus.PENDING,OffsetDateTime.now().minusHours(24));for(Order o:expired){Order locked=orders.findByIdForUpdate(o.getId()).orElse(null);if(locked!=null&&locked.getStatus()==OrderStatus.PENDING)cancelAndRestock(locked);}}
}
