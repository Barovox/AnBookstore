package com.bookstore.person3.controller;
import com.bookstore.service.UserService;
import com.bookstore.person3.service.WishlistService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
@Controller @RequestMapping("/wishlist")
public class WishlistController {
 private final WishlistService wishlist;private final UserService users;
 public WishlistController(WishlistService wishlist,UserService users){this.wishlist=wishlist;this.users=users;}
 @GetMapping public String view(Model model){model.addAttribute("books",wishlist.list(users.getCurrentCustomer()));return "wishlist/index";}
 @PostMapping("/{bookId}/add") public String add(@PathVariable Long bookId,RedirectAttributes ra){wishlist.add(users.getCurrentCustomer(),bookId);ra.addFlashAttribute("success","Đã thêm vào danh sách yêu thích.");return "redirect:/wishlist";}
 @PostMapping("/{bookId}/remove") public String remove(@PathVariable Long bookId,RedirectAttributes ra){wishlist.remove(users.getCurrentCustomer(),bookId);ra.addFlashAttribute("success","Đã xoá khỏi danh sách yêu thích.");return "redirect:/wishlist";}
 @PostMapping("/{bookId}/move-tocart") public String move(@PathVariable Long bookId,RedirectAttributes ra){wishlist.moveToCart(users.getCurrentCustomer(),bookId);ra.addFlashAttribute("success","Đã chuyển sách vào giỏ hàng.");return "redirect:/wishlist";}
}
