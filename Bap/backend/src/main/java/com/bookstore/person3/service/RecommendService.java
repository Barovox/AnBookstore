package com.bookstore.person3.service;

import com.bookstore.person3.dto.BookSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class RecommendService {
 private final JdbcTemplate jdbc;
 public RecommendService(JdbcTemplate jdbc){this.jdbc=jdbc;}
 @Transactional(readOnly=true)
 public List<BookSummary> recommend(Long customerId,int limit){
  int safeLimit=Math.max(1,Math.min(limit,12));
  String sql="with favourite_category as (select b.category_id from bookstore.view_history vh join bookstore.book b on b.book_id=vh.book_id where vh.customer_id=? group by b.category_id order by count(*) desc limit 1), purchased as (select distinct od.book_id from bookstore.sales_order so join bookstore.order_details od on od.order_id=so.order_id where so.customer_id=? and so.order_status not in ('Cancelled','Returned')), sales as (select od.book_id,sum(od.quantity) units from bookstore.order_details od join bookstore.sales_order so on so.order_id=od.order_id where so.order_status in ('Delivered','Shipped','Processing') group by od.book_id) select b.book_id,b.title,c.category_name,b.list_price,b.cover_image_url,coalesce(i.quantity_on_hand-i.quantity_reserved,0) available from bookstore.book b join bookstore.category c on c.category_id=b.category_id left join bookstore.book_inventory i on i.book_id=b.book_id left join sales s on s.book_id=b.book_id where b.is_active=true and coalesce(i.quantity_on_hand-i.quantity_reserved,0)>0 and not exists(select 1 from purchased p where p.book_id=b.book_id) and (not exists(select 1 from favourite_category) or b.category_id=(select category_id from favourite_category)) order by coalesce(s.units,0) desc,b.created_at desc limit ?";
  List<BookSummary> result=jdbc.query(sql,(rs,n)->new BookSummary(rs.getLong("book_id"),rs.getString("title"),rs.getString("category_name"),rs.getBigDecimal("list_price"),rs.getString("cover_image_url"),rs.getInt("available")),customerId,customerId,safeLimit);
  if(result.isEmpty())return jdbc.query("select b.book_id,b.title,c.category_name,b.list_price,b.cover_image_url,coalesce(i.quantity_on_hand-i.quantity_reserved,0) available from bookstore.book b join bookstore.category c on c.category_id=b.category_id left join bookstore.book_inventory i on i.book_id=b.book_id where b.is_active=true and coalesce(i.quantity_on_hand-i.quantity_reserved,0)>0 and not exists(select 1 from bookstore.sales_order so join bookstore.order_details od on od.order_id=so.order_id where so.customer_id=? and od.book_id=b.book_id and so.order_status not in ('Cancelled','Returned')) order by b.created_at desc limit ?",(rs,n)->new BookSummary(rs.getLong("book_id"),rs.getString("title"),rs.getString("category_name"),rs.getBigDecimal("list_price"),rs.getString("cover_image_url"),rs.getInt("available")),customerId,safeLimit);
  return result;
 }
}
