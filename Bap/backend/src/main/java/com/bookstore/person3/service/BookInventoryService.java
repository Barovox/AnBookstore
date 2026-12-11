package com.bookstore.person3.service;

import com.bookstore.exception.BusinessException;
import com.bookstore.exception.NotFoundException;
import com.bookstore.person3.dto.BookSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

/** Adapter to Person 2's current Barovox schema. Once BookService is merged, this class can delegate to it. */
@Service
public class BookInventoryService {
    private final JdbcTemplate jdbc;
    public BookInventoryService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @Transactional(readOnly=true)
    public BookSummary getActive(Long bookId){
        BookSummary result = jdbc.query("select b.book_id,b.title,c.category_name,b.list_price,b.cover_image_url, greatest(i.quantity_on_hand-i.quantity_reserved,0) available " +
                "from bookstore.book b join bookstore.category c on c.category_id=b.category_id left join bookstore.book_inventory i on i.book_id=b.book_id " +
                "where b.book_id=? and b.is_active=true", rs -> rs.next()?new BookSummary(rs.getLong("book_id"),rs.getString("title"),rs.getString("category_name"),rs.getBigDecimal("list_price"),rs.getString("cover_image_url"),rs.getInt("available")):null, bookId);
        if (result == null) throw new NotFoundException("Không tìm thấy sách hoặc sách đã ngừng kinh doanh");
        return result;
    }
    @Transactional
    public void decreaseStock(Long bookId,int quantity){
        if(quantity<1) throw new BusinessException("INVALID_QUANTITY","Số lượng không hợp lệ");
        int changed=jdbc.update("update bookstore.book_inventory set quantity_on_hand=quantity_on_hand-?, updated_at=current_timestamp where book_id=? and quantity_on_hand-quantity_reserved>=?",quantity,bookId,quantity);
        if(changed==0) throw new BusinessException("OUT_OF_STOCK","Sách không đủ tồn kho. Vui lòng cập nhật lại giỏ hàng.");
    }
    @Transactional
    public void increaseStock(Long bookId,int quantity){
        if(quantity<1)return;
        int changed=jdbc.update("update bookstore.book_inventory set quantity_on_hand=quantity_on_hand+?, updated_at=current_timestamp where book_id=?",quantity,bookId);
        if(changed==0) throw new NotFoundException("Không tìm thấy tồn kho của sách #"+bookId);
    }
}
