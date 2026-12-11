package com.bookstore.config;

import com.bookstore.entity.Role;
import com.bookstore.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Creates one test account per role on startup when app.test-accounts.enabled=true
 * (admin/manager in employee, customer in customer).
 * Passwords come from environment variables.
 */
@Component
@ConditionalOnProperty(name = "app.test-accounts.enabled", havingValue = "true")
public class TestAccountInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(TestAccountInitializer.class);

    private final UserService userService;
    private final String adminPassword;
    private final String managerPassword;
    private final String customerPassword;

    public TestAccountInitializer(UserService userService,
                                  @Value("${app.test-accounts.admin-password}") String adminPassword,
                                  @Value("${app.test-accounts.manager-password}") String managerPassword,
                                  @Value("${app.test-accounts.customer-password}") String customerPassword) {
        this.userService = userService;
        this.adminPassword = adminPassword;
        this.managerPassword = managerPassword;
        this.customerPassword = customerPassword;
    }

    @Override
    public void run(String... args) {
        createIfMissing("admin@test.com", "Quản trị", "Viên", adminPassword, Role.ADMIN);
        createIfMissing("manager@test.com", "Quản lý", "Cửa hàng", managerPassword, Role.MANAGER);
        createIfMissing("customer@test.com", "Khách hàng", "Mẫu", customerPassword, Role.CUSTOMER);
    }

    private void createIfMissing(String email, String lastName, String firstName, String password, Role role) {
        if (password == null || password.isBlank()) {
            log.warn("Bỏ qua tài khoản test {} vì chưa cấu hình mật khẩu", email);
            return;
        }
        if (!userService.isEmailTaken(email)) {
            userService.createAccount(lastName, firstName, email, null, password, role);
            log.info("Đã tạo tài khoản test {} ({})", email, role);
        }
    }
}
