package com.bookstore.person3.controller;
import com.bookstore.person3.service.RecommendService;
import com.bookstore.service.UserService;
import com.bookstore.entity.Customer;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import com.bookstore.person3.dto.BookSummary;
@RestController @RequestMapping("/api/v1/recommendations")
public class RecommendationController {
 private final RecommendService recommend;private final UserService users;
 public RecommendationController(RecommendService recommend,UserService users){this.recommend=recommend;this.users=users;}
 @GetMapping public List<BookSummary> get(){Long id=0L;try{Customer c=users.getCurrentCustomer();id=c.getId();}catch(AccessDeniedException ignored){}return recommend.recommend(id,8);}
}
