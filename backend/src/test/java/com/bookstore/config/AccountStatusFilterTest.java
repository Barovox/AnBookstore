package com.bookstore.config;

import com.bookstore.entity.Account;
import com.bookstore.entity.Role;
import com.bookstore.service.UserService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountStatusFilterTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void disabledAccountSessionIsInvalidatedAndRedirectedToLogin() throws Exception {
        UserService userService = mock(UserService.class);
        Account account = mock(Account.class);
        when(userService.findAccount("customer@example.com")).thenReturn(Optional.of(account));
        when(account.isActive()).thenReturn(false);
        when(account.getRole()).thenReturn(Role.CUSTOMER);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/checkout");
        request.setServletPath("/checkout");
        MockHttpSession session = new MockHttpSession();
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        authenticateAs("customer@example.com", Role.CUSTOMER);

        new AccountStatusFilter(userService).doFilter(request, response, chain);

        assertEquals("/login?error=disabled", response.getRedirectedUrl());
        assertTrue(session.isInvalid());
        assertNull(chain.getRequest());
        verify(userService).findAccount("customer@example.com");
    }

    @Test
    void activeAccountWithUnchangedRoleContinuesRequest() throws Exception {
        UserService userService = mock(UserService.class);
        Account account = mock(Account.class);
        when(userService.findAccount("customer@example.com")).thenReturn(Optional.of(account));
        when(account.isActive()).thenReturn(true);
        when(account.getRole()).thenReturn(Role.CUSTOMER);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/checkout");
        request.setServletPath("/checkout");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        authenticateAs("customer@example.com", Role.CUSTOMER);

        new AccountStatusFilter(userService).doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    void changedRoleInvalidatesSessionSoOldAuthoritiesCannotBeReused() throws Exception {
        UserService userService = mock(UserService.class);
        Account account = mock(Account.class);
        when(userService.findAccount("manager@example.com")).thenReturn(Optional.of(account));
        when(account.isActive()).thenReturn(true);
        when(account.getRole()).thenReturn(Role.MANAGER);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/users");
        request.setServletPath("/admin/users");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        authenticateAs("manager@example.com", Role.ADMIN);

        new AccountStatusFilter(userService).doFilter(request, response, chain);

        assertEquals("/login?error=roleChanged", response.getRedirectedUrl());
        assertNull(chain.getRequest());
    }

    private static void authenticateAs(String email, Role role) {
        var authentication = new UsernamePasswordAuthenticationToken(
                email, "password", List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
