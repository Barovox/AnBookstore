package com.bookstore.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Audit trail entry: who did what, on which entity, and when. */
@Entity
@Table(name = "audit_log")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_log_id")
    private Long id;

    // At most one actor is set; both null = system (e.g. a scheduled job)
    @ManyToOne
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @ManyToOne
    @JoinColumn(name = "customer_id")
    private Customer customer;

    // CREATE / UPDATE / DELETE / STATUS
    @Column(nullable = false, length = 20)
    private String action;

    // e.g. "Book", "Order", "Customer"
    @Column(name = "entity_name", nullable = false, length = 50)
    private String entityName;

    @Column(name = "entity_id")
    private Long entityId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    // Required by JPA
    protected AuditLog() {
    }

    public AuditLog(Account actor, String action, String entityName, Long entityId) {
        if (actor instanceof Employee e) {
            this.employee = e;
        } else if (actor instanceof Customer c) {
            this.customer = c;
        }
        this.action = action;
        this.entityName = entityName;
        this.entityId = entityId;
        this.createdAt = OffsetDateTime.now();
    }

    /** Employee or customer who acted, or null for the system. */
    public Account getActor() {
        return employee != null ? employee : customer;
    }

    public Long getId() {
        return id;
    }

    public Employee getEmployee() {
        return employee;
    }

    public Customer getCustomer() {
        return customer;
    }

    public String getAction() {
        return action;
    }

    public String getEntityName() {
        return entityName;
    }

    public Long getEntityId() {
        return entityId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
