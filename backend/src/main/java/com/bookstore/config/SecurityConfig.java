package com.bookstore.config;

import com.bookstore.service.UserService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

/** URL rules by role, session form login, BCrypt, CSRF and a CSP header. */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Scripts/styles only from this site and the jsDelivr CDN
    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'self'; "
            + "script-src 'self' https://cdn.jsdelivr.net; "
            + "style-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net; "
            + "font-src 'self' https://cdn.jsdelivr.net; "
            + "img-src 'self' data:; "
            + "connect-src 'self' https://cdn.jsdelivr.net; "
            + "frame-ancestors 'none'; "
            + "form-action 'self'";

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   LoginSuccessHandler loginSuccessHandler,
                                                   LoginFailureHandler loginFailureHandler,
                                                   UserService userService) throws Exception {
        http
            // 1. URL rules (first match wins)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/css/**", "/js/**", "/images/**", "/uploads/**", "/favicon.ico").permitAll()
                .requestMatchers("/error", "/error/**").permitAll()
                .requestMatchers("/login", "/register").permitAll()
                .requestMatchers("/admin/**", "/api/v1/reports/**").hasRole("ADMIN")
                .requestMatchers("/manager/**").hasAnyRole("MANAGER", "ADMIN")
                .requestMatchers("/cart/**", "/checkout/**", "/wishlist/**", "/my/**").hasRole("CUSTOMER")
                // Must come before the public /books/** rule
                .requestMatchers(HttpMethod.POST, "/books/*/reviews").hasRole("CUSTOMER")
                .requestMatchers("/", "/books/**", "/api/v1/recommendations").permitAll()
                .anyRequest().authenticated())

            // 2. Form login with session
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .successHandler(loginSuccessHandler)
                .failureHandler(loginFailureHandler)
                .permitAll())

            // 3. Logout (POST with CSRF token)
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .deleteCookies("JSESSIONID")
                .permitAll())

            // 4. Security headers
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)));

        http.addFilterBefore(new AccountStatusFilter(userService), AuthorizationFilter.class);
        return http.build();
    }
}
