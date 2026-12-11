package com.bookstore.service;

import com.bookstore.dto.AdminUserForm;
import com.bookstore.dto.RegisterForm;
import com.bookstore.entity.Customer;
import com.bookstore.entity.Employee;
import com.bookstore.entity.LoginLock;
import com.bookstore.entity.Role;
import com.bookstore.exception.BusinessException;
import com.bookstore.repository.AccountViewRepository;
import com.bookstore.repository.CustomerRepository;
import com.bookstore.repository.EmployeeRepository;
import com.bookstore.repository.LoginLockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UserService unit tests with mocked repositories (no database). */
class UserServiceTest {

    private CustomerRepository customerRepository;
    private EmployeeRepository employeeRepository;
    private AccountViewRepository accountViewRepository;
    private LoginLockRepository loginLockRepository;
    private PasswordEncoder passwordEncoder;
    private UserService userService;

    // In-memory login_lock table
    private final Map<String, LoginLock> locks = new HashMap<>();

    @BeforeEach
    void setUp() {
        customerRepository = mock(CustomerRepository.class);
        employeeRepository = mock(EmployeeRepository.class);
        accountViewRepository = mock(AccountViewRepository.class);
        loginLockRepository = mock(LoginLockRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserService(customerRepository, employeeRepository, accountViewRepository,
                loginLockRepository, passwordEncoder, mock(AuditService.class));

        // save() returns its argument
        when(customerRepository.save(any(Customer.class))).thenAnswer(call -> call.getArgument(0));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(call -> call.getArgument(0));
        when(employeeRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(customerRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(loginLockRepository.findById(anyString()))
                .thenAnswer(call -> Optional.ofNullable(locks.get(call.<String>getArgument(0))));
        when(loginLockRepository.save(any(LoginLock.class))).thenAnswer(call -> {
            LoginLock lock = call.getArgument(0);
            locks.put(lock.getEmail(), lock);
            return lock;
        });
    }

    @Test
    void register_duplicateEmail_throwsBusinessException() {
        when(customerRepository.existsByEmail("an@gmail.com")).thenReturn(true);

        // Uppercase/padded email still counts as a duplicate
        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.register(registerForm("  AN@gmail.com ")));

        assertEquals("EMAIL_EXISTS", ex.getCode());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void register_emailUsedByEmployee_throwsBusinessException() {
        // Email is the login name, so it must be unique across both tables
        when(employeeRepository.existsByEmail("an@gmail.com")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.register(registerForm("an@gmail.com")));

        assertEquals("EMAIL_EXISTS", ex.getCode());
    }

    @Test
    void register_newEmail_savesCustomerWithHashedPassword() {
        userService.register(registerForm("An@Gmail.com"));

        ArgumentCaptor<Customer> saved = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(saved.capture());
        Customer customer = saved.getValue();
        assertEquals("an@gmail.com", customer.getEmail());
        assertEquals("Nguyễn Văn", customer.getLastName());
        assertEquals("An", customer.getFirstName());
        assertEquals(Role.CUSTOMER, customer.getRole());
        assertTrue(customer.isActive());
        assertNotEquals("Secret@123", customer.getPasswordHash());                 // raw password is not stored
        assertTrue(passwordEncoder.matches("Secret@123", customer.getPasswordHash())); // but can still be verified
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void createUserByAdmin_managerRole_savesEmployee() {
        AdminUserForm form = new AdminUserForm();
        form.setLastName("Trần");
        form.setFirstName("Bình");
        form.setEmail("binh@shop.vn");
        form.setPassword("Secret@123");
        form.setRole(Role.MANAGER);

        userService.createUserByAdmin(form);

        ArgumentCaptor<Employee> saved = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(saved.capture());
        assertEquals(Role.MANAGER, saved.getValue().getRole());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void changeRole_toCustomer_throwsBusinessException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changeRole(1L, Role.CUSTOMER));

        assertEquals("INVALID_ROLE", ex.getCode());
    }

    @Test
    void loginFailure_fourTimes_notLockedYet() {
        existingCustomer();

        for (int i = 0; i < 4; i++) {
            assertFalse(userService.recordLoginFailure("an@gmail.com"));
        }

        assertEquals(4, locks.get("an@gmail.com").getFailedCount());
        assertFalse(userService.isTemporarilyLocked("an@gmail.com"));
    }

    @Test
    void loginFailure_fifthTime_locksFor15Minutes() {
        existingCustomer();

        for (int i = 0; i < 4; i++) {
            userService.recordLoginFailure("an@gmail.com");
        }
        boolean lockedNow = userService.recordLoginFailure("an@gmail.com");

        assertTrue(lockedNow);
        assertTrue(userService.isTemporarilyLocked("an@gmail.com"));
        LoginLock lock = locks.get("an@gmail.com");
        assertEquals(0, lock.getFailedCount());
        // Lock ends ~15 minutes from now (allow a few seconds of drift)
        OffsetDateTime expected = OffsetDateTime.now().plusMinutes(UserService.LOCK_MINUTES);
        assertNotNull(lock.getLockedUntil());
        assertTrue(lock.getLockedUntil().isAfter(expected.minusSeconds(5)));
        assertTrue(lock.getLockedUntil().isBefore(expected.plusSeconds(5)));
    }

    @Test
    void loginSuccess_clearsLock() {
        existingCustomer();
        userService.recordLoginFailure("an@gmail.com");
        userService.recordLoginFailure("an@gmail.com");

        userService.recordLoginSuccess("an@gmail.com");

        verify(loginLockRepository).delete(locks.get("an@gmail.com"));
    }

    @Test
    void loginFailure_unknownEmail_doesNothing() {
        assertFalse(userService.recordLoginFailure("khongco@gmail.com"));
        verify(loginLockRepository, never()).save(any());
    }

    @Test
    void searchUsers_fromAfterTo_throwsBusinessException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.searchUsers(null, null, null,
                        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), PageRequest.of(0, 10)));

        assertEquals("INVALID_DATE_RANGE", ex.getCode());
        verify(accountViewRepository, never()).findAll(any(Specification.class), any(PageRequest.class));
    }

    // ----- Test data -----

    private RegisterForm registerForm(String email) {
        RegisterForm form = new RegisterForm();
        form.setLastName("Nguyễn Văn");
        form.setFirstName("An");
        form.setEmail(email);
        form.setPassword("Secret@123");
        form.setConfirmPassword("Secret@123");
        return form;
    }

    private Customer existingCustomer() {
        Customer customer = new Customer();
        customer.setId(1L);
        customer.setEmail("an@gmail.com");
        when(customerRepository.findByEmail("an@gmail.com")).thenReturn(Optional.of(customer));
        return customer;
    }
}
