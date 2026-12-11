package com.bookstore.service;

import com.bookstore.entity.Account;
import com.bookstore.entity.AuditLog;
import com.bookstore.repository.AuditLogRepository;
import com.bookstore.repository.CustomerRepository;
import com.bookstore.repository.EmployeeRepository;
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
import java.util.Optional;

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
    private final EmployeeRepository employeeRepository;
    private final CustomerRepository customerRepository;

    public AuditService(AuditLogRepository auditLogRepository,
                        EmployeeRepository employeeRepository,
                        CustomerRepository customerRepository) {
        this.auditLogRepository = auditLogRepository;
        this.employeeRepository = employeeRepository;
        this.customerRepository = customerRepository;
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
        Account actor = findLoggedInAccount();
        auditLogRepository.save(new AuditLog(actor, action, entity, entityId));

        String actorName = actor == null ? "SYSTEM" : actor.getEmail();
        log.info("AUDIT {} {}#{} bởi {}", action, entity, entityId, actorName);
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

    /** Current employee or customer, or null. Doesn't use UserService to avoid a circular dependency. */
    private Account findLoggedInAccount() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        Optional<Account> employee = employeeRepository.findByEmail(auth.getName()).map(e -> e);
        return employee.orElseGet(() -> customerRepository.findByEmail(auth.getName()).orElse(null));
    }
}
