package com.bookstore.person3.service;
import com.bookstore.person3.dto.BookSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
@Service public class PurchasedBookService {
 private final JdbcTemplate jdbc;
 public PurchasedBookService(JdbcTemplate jdbc){this.jdbc=jdbc;}
 @Transactional(readOnly=true) public List<BookSummary> findDelivered(Long customerId){
  return jdbc.query("select distinct b.book_id,b.title,c.category_name,b.list_price,b.cover_image_url,coalesce(i.quantity_on_hand-i.quantity_reserved,0) available from bookstore.sales_order so join bookstore.order_details od on od.order_id=so.order_id join bookstore.book b on b.book_id=od.book_id join bookstore.category c on c.category_id=b.category_id left join bookstore.book_inventory i on i.book_id=b.book_id where so.customer_id=? and so.order_status='Delivered' order by b.title",(rs,n)->new BookSummary(rs.getLong("book_id"),rs.getString("title"),rs.getString("category_name"),rs.getBigDecimal("list_price"),rs.getString("cover_image_url"),rs.getInt("available")),customerId);
 }
}
