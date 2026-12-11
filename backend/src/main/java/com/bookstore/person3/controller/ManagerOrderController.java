package com.bookstore.person3.controller;
import com.bookstore.person3.entity.OrderStatus;
import com.bookstore.person3.service.OrderService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.LocalDate;
import java.math.BigDecimal;
@Controller @RequestMapping("/manager/orders")
public class ManagerOrderController {
 private final OrderService orders;
 public ManagerOrderController(OrderService orders){this.orders=orders;}
 @GetMapping public String list(@RequestParam(required=false) OrderStatus status,@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,@RequestParam(required=false) BigDecimal min,@RequestParam(required=false) BigDecimal max,@RequestParam(required=false) String customer,@RequestParam(defaultValue="0") int page,Model model){model.addAttribute("orders",orders.managerSearch(status,from,to,min,max,customer,PageRequest.of(Math.max(0,page),20)));model.addAttribute("statuses",OrderStatus.values());model.addAttribute("selectedStatus",status);model.addAttribute("from",from);model.addAttribute("to",to);model.addAttribute("min",min);model.addAttribute("max",max);model.addAttribute("customer",customer);return "manager/orders";}
 @GetMapping("/{id}") public String detail(@PathVariable Long id,Model model){model.addAttribute("order",orders.findManagerOrder(id));model.addAttribute("details",orders.details(id));model.addAttribute("statuses",OrderStatus.values());return "manager/order-detail";}
 @PostMapping("/{id}/status") public String status(@PathVariable Long id,@RequestParam OrderStatus status,RedirectAttributes ra){orders.updateStatus(id,status);ra.addFlashAttribute("success","Đã cập nhật trạng thái đơn hàng.");return "redirect:/manager/orders/"+id;}
}
