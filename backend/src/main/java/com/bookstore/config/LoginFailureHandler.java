package com.bookstore.config;

import com.bookstore.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Counts failed logins (5 failures = 15-minute lock) and redirects back with an error code. */
@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(LoginFailureHandler.class);

    private final UserService userService;

    public LoginFailureHandler(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String errorCode;

        if (exception instanceof LockedException) {
            // Temporarily locked: Spring rejects before checking the password
            errorCode = "locked";
        } else if (exception instanceof DisabledException) {
            // Disabled by admin
            errorCode = "disabled";
        } else {
            // Bad credentials: increase the failure counter
            boolean lockedNow = userService.recordLoginFailure(request.getParameter("email"));
            errorCode = lockedNow ? "locked" : "bad";
        }

        log.warn("Đăng nhập thất bại ({}) từ IP {}", errorCode, request.getRemoteAddr());
        response.sendRedirect(request.getContextPath() + "/login?error=" + errorCode);
    }
}
