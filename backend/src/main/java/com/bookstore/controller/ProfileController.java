package com.bookstore.controller;

import com.bookstore.dto.ChangePasswordForm;
import com.bookstore.dto.ProfileForm;
import com.bookstore.entity.Account;
import com.bookstore.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/profile")
public class ProfileController {

    private final UserService userService;

    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String viewProfile(Model model) {
        Account currentUser = userService.getCurrentUser();
        model.addAttribute("user", currentUser);
        model.addAttribute("form", ProfileForm.from(currentUser));
        return "profile/index";
    }

    @PostMapping
    public String updateProfile(@Valid @ModelAttribute("form") ProfileForm form,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("user", userService.getCurrentUser());
            return "profile/index";
        }
        userService.updateProfile(form);
        redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật hồ sơ.");
        return "redirect:/profile";
    }

    @GetMapping("/password")
    public String changePasswordPage(Model model) {
        model.addAttribute("form", new ChangePasswordForm());
        return "profile/password";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("form") ChangePasswordForm form,
                                 BindingResult bindingResult,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "profile/password";
        }
        // Wrong current password -> BusinessException -> GlobalExceptionHandler
        userService.changePassword(form);
        redirectAttributes.addFlashAttribute("successMessage", "Đổi mật khẩu thành công.");
        return "redirect:/profile";
    }
}
