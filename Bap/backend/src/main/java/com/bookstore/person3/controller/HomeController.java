package com.bookstore.person3.controller;
import com.bookstore.person3.service.RecommendService;
import com.bookstore.service.UserService;
import com.bookstore.entity.Customer;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
@Controller public class HomeController {
 private final RecommendService recommendations; private final UserService users;
 public HomeController(RecommendService recommendations,UserService users){this.recommendations=recommendations;this.users=users;}
 @GetMapping("/") public String home(Model model){Long id=0L;try{Customer c=users.getCurrentCustomer();id=c.getId();}catch(AccessDeniedException ignored){}model.addAttribute("recommendations",recommendations.recommend(id,8));return "index";}
}
