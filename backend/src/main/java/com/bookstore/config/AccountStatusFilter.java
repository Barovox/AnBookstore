package com.bookstore.config;

import com.bookstore.entity.Account;
import com.bookstore.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/** Revalidates account status and role for sessions established before an account change. */
public class AccountStatusFilter extends OncePerRequestFilter {

    private final UserService userService;
    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

    public AccountStatusFilter(UserService userService) {
        this.userService = userService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.equals("/login") || path.equals("/register")
                || path.equals("/error") || path.startsWith("/error/")
                || path.equals("/favicon.ico") || path.startsWith("/css/")
                || path.startsWith("/js/") || path.startsWith("/images/")
                || path.startsWith("/uploads/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            filterChain.doFilter(request, response);
            return;
        }

        Optional<Account> currentAccount = userService.findAccount(authentication.getName());
        boolean accountActive = currentAccount.map(Account::isActive).orElse(false);
        boolean roleUnchanged = currentAccount
                .map(account -> authentication.getAuthorities().size() == 1
                        && authentication.getAuthorities().contains(
                                new SimpleGrantedAuthority("ROLE_" + account.getRole().name())))
                .orElse(false);

        if (!accountActive || !roleUnchanged) {
            logoutHandler.logout(request, response, authentication);
            String error = accountActive ? "roleChanged" : "disabled";
            response.sendRedirect(request.getContextPath() + "/login?error=" + error);
            return;
        }

        filterChain.doFilter(request, response);
    }
}
