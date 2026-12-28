-- Additions to Barovox's schema (V1): staff accounts, login lockout and audit trail.
-- The customer table stays exactly as in V1.

-- Staff accounts (ADMIN / MANAGER), separate from customer.
CREATE TABLE employee (
    employee_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name         VARCHAR(100) NOT NULL,
    last_name          VARCHAR(100) NOT NULL,
    email              VARCHAR(254) NOT NULL UNIQUE,
    phone              VARCHAR(30) UNIQUE,
    password_hash      TEXT NOT NULL,
    role               VARCHAR(20) NOT NULL DEFAULT 'MANAGER',
    is_active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_employee_role CHECK (role IN ('ADMIN', 'MANAGER'))
);

-- Failed-login counter per email (5 failures = 15-minute lock), for both account tables.
CREATE TABLE login_lock (
    email              VARCHAR(254) PRIMARY KEY,
    failed_count       INTEGER NOT NULL DEFAULT 0,
    locked_until       TIMESTAMPTZ,

    CONSTRAINT chk_login_lock_failed CHECK (failed_count >= 0)
);

-- Who did what. Both actor columns NULL = system (e.g. a scheduled job).
CREATE TABLE audit_log (
    audit_log_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id        BIGINT,
    customer_id        BIGINT,
    action             VARCHAR(20) NOT NULL,
    entity_name        VARCHAR(50) NOT NULL,
    entity_id          BIGINT,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_audit_log_employee
        FOREIGN KEY (employee_id) REFERENCES employee(employee_id)
        ON UPDATE CASCADE ON DELETE SET NULL,
    CONSTRAINT fk_audit_log_customer
        FOREIGN KEY (customer_id) REFERENCES customer(customer_id)
        ON UPDATE CASCADE ON DELETE SET NULL,
    CONSTRAINT chk_audit_log_action
        CHECK (action IN ('CREATE', 'UPDATE', 'DELETE', 'STATUS')),
    CONSTRAINT chk_audit_log_one_actor
        CHECK (employee_id IS NULL OR customer_id IS NULL)
);

CREATE INDEX idx_audit_log_created_at ON audit_log(created_at);
CREATE INDEX idx_audit_log_entity ON audit_log(entity_name, entity_id);

-- Read-only list of both account tables for the admin user page.
CREATE VIEW account_view AS
SELECT 'C' || c.customer_id AS account_key,
       'CUSTOMER'::VARCHAR(20) AS account_type,
       c.customer_id AS account_id,
       c.first_name,
       c.last_name,
       c.last_name || ' ' || c.first_name AS full_name,
       c.email,
       c.phone,
       'CUSTOMER'::VARCHAR(20) AS role,
       c.is_active,
       c.created_at,
       l.locked_until
FROM customer c
LEFT JOIN login_lock l ON l.email = c.email
UNION ALL
SELECT 'E' || e.employee_id,
       'EMPLOYEE'::VARCHAR(20),
       e.employee_id,
       e.first_name,
       e.last_name,
       e.last_name || ' ' || e.first_name,
       e.email,
       e.phone,
       e.role,
       e.is_active,
       e.created_at,
       l.locked_until
FROM employee e
LEFT JOIN login_lock l ON l.email = e.email;
