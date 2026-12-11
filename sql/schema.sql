-- ============================================================================
-- Standalone MySQL 8.0 Database Script (Schema + Reference Seed Data)
-- Project: Secure Employee Management REST API
-- Note: Runtime migrations are managed by Flyway (src/main/resources/db/migration).
--       This standalone script mirrors V1__init_schema.sql + V2__seed_data.sql
--       for direct inspection or manual execution in MySQL Workbench.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS employee_mgmt
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE employee_mgmt;

CREATE TABLE IF NOT EXISTS departments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500) NULL,
    cost_center VARCHAR(30) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by VARCHAR(100) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT pk_departments PRIMARY KEY (id),
    CONSTRAINT uk_departments_code UNIQUE (code),
    CONSTRAINT uk_departments_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS employees (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_code VARCHAR(20) NOT NULL,
    first_name VARCHAR(80) NOT NULL,
    last_name VARCHAR(80) NOT NULL,
    work_email VARCHAR(150) NOT NULL,
    phone VARCHAR(25) NULL,
    job_title VARCHAR(120) NOT NULL,
    employment_status VARCHAR(20) NOT NULL,
    salary DECIMAL(12, 2) NOT NULL,
    hire_date DATE NOT NULL,
    department_id BIGINT NOT NULL,
    manager_id BIGINT NULL,
    deleted_at TIMESTAMP(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by VARCHAR(100) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT pk_employees PRIMARY KEY (id),
    CONSTRAINT uk_employees_code UNIQUE (employee_code),
    CONSTRAINT uk_employees_work_email UNIQUE (work_email),
    CONSTRAINT chk_employees_salary_positive CHECK (salary > 0),
    CONSTRAINT chk_employees_status CHECK (employment_status IN ('ACTIVE', 'ON_LEAVE', 'PROBATION', 'TERMINATED')),
    CONSTRAINT fk_employees_department FOREIGN KEY (department_id)
        REFERENCES departments (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_employees_manager FOREIGN KEY (manager_id)
        REFERENCES employees (id) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE INDEX idx_employees_department_id ON employees (department_id);
CREATE INDEX idx_employees_manager_id ON employees (manager_id);
CREATE INDEX idx_employees_status_deleted ON employees (employment_status, deleted_at);
CREATE INDEX idx_employees_hire_date ON employees (hire_date);
CREATE INDEX idx_employees_last_name ON employees (last_name);

CREATE TABLE IF NOT EXISTS user_accounts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(80) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    failed_login_attempts INT NOT NULL DEFAULT 0,
    locked_until TIMESTAMP(6) NULL,
    last_login_at TIMESTAMP(6) NULL,
    employee_id BIGINT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by VARCHAR(100) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT pk_user_accounts PRIMARY KEY (id),
    CONSTRAINT uk_user_accounts_username UNIQUE (username),
    CONSTRAINT uk_user_accounts_email UNIQUE (email),
    CONSTRAINT uk_user_accounts_employee_id UNIQUE (employee_id),
    CONSTRAINT chk_user_accounts_role CHECK (role IN ('ADMIN', 'HR_MANAGER', 'EMPLOYEE')),
    CONSTRAINT fk_user_accounts_employee FOREIGN KEY (employee_id)
        REFERENCES employees (id) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS refresh_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_account_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    token_family_id VARCHAR(36) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    revoked_at TIMESTAMP(6) NULL,
    replaced_by_token_id BIGINT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by_ip VARCHAR(45) NULL,
    user_agent VARCHAR(255) NULL,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user_account FOREIGN KEY (user_account_id)
        REFERENCES user_accounts (id) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_refresh_tokens_replaced_by FOREIGN KEY (replaced_by_token_id)
        REFERENCES refresh_tokens (id) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE INDEX idx_refresh_tokens_user_account_id ON refresh_tokens (user_account_id);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (token_family_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);

CREATE TABLE IF NOT EXISTS security_audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_type VARCHAR(40) NOT NULL,
    actor_username VARCHAR(150) NULL,
    target_entity VARCHAR(60) NULL,
    target_id VARCHAR(60) NULL,
    correlation_id VARCHAR(64) NULL,
    ip_address VARCHAR(45) NULL,
    details VARCHAR(1000) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_security_audit_logs PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE INDEX idx_audit_logs_event_type ON security_audit_logs (event_type);
CREATE INDEX idx_audit_logs_actor_username ON security_audit_logs (actor_username);
CREATE INDEX idx_audit_logs_created_at ON security_audit_logs (created_at);
CREATE INDEX idx_audit_logs_correlation_id ON security_audit_logs (correlation_id);

-- ============================================================================
-- Reference Seed Data (Departments & Employees; NO user passwords in SQL)
-- ============================================================================

INSERT INTO departments (id, code, name, description, cost_center, created_by, updated_by)
VALUES
    (1, 'ENG', 'Platform Engineering', 'Core backend systems, distributed APIs, and cloud infrastructure', 'CC-1001', 'sql-seed', 'sql-seed'),
    (2, 'HR',  'People & Talent Operations', 'Talent acquisition, employee relations, and compliance governance', 'CC-2001', 'sql-seed', 'sql-seed'),
    (3, 'FIN', 'Finance & Payroll', 'Corporate accounting, payroll processing, and financial controls', 'CC-3001', 'sql-seed', 'sql-seed'),
    (4, 'SEC', 'Information Security', 'Application security, IAM governance, and audit compliance', 'CC-4001', 'sql-seed', 'sql-seed'),
    (5, 'OPS', 'Site Reliability & Operations', 'Production reliability, observability, and incident response', 'CC-5001', 'sql-seed', 'sql-seed');

INSERT INTO employees (
    id, employee_code, first_name, last_name, work_email, phone,
    job_title, employment_status, salary, hire_date, department_id, manager_id,
    created_by, updated_by
)
VALUES
    (1,  'EMP-1001', 'Arjun',     'Mehta',      'arjun.mehta@company.local',      '+91-9830101001', 'VP of Engineering',             'ACTIVE',    3200000.00, '2022-01-15', 1, NULL, 'sql-seed', 'sql-seed'),
    (2,  'EMP-1002', 'Kavita',    'Nair',       'kavita.nair@company.local',      '+91-9830101002', 'Director of People Operations', 'ACTIVE',    2650000.00, '2022-03-01', 2, NULL, 'sql-seed', 'sql-seed'),
    (3,  'EMP-1003', 'Vikram',    'Deshmukh',   'vikram.deshmukh@company.local',  '+91-9830101003', 'Head of Information Security',  'ACTIVE',    2950000.00, '2022-05-10', 4, NULL, 'sql-seed', 'sql-seed'),
    (4,  'EMP-1004', 'Ananya',    'Chatterjee', 'ananya.chatterjee@company.local','+91-9830101004', 'Finance Controller',            'ACTIVE',    2500000.00, '2022-07-18', 3, NULL, 'sql-seed', 'sql-seed'),
    (5,  'EMP-1005', 'Rohan',     'Kulkarni',   'rohan.kulkarni@company.local',   '+91-9830101005', 'Principal Java Architect',      'ACTIVE',    2400000.00, '2023-02-12', 1, 1,    'sql-seed', 'sql-seed'),
    (6,  'EMP-1006', 'Sneha',     'Banerjee',   'sneha.banerjee@company.local',   '+91-9830101006', 'Senior Backend Engineer',       'ACTIVE',    1850000.00, '2023-06-05', 1, 5,    'sql-seed', 'sql-seed'),
    (7,  'EMP-1007', 'Siddharth', 'Verma',      'siddharth.verma@company.local',  '+91-9830101007', 'Backend Software Engineer',     'PROBATION', 1250000.00, '2026-01-12', 1, 5,    'sql-seed', 'sql-seed'),
    (8,  'EMP-1008', 'Priya',     'Sen',        'priya.sen@company.local',        '+91-9830101008', 'Senior HR Business Partner',    'ACTIVE',    1550000.00, '2023-09-01', 2, 2,    'sql-seed', 'sql-seed'),
    (9,  'EMP-1009', 'Devansh',   'Joshi',      'devansh.joshi@company.local',    '+91-9830101009', 'Application Security Engineer', 'ACTIVE',    1950000.00, '2024-04-15', 4, 3,    'sql-seed', 'sql-seed'),
    (10, 'EMP-1010', 'Meera',     'Iyer',       'meera.iyer@company.local',       '+91-9830101010', 'Senior Payroll Specialist',     'ON_LEAVE',  1380000.00, '2023-11-20', 3, 4,    'sql-seed', 'sql-seed');