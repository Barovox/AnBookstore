package com.bookstore.person3.controller;
import com.bookstore.entity.Customer;
import com.bookstore.person3.dto.CheckoutForm;
import com.bookstore.person3.service.CartService;
import com.bookstore.person3.service.OrderService;
import com.bookstore.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
@Controller @RequestMapping("/checkout")
public class CheckoutController {
 private final CartService cart;private final OrderService orders;private final UserService users;
 public CheckoutController(CartService cart,OrderService orders,UserService users){this.cart=cart;this.orders=orders;this.users=users;}
 @GetMapping public String form(Model model){Customer c=users.getCurrentCustomer();if(!model.containsAttribute("form"))model.addAttribute("form",new CheckoutForm());model.addAttribute("cart",cart.getCart(c));return "checkout/index";}
 @PostMapping public String submit(@Valid @ModelAttribute("form") CheckoutForm form,BindingResult result,Model model,RedirectAttributes ra){Customer c=users.getCurrentCustomer();if(result.hasErrors()){model.addAttribute("cart",cart.getCart(c));return "checkout/index";}var order=orders.checkout(c,form);ra.addFlashAttribute("success","Đặt hàng thành công. Mã đơn hàng #"+order.getId());return "redirect:/my/orders/"+order.getId();}
}
