package com.bookstore.controller;

import com.bookstore.dto.RegisterForm;
import com.bookstore.entity.Role;
import com.bookstore.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Login and register pages. POST /login and /logout are handled by Spring Security. */
@Controller
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error,
                            @RequestParam(required = false) String logout,
                            Model model) {
        // Map the error code in the URL to a readable message
        if ("locked".equals(error)) {
            model.addAttribute("loginError", "Account locked for " + UserService.LOCK_MINUTES
                    + " minutes after " + UserService.MAX_FAILED_ATTEMPTS + " failed login attempts. Please try again later.");
        } else if ("disabled".equals(error)) {
            model.addAttribute("loginError", "This account has been disabled. Please contact an administrator.");
        } else if ("roleChanged".equals(error)) {
            model.addAttribute("loginError", "Your account role changed. Please log in again.");
        } else if (error != null) {
            model.addAttribute("loginError", "Incorrect email or password.");
        }
        if (logout != null) {
            model.addAttribute("logoutMessage", "You have been logged out.");
        }
        return "auth/login";
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form,
                           BindingResult bindingResult,
                           RedirectAttributes redirectAttributes) {
        // Check duplicates first so the errors show under the email/phone fields
        if (!bindingResult.hasFieldErrors("email") && userService.isEmailTaken(form.getEmail())) {
            bindingResult.rejectValue("email", "duplicate", "This email is already registered");
        }
        if (!bindingResult.hasFieldErrors("phone") && userService.isPhoneTaken(form.getPhone(), Role.CUSTOMER)) {
            bindingResult.rejectValue("phone", "duplicate", "This phone number is already registered");
        }

        // On errors, show the form again (password fields are not refilled)
        if (bindingResult.hasErrors()) {
            return "auth/register";
        }

        userService.register(form);
        redirectAttributes.addFlashAttribute("successMessage", "Registration successful! Please log in.");
        return "redirect:/login";
    }
}
