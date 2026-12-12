package com.bookstore.controller;

import com.bookstore.dto.AdminUserForm;
import com.bookstore.entity.Account;
import com.bookstore.entity.AccountType;
import com.bookstore.entity.AccountView;
import com.bookstore.entity.Employee;
import com.bookstore.entity.Role;
import com.bookstore.service.UserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

    private static final List<Integer> PAGE_SIZES = List.of(10, 20, 50, 100);
    // Roles an employee can switch between
    private static final List<Role> EMPLOYEE_ROLES = List.of(Role.ADMIN, Role.MANAGER);

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String listUsers(@RequestParam(required = false) String keyword,
                            @RequestParam(required = false) Role role,
                            @RequestParam(required = false) Boolean active,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "10") int size,
                            @RequestParam(defaultValue = "newest") String sort,
                            Model model) {
        // Allowed page sizes: 10/20/50/100, default 10
        int pageSize = PAGE_SIZES.contains(size) ? size : 10;
        Pageable pageable = PageRequest.of(Math.max(page, 0), pageSize, toSort(sort));

        Page<AccountView> users = userService.searchUsers(keyword, role, active, createdFrom, createdTo, pageable);

        // Keep filters for the form and pagination links
        model.addAttribute("users", users);
        model.addAttribute("keyword", keyword);
        model.addAttribute("role", role);
        model.addAttribute("active", active);
        model.addAttribute("createdFrom", createdFrom);
        model.addAttribute("createdTo", createdTo);
        model.addAttribute("size", pageSize);
        model.addAttribute("sort", sort);
        model.addAttribute("roles", Role.values());
        model.addAttribute("employeeRoles", EMPLOYEE_ROLES);
        model.addAttribute("pageSizes", PAGE_SIZES);
        model.addAttribute("baseUrl", buildBaseUrl(keyword, role, active, createdFrom, createdTo, pageSize, sort));
        return "admin/users/list";
    }

    @GetMapping("/new")
    public String newUserForm(Model model) {
        model.addAttribute("form", new AdminUserForm());
        model.addAttribute("roles", Role.values());
        return "admin/users/form";
    }

    @PostMapping
    public String createUser(@Valid @ModelAttribute("form") AdminUserForm form,
                             BindingResult bindingResult,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        if (!bindingResult.hasFieldErrors("email") && userService.isEmailTaken(form.getEmail())) {
            bindingResult.rejectValue("email", "duplicate", "This email is already registered");
        }
        if (!bindingResult.hasFieldErrors("phone") && userService.isPhoneTaken(form.getPhone(), form.getRole())) {
            bindingResult.rejectValue("phone", "duplicate", "This phone number is already registered");
        }
        if (bindingResult.hasErrors()) {
            model.addAttribute("roles", Role.values());
            return "admin/users/form";
        }
        Account created = userService.createUserByAdmin(form);
        redirectAttributes.addFlashAttribute("successMessage", "Created account " + created.getEmail());
        return "redirect:/admin/users";
    }

    /** Locks an active account, unlocks a locked one. type = customer | employee. */
    @PostMapping("/{type}/{id}/lock")
    public String toggleLock(@PathVariable String type, @PathVariable Long id,
                             RedirectAttributes redirectAttributes) {
        Account account = userService.toggleActive(AccountType.fromPath(type), id);
        String message = account.isActive() ? "Unlocked account " : "Locked account ";
        redirectAttributes.addFlashAttribute("successMessage", message + account.getEmail());
        return "redirect:/admin/users";
    }

    /** Employees only: ADMIN <-> MANAGER. */
    @PostMapping("/employee/{id}/role")
    public String changeRole(@PathVariable Long id, @RequestParam Role role,
                             RedirectAttributes redirectAttributes) {
        Employee employee = userService.changeRole(id, role);
        redirectAttributes.addFlashAttribute("successMessage",
                "Changed the role of " + employee.getEmail() + " to " + role.getLabel());
        return "redirect:/admin/users";
    }

    private Sort toSort(String sort) {
        return switch (sort) {
            case "oldest" -> Sort.by("createdAt").ascending();
            case "name" -> Sort.by("fullName").ascending().and(Sort.by("email").ascending());
            case "email" -> Sort.by("email").ascending();
            default -> Sort.by("createdAt").descending().and(Sort.by("key").descending());
        };
    }

    /** Pagination base URL that keeps the current filters. */
    private String buildBaseUrl(String keyword, Role role, Boolean active,
                                LocalDate createdFrom, LocalDate createdTo, int size, String sort) {
        return UriComponentsBuilder.fromPath("/admin/users")
                .queryParam("keyword", keyword == null ? "" : keyword)
                .queryParam("role", role == null ? "" : role.name())
                .queryParam("active", active == null ? "" : active)
                .queryParam("createdFrom", createdFrom == null ? "" : createdFrom)
                .queryParam("createdTo", createdTo == null ? "" : createdTo)
                .queryParam("size", size)
                .queryParam("sort", sort)
                .encode()
                .build()
                .toUriString();
    }
}
