package com.bookstore.person3.controller;
import com.bookstore.entity.Customer;
import com.bookstore.person3.service.OrderService;
import com.bookstore.person3.service.PurchasedBookService;
import com.bookstore.service.UserService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
@Controller @RequestMapping("/my")
public class MyOrderController {
 private final OrderService orders;private final PurchasedBookService purchased;private final UserService users;
 public MyOrderController(OrderService orders,PurchasedBookService purchased,UserService users){this.orders=orders;this.purchased=purchased;this.users=users;}
 @GetMapping("/orders") public String list(@RequestParam(defaultValue="0") int page,Model model){Customer c=users.getCurrentCustomer();model.addAttribute("orders",orders.myOrders(c,PageRequest.of(Math.max(0,page),10)));return "order/list";}
 @GetMapping("/orders/{id}") public String detail(@PathVariable Long id,Model model){Customer c=users.getCurrentCustomer();var o=orders.getMyOrder(c,id);model.addAttribute("order",o);model.addAttribute("details",orders.details(id));return "order/detail";}
 @PostMapping("/orders/{id}/cancel") public String cancel(@PathVariable Long id,RedirectAttributes ra){orders.cancelByCustomer(users.getCurrentCustomer(),id);ra.addFlashAttribute("success","Đã huỷ đơn hàng và hoàn lại tồn kho.");return "redirect:/my/orders/"+id;}
 @GetMapping("/purchased") public String purchased(Model model){model.addAttribute("books",purchased.findDelivered(users.getCurrentCustomer().getId()));return "order/purchased";}
}
