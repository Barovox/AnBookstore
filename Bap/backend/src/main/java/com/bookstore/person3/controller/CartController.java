package com.bookstore.person3.controller;
import com.bookstore.entity.Customer;
import com.bookstore.person3.service.CartService;
import com.bookstore.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
@Controller @RequestMapping("/cart")
public class CartController {
 private final CartService cart;private final UserService users;
 public CartController(CartService cart,UserService users){this.cart=cart;this.users=users;}
 @GetMapping public String view(Model model){Customer c=users.getCurrentCustomer();model.addAttribute("cart",cart.getCart(c));return "cart/index";}
 @PostMapping("/add") public String add(@RequestParam Long bookId,@RequestParam(defaultValue="1") int quantity,RedirectAttributes ra){cart.add(users.getCurrentCustomer(),bookId,quantity);ra.addFlashAttribute("success","Đã thêm sách vào giỏ hàng.");return "redirect:/cart";}
 @PostMapping("/update") public String update(@RequestParam Long bookId,@RequestParam int quantity,RedirectAttributes ra){cart.update(users.getCurrentCustomer(),bookId,quantity);ra.addFlashAttribute("success","Đã cập nhật giỏ hàng.");return "redirect:/cart";}
 @PostMapping("/remove") public String remove(@RequestParam Long bookId,RedirectAttributes ra){cart.remove(users.getCurrentCustomer(),bookId);ra.addFlashAttribute("success","Đã xoá sách khỏi giỏ.");return "redirect:/cart";}
}
