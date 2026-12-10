package com.bookstore.service;

import com.bookstore.dto.AdminUserForm;
import com.bookstore.dto.ChangePasswordForm;
import com.bookstore.dto.ProfileForm;
import com.bookstore.dto.RegisterForm;
import com.bookstore.entity.Role;
import com.bookstore.entity.User;
import com.bookstore.exception.BusinessException;
import com.bookstore.exception.NotFoundException;
import com.bookstore.repository.UserRepository;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Accounts: register, profile, password, admin management and login lockout. */
@Service
@Transactional
public class UserService {

    // 5 failed logins in a row -> 15-minute lock
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final int LOCK_MINUTES = 15;

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    // ===== Shared with other modules =====

    /** Logged-in user; throws AccessDeniedException if not logged in (redirects to login). */
    @Transactional(readOnly = true)
    public User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("Bạn cần đăng nhập để thực hiện thao tác này");
        }
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không tồn tại"));
    }

    // ===== Registration =====

    @Transactional(readOnly = true)
    public boolean isEmailTaken(String email) {
        return userRepository.existsByEmail(normalizeEmail(email));
    }

    /** Self sign-up is always CUSTOMER. */
    public User register(RegisterForm form) {
        return createAccount(form.getFullName(), form.getEmail(), form.getPhone(), form.getPassword(), Role.CUSTOMER);
    }

    /** Admin creates an account with a chosen role (audited). */
    public User createUserByAdmin(AdminUserForm form) {
        User user = createAccount(form.getFullName(), form.getEmail(), form.getPhone(), form.getPassword(), form.getRole());
        auditService.log("CREATE", "User", user.getId());
        return user;
    }

    public User createAccount(String fullName, String email, String phone, String rawPassword, Role role) {
        String normalizedEmail = normalizeEmail(email);

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BusinessException("EMAIL_EXISTS", "Email " + normalizedEmail + " đã được sử dụng");
        }

        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(normalizedEmail);
        user.setPhone(blankToNull(phone));
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setActive(true);

        User saved = userRepository.save(user);
        log.info("Tạo tài khoản mới id={} role={}", saved.getId(), role);
        return saved;
    }

    // ===== Profile =====

    public void updateProfile(ProfileForm form) {
        User user = getCurrentUser();
        user.setFullName(form.getFullName().trim());
        user.setPhone(blankToNull(form.getPhone()));
        user.setAddress(blankToNull(form.getAddress()));
        userRepository.save(user);
    }

    public void changePassword(ChangePasswordForm form) {
        User user = getCurrentUser();

        // Current password must match
        if (!passwordEncoder.matches(form.getCurrentPassword(), user.getPasswordHash())) {
            throw new BusinessException("WRONG_PASSWORD", "Mật khẩu hiện tại không đúng");
        }
        // New password must differ from the current one
        if (passwordEncoder.matches(form.getNewPassword(), user.getPasswordHash())) {
            throw new BusinessException("SAME_PASSWORD", "Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        user.setPasswordHash(passwordEncoder.encode(form.getNewPassword()));
        userRepository.save(user);
        log.info("User id={} đã đổi mật khẩu", user.getId());
    }

    // ===== Admin: user management =====

    /** Search by name/email with optional role, status and created-date filters (null/blank = ignored). */
    @Transactional(readOnly = true)
    public Page<User> searchUsers(String keyword, Role role, Boolean active,
                                  LocalDate createdFrom, LocalDate createdTo, Pageable pageable) {
        if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
            throw new BusinessException("INVALID_DATE_RANGE", "Ngày bắt đầu phải trước hoặc bằng ngày kết thúc");
        }
        Specification<User> spec = (root, query, cb) -> {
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
                conditions.add(cb.greaterThanOrEqualTo(root.get("createdAt"), createdFrom.atStartOfDay()));
            }
            if (createdTo != null) {
                conditions.add(cb.lessThan(root.get("createdAt"), createdTo.plusDays(1).atStartOfDay()));
            }
            return cb.and(conditions.toArray(new Predicate[0]));
        };
        return userRepository.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public User getById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy người dùng #" + id));
    }

    /** Lock/unlock (soft delete via is_active). */
    public User toggleActive(Long userId) {
        User user = getById(userId);
        if (user.getId().equals(getCurrentUser().getId())) {
            throw new BusinessException("CANNOT_LOCK_SELF", "Bạn không thể tự khoá tài khoản của mình");
        }

        user.setActive(!user.isActive());
        // Unlocking also clears the failed-login lock
        if (user.isActive()) {
            user.setFailedLoginCount(0);
            user.setLockedUntil(null);
        }
        userRepository.save(user);
        auditService.log("STATUS", "User", user.getId());
        return user;
    }

    public User changeRole(Long userId, Role newRole) {
        if (newRole == null) {
            throw new BusinessException("INVALID_ROLE", "Vai trò không hợp lệ");
        }
        User user = getById(userId);
        if (user.getId().equals(getCurrentUser().getId())) {
            throw new BusinessException("CANNOT_CHANGE_OWN_ROLE", "Bạn không thể tự đổi vai trò của mình");
        }

        user.setRole(newRole);
        userRepository.save(user);
        auditService.log("UPDATE", "User", user.getId());
        return user;
    }

    // ===== Login lockout =====

    /**
     * Records a failed login; the 5th failure locks the account for 15 minutes.
     *
     * @return true if this failure locked the account
     */
    public boolean recordLoginFailure(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        Optional<User> found = userRepository.findByEmail(normalizeEmail(email));
        if (found.isEmpty()) {
            return false; // unknown email: nothing to count
        }

        User user = found.get();
        int failedCount = user.getFailedLoginCount() + 1;

        if (failedCount >= MAX_FAILED_ATTEMPTS) {
            // Lock and reset the counter
            user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCK_MINUTES));
            user.setFailedLoginCount(0);
            userRepository.save(user);
            log.warn("Khoá tạm {} phút tài khoản id={} do sai mật khẩu {} lần",
                    LOCK_MINUTES, user.getId(), MAX_FAILED_ATTEMPTS);
            return true;
        }

        user.setFailedLoginCount(failedCount);
        userRepository.save(user);
        return false;
    }

    /** Successful login: reset the counter and the lock. */
    public void recordLoginSuccess(String email) {
        userRepository.findByEmail(normalizeEmail(email)).ifPresent(user -> {
            if (user.getFailedLoginCount() > 0 || user.getLockedUntil() != null) {
                user.setFailedLoginCount(0);
                user.setLockedUntil(null);
                userRepository.save(user);
            }
        });
    }

    // ===== Helpers =====

    /** Trimmed, lowercase email. */
    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
