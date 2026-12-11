package com.bookstore.service;

import com.bookstore.dto.AdminUserForm;
import com.bookstore.dto.ChangePasswordForm;
import com.bookstore.dto.ProfileForm;
import com.bookstore.dto.RegisterForm;
import com.bookstore.entity.Account;
import com.bookstore.entity.AccountType;
import com.bookstore.entity.AccountView;
import com.bookstore.entity.Customer;
import com.bookstore.entity.Employee;
import com.bookstore.entity.LoginLock;
import com.bookstore.entity.Role;
import com.bookstore.exception.BusinessException;
import com.bookstore.exception.NotFoundException;
import com.bookstore.repository.AccountViewRepository;
import com.bookstore.repository.CustomerRepository;
import com.bookstore.repository.EmployeeRepository;
import com.bookstore.repository.LoginLockRepository;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Accounts in two tables: customer (Barovox's schema) and employee (ADMIN/MANAGER).
 * Register, profile, password, admin management and login lockout.
 */
@Service
@Transactional
public class UserService {

    // 5 failed logins in a row -> 15-minute lock
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final int LOCK_MINUTES = 15;

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final CustomerRepository customerRepository;
    private final EmployeeRepository employeeRepository;
    private final AccountViewRepository accountViewRepository;
    private final LoginLockRepository loginLockRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(CustomerRepository customerRepository,
                       EmployeeRepository employeeRepository,
                       AccountViewRepository accountViewRepository,
                       LoginLockRepository loginLockRepository,
                       PasswordEncoder passwordEncoder,
                       AuditService auditService) {
        this.customerRepository = customerRepository;
        this.employeeRepository = employeeRepository;
        this.accountViewRepository = accountViewRepository;
        this.loginLockRepository = loginLockRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    // ===== Shared with other modules =====

    /** Logged-in account (customer or employee); throws AccessDeniedException if not logged in. */
    @Transactional(readOnly = true)
    public Account getCurrentUser() {
        return findAccount(currentEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không tồn tại"));
    }

    /** Logged-in customer, e.g. for cart and orders. */
    @Transactional(readOnly = true)
    public Customer getCurrentCustomer() {
        return customerRepository.findByEmail(currentEmail())
                .orElseThrow(() -> new AccessDeniedException("Chức năng này chỉ dành cho khách hàng"));
    }

    /** Looks in employee first, then customer. */
    @Transactional(readOnly = true)
    public Optional<Account> findAccount(String email) {
        String normalizedEmail = normalizeEmail(email);
        Optional<Account> employee = employeeRepository.findByEmail(normalizedEmail).map(e -> e);
        return employee.isPresent() ? employee : customerRepository.findByEmail(normalizedEmail).map(c -> c);
    }

    // ===== Registration =====

    /** Email must be unique across both tables (it is the login name). */
    @Transactional(readOnly = true)
    public boolean isEmailTaken(String email) {
        String normalizedEmail = normalizeEmail(email);
        return customerRepository.existsByEmail(normalizedEmail) || employeeRepository.existsByEmail(normalizedEmail);
    }

    /** Phone is unique within its own table. */
    @Transactional(readOnly = true)
    public boolean isPhoneTaken(String phone, Role role) {
        String value = blankToNull(phone);
        if (value == null) {
            return false;
        }
        return role == Role.CUSTOMER ? customerRepository.existsByPhone(value) : employeeRepository.existsByPhone(value);
    }

    /** Self sign-up always creates a customer. */
    public Customer register(RegisterForm form) {
        return createCustomer(form.getLastName(), form.getFirstName(), form.getEmail(), form.getPhone(),
                form.getDateOfBirth(), form.getPassword());
    }

    /** Admin creates a customer or an employee depending on the role (audited). */
    public Account createUserByAdmin(AdminUserForm form) {
        Account account = createAccount(form.getLastName(), form.getFirstName(), form.getEmail(),
                form.getPhone(), form.getPassword(), form.getRole());
        auditService.log("CREATE", entityName(account.getAccountType()), account.getId());
        return account;
    }

    /** CUSTOMER -> customer table, ADMIN/MANAGER -> employee table. */
    public Account createAccount(String lastName, String firstName, String email, String phone,
                                 String rawPassword, Role role) {
        if (role == null) {
            throw new BusinessException("INVALID_ROLE", "Vai trò không hợp lệ");
        }
        if (role == Role.CUSTOMER) {
            return createCustomer(lastName, firstName, email, phone, null, rawPassword);
        }
        return createEmployee(lastName, firstName, email, phone, rawPassword, role);
    }

    private Customer createCustomer(String lastName, String firstName, String email, String phone,
                                    LocalDate dateOfBirth, String rawPassword) {
        String normalizedEmail = checkNewAccount(email, phone, Role.CUSTOMER);

        Customer customer = new Customer();
        customer.setLastName(lastName.trim());
        customer.setFirstName(firstName.trim());
        customer.setEmail(normalizedEmail);
        customer.setPhone(blankToNull(phone));
        customer.setDateOfBirth(dateOfBirth);
        customer.setPasswordHash(passwordEncoder.encode(rawPassword));
        customer.setActive(true);

        Customer saved = customerRepository.save(customer);
        log.info("Tạo khách hàng mới id={}", saved.getId());
        return saved;
    }

    private Employee createEmployee(String lastName, String firstName, String email, String phone,
                                    String rawPassword, Role role) {
        String normalizedEmail = checkNewAccount(email, phone, role);

        Employee employee = new Employee();
        employee.setLastName(lastName.trim());
        employee.setFirstName(firstName.trim());
        employee.setEmail(normalizedEmail);
        employee.setPhone(blankToNull(phone));
        employee.setPasswordHash(passwordEncoder.encode(rawPassword));
        employee.setRole(role);
        employee.setActive(true);

        Employee saved = employeeRepository.save(employee);
        log.info("Tạo nhân viên mới id={} role={}", saved.getId(), role);
        return saved;
    }

    /** Duplicate checks; returns the normalized email. */
    private String checkNewAccount(String email, String phone, Role role) {
        String normalizedEmail = normalizeEmail(email);
        if (isEmailTaken(normalizedEmail)) {
            throw new BusinessException("EMAIL_EXISTS", "Email " + normalizedEmail + " đã được sử dụng");
        }
        if (isPhoneTaken(phone, role)) {
            throw new BusinessException("PHONE_EXISTS", "Số điện thoại " + phone.trim() + " đã được sử dụng");
        }
        return normalizedEmail;
    }

    // ===== Profile =====

    public void updateProfile(ProfileForm form) {
        Account account = getCurrentUser();
        String phone = blankToNull(form.getPhone());

        if (phone != null && isPhoneUsedByOther(account, phone)) {
            throw new BusinessException("PHONE_EXISTS", "Số điện thoại " + phone + " đã được sử dụng");
        }

        account.setLastName(form.getLastName().trim());
        account.setFirstName(form.getFirstName().trim());
        account.setPhone(phone);
        if (account instanceof Customer customer) {
            customer.setDateOfBirth(form.getDateOfBirth());
        }
        save(account);
    }

    public void changePassword(ChangePasswordForm form) {
        Account account = getCurrentUser();

        // Current password must match
        if (!passwordEncoder.matches(form.getCurrentPassword(), account.getPasswordHash())) {
            throw new BusinessException("WRONG_PASSWORD", "Mật khẩu hiện tại không đúng");
        }
        // New password must differ from the current one
        if (passwordEncoder.matches(form.getNewPassword(), account.getPasswordHash())) {
            throw new BusinessException("SAME_PASSWORD", "Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        account.setPasswordHash(passwordEncoder.encode(form.getNewPassword()));
        save(account);
        log.info("{} id={} đã đổi mật khẩu", account.getAccountType(), account.getId());
    }

    // ===== Admin: user management =====

    /** Search both tables by name/email with optional role, status and created-date filters (null/blank = ignored). */
    @Transactional(readOnly = true)
    public Page<AccountView> searchUsers(String keyword, Role role, Boolean active,
                                         LocalDate createdFrom, LocalDate createdTo, Pageable pageable) {
        if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
            throw new BusinessException("INVALID_DATE_RANGE", "Ngày bắt đầu phải trước hoặc bằng ngày kết thúc");
        }
        Specification<AccountView> spec = (root, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                conditions.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)));
            }
            if (role != null) {
                conditions.add(cb.equal(root.get("role"), role));
            }
            if (active != null) {
                conditions.add(cb.equal(root.get("active"), active));
            }
            // Whole days: [from 00:00, (to + 1 day) 00:00)
            if (createdFrom != null) {
                conditions.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startOfDay(createdFrom)));
            }
            if (createdTo != null) {
                conditions.add(cb.lessThan(root.get("createdAt"), startOfDay(createdTo.plusDays(1))));
            }
            return cb.and(conditions.toArray(new Predicate[0]));
        };
        return accountViewRepository.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Account getById(AccountType type, Long id) {
        Optional<? extends Account> found = type == AccountType.CUSTOMER
                ? customerRepository.findById(id)
                : employeeRepository.findById(id);
        return found.orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản #" + id));
    }

    /** Lock/unlock (soft delete via is_active). */
    public Account toggleActive(AccountType type, Long id) {
        Account account = getById(type, id);
        ensureNotSelf(account, "CANNOT_LOCK_SELF", "Bạn không thể tự khoá tài khoản của mình");

        boolean nowActive = !account.isActive();
        if (account instanceof Customer customer) {
            customer.setActive(nowActive);
        } else {
            ((Employee) account).setActive(nowActive);
        }
        // Unlocking also clears the failed-login lock
        if (nowActive) {
            loginLockRepository.findById(account.getEmail()).ifPresent(loginLockRepository::delete);
        }
        save(account);
        auditService.log("STATUS", entityName(type), account.getId());
        return account;
    }

    /** Only employees have a changeable role: ADMIN <-> MANAGER. */
    public Employee changeRole(Long employeeId, Role newRole) {
        if (newRole != Role.ADMIN && newRole != Role.MANAGER) {
            throw new BusinessException("INVALID_ROLE", "Nhân viên chỉ có vai trò Quản trị viên hoặc Quản lý");
        }
        Employee employee = (Employee) getById(AccountType.EMPLOYEE, employeeId);
        ensureNotSelf(employee, "CANNOT_CHANGE_OWN_ROLE", "Bạn không thể tự đổi vai trò của mình");

        employee.setRole(newRole);
        employeeRepository.save(employee);
        auditService.log("UPDATE", "Employee", employee.getId());
        return employee;
    }

    // ===== Login lockout (login_lock table) =====

    @Transactional(readOnly = true)
    public boolean isTemporarilyLocked(String email) {
        return loginLockRepository.findById(normalizeEmail(email))
                .map(LoginLock::isTemporarilyLocked)
                .orElse(false);
    }

    /**
     * Records a failed login; the 5th failure locks the account for 15 minutes.
     *
     * @return true if this failure locked the account
     */
    public boolean recordLoginFailure(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        String normalizedEmail = normalizeEmail(email);
        if (findAccount(normalizedEmail).isEmpty()) {
            return false; // unknown email: nothing to count
        }

        LoginLock lock = loginLockRepository.findById(normalizedEmail).orElseGet(() -> new LoginLock(normalizedEmail));
        int failedCount = lock.getFailedCount() + 1;

        if (failedCount >= MAX_FAILED_ATTEMPTS) {
            // Lock and reset the counter
            lock.setLockedUntil(OffsetDateTime.now().plusMinutes(LOCK_MINUTES));
            lock.setFailedCount(0);
            loginLockRepository.save(lock);
            log.warn("Khoá tạm {} phút tài khoản {} do sai mật khẩu {} lần",
                    LOCK_MINUTES, normalizedEmail, MAX_FAILED_ATTEMPTS);
            return true;
        }

        lock.setFailedCount(failedCount);
        loginLockRepository.save(lock);
        return false;
    }

    /** Successful login: clear the counter and the lock. */
    public void recordLoginSuccess(String email) {
        loginLockRepository.findById(normalizeEmail(email)).ifPresent(loginLockRepository::delete);
    }

    // ===== Helpers =====

    private String currentEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("Bạn cần đăng nhập để thực hiện thao tác này");
        }
        return auth.getName();
    }

    private void ensureNotSelf(Account account, String code, String message) {
        if (account.getEmail().equals(getCurrentUser().getEmail())) {
            throw new BusinessException(code, message);
        }
    }

    private boolean isPhoneUsedByOther(Account account, String phone) {
        return account instanceof Customer
                ? customerRepository.existsByPhoneAndIdNot(phone, account.getId())
                : employeeRepository.existsByPhoneAndIdNot(phone, account.getId());
    }

    private void save(Account account) {
        if (account instanceof Customer customer) {
            customerRepository.save(customer);
        } else {
            employeeRepository.save((Employee) account);
        }
    }

    private static String entityName(AccountType type) {
        return type == AccountType.CUSTOMER ? "Customer" : "Employee";
    }

    private static OffsetDateTime startOfDay(LocalDate date) {
        return date.atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime();
    }

    /** Trimmed, lowercase email. */
    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
