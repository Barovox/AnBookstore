package com.bookstore.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Cấu hình bảo mật TẠM THỜI: cho phép mọi request để cả nhóm code và ghép giao diện không bị chặn.
 * Phân quyền theo role sẽ được bật khi làm xong phần đăng nhập.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Băm mật khẩu bằng BCrypt (tự sinh salt cho từng mật khẩu). */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // CSRF vẫn bật mặc định, chỉ mở quyền truy cập mọi URL
        http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
