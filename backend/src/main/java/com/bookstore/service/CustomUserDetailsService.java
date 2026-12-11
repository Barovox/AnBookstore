package com.bookstore.service;

import com.bookstore.entity.Account;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Loads an employee or a customer by email for Spring Security (password and lock checks are done by Spring). */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserService userService;

    public CustomUserDetailsService(UserService userService) {
        this.userService = userService;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Account account = userService.findAccount(email)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản"));

        return org.springframework.security.core.userdetails.User
                .withUsername(account.getEmail())
                .password(account.getPasswordHash())
                .roles(account.getRole().name())                                    // ROLE_ADMIN / ROLE_MANAGER / ROLE_CUSTOMER
                .disabled(!account.isActive())                                      // disabled by admin -> DisabledException
                .accountLocked(userService.isTemporarilyLocked(account.getEmail())) // 5 failed logins -> LockedException
                .build();
    }
}
