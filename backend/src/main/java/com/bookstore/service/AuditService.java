package com.bookstore.service;

import com.bookstore.entity.AuditLog;
import com.bookstore.entity.User;
import com.bookstore.repository.AuditLogRepository;
import com.bookstore.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Audit trail. Usage: auditService.log("UPDATE", "Book", book.getId());
 */
@Service
@Transactional
public class AuditService {

    // Allowed actions (team convention)
    public static final List<String> ACTIONS = List.of("CREATE", "UPDATE", "DELETE", "STATUS");

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    /**
     * Writes one entry for the current user (system if nobody is logged in).
     *
     * @param action   CREATE | UPDATE | DELETE | STATUS
     * @param entity   entity name, e.g. "Book"
     * @param entityId entity id
     */
    public void log(String action, String entity, Long entityId) {
        if (!ACTIONS.contains(action)) {
            throw new IllegalArgumentException("Action audit không hợp lệ: " + action);
        }
        User currentUser = findLoggedInUser();
        auditLogRepository.save(new AuditLog(currentUser, action, entity, entityId));

        String actor = currentUser == null ? "SYSTEM" : currentUser.getEmail();
        log.info("AUDIT {} {}#{} bởi {}", action, entity, entityId, actor);
    }

    /** Filter by action and entity (blank = any), newest first. */
    @Transactional(readOnly = true)
    public Page<AuditLog> search(String action, String entity, Pageable pageable) {
        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (action != null && !action.isBlank()) {
                conditions.add(cb.equal(root.get("action"), action));
            }
            if (entity != null && !entity.isBlank()) {
                conditions.add(cb.equal(cb.lower(root.get("entityName")), entity.trim().toLowerCase()));
            }
            return cb.and(conditions.toArray(new Predicate[0]));
        };
        return auditLogRepository.findAll(spec, pageable);
    }

    /** Current user or null. Doesn't use UserService to avoid a circular dependency. */
    private User findLoggedInUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return userRepository.findByEmail(auth.getName()).orElse(null);
    }
}
