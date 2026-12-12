package com.bookstore.controller;

import com.bookstore.dto.ReviewForm;
import com.bookstore.service.ReviewService;
import com.bookstore.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ReviewController {

    private final ReviewService reviews;
    private final UserService users;

    public ReviewController(ReviewService reviews, UserService users) {
        this.reviews = reviews;
        this.users = users;
    }

    @PostMapping("/books/{bookId}/reviews")
    public String create(@PathVariable Long bookId, @Valid @ModelAttribute("reviewForm") ReviewForm form,
                         BindingResult result, RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", "Rating must be between 1 and 5.");
            return "redirect:/books/" + bookId;
        }
        reviews.create(users.getCurrentCustomer(), bookId, form);
        redirectAttributes.addFlashAttribute("success", "Thank you for your review.");
        return "redirect:/books/" + bookId;
    }

    @GetMapping("/my/reviews")
    public String myReviews(Model model) {
        model.addAttribute("reviews", reviews.forCustomer(users.getCurrentCustomer().getId()));
        model.addAttribute("reviewForm", new ReviewForm());
        return "review/my";
    }

    @PostMapping("/my/reviews/{reviewId}")
    public String update(@PathVariable Long reviewId, @Valid @ModelAttribute("reviewForm") ReviewForm form,
                         BindingResult result, RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", "Rating must be between 1 and 5.");
            return "redirect:/my/reviews";
        }
        reviews.update(users.getCurrentCustomer(), reviewId, form);
        redirectAttributes.addFlashAttribute("success", "Review updated.");
        return "redirect:/my/reviews";
    }

    @PostMapping("/my/reviews/{reviewId}/delete")
    public String delete(@PathVariable Long reviewId, RedirectAttributes redirectAttributes) {
        reviews.delete(users.getCurrentCustomer(), reviewId);
        redirectAttributes.addFlashAttribute("success", "Review deleted.");
        return "redirect:/my/reviews";
    }
}
