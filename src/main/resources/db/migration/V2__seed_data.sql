-- V2__seed_data.sql
-- Reference organizational seed data (Departments & Employees).
-- NOTE: User accounts & credentials are intentionally NOT seeded in SQL;
--       dev bootstrap accounts are initialized via environment-backed configuration.

INSERT INTO departments (id, code, name, description, cost_center, created_by, updated_by)
VALUES
    (1, 'ENG', 'Platform Engineering', 'Core backend systems, distributed APIs, and cloud infrastructure', 'CC-1001', 'flyway-seed', 'flyway-seed'),
    (2, 'HR',  'People & Talent Operations', 'Talent acquisition, employee relations, and compliance governance', 'CC-2001', 'flyway-seed', 'flyway-seed'),
    (3, 'FIN', 'Finance & Payroll', 'Corporate accounting, payroll processing, and financial controls', 'CC-3001', 'flyway-seed', 'flyway-seed'),
    (4, 'SEC', 'Information Security', 'Application security, IAM governance, and audit compliance', 'CC-4001', 'flyway-seed', 'flyway-seed'),
    (5, 'OPS', 'Site Reliability & Operations', 'Production reliability, observability, and incident response', 'CC-5001', 'flyway-seed', 'flyway-seed');

-- Top-level department leaders (manager_id IS NULL)
INSERT INTO employees (
    id, employee_code, first_name, last_name, work_email, phone,
    job_title, employment_status, salary, hire_date, department_id, manager_id,
    created_by, updated_by
)
VALUES
    (1, 'EMP-1001', 'Arjun',   'Mehta',      'arjun.mehta@company.local',      '+91-9830101001', 'VP of Engineering',            'ACTIVE',    3200000.00, '2022-01-15', 1, NULL, 'flyway-seed', 'flyway-seed'),
    (2, 'EMP-1002', 'Kavita',  'Nair',       'kavita.nair@company.local',      '+91-9830101002', 'Director of People Operations','ACTIVE',    2650000.00, '2022-03-01', 2, NULL, 'flyway-seed', 'flyway-seed'),
    (3, 'EMP-1003', 'Vikram',  'Deshmukh',   'vikram.deshmukh@company.local',  '+91-9830101003', 'Head of Information Security', 'ACTIVE',    2950000.00, '2022-05-10', 4, NULL, 'flyway-seed', 'flyway-seed'),
    (4, 'EMP-1004', 'Ananya',  'Chatterjee', 'ananya.chatterjee@company.local','+91-9830101004', 'Finance Controller',           'ACTIVE',    2500000.00, '2022-07-18', 3, NULL, 'flyway-seed', 'flyway-seed');

-- Direct reports linked via manager_id (self-referencing FK)
INSERT INTO employees (
    id, employee_code, first_name, last_name, work_email, phone,
    job_title, employment_status, salary, hire_date, department_id, manager_id,
    created_by, updated_by
)
VALUES
    (5,  'EMP-1005', 'Rohan',    'Kulkarni',  'rohan.kulkarni@company.local',  '+91-9830101005', 'Principal Java Architect',     'ACTIVE',    2400000.00, '2023-02-12', 1, 1, 'flyway-seed', 'flyway-seed'),
    (6,  'EMP-1006', 'Sneha',    'Banerjee',  'sneha.banerjee@company.local',  '+91-9830101006', 'Senior Backend Engineer',      'ACTIVE',    1850000.00, '2023-06-05', 1, 5, 'flyway-seed', 'flyway-seed'),
    (7,  'EMP-1007', 'Siddharth','Verma',     'siddharth.verma@company.local', '+91-9830101007', 'Backend Software Engineer',    'PROBATION', 1250000.00, '2026-01-12', 1, 5, 'flyway-seed', 'flyway-seed'),
    (8,  'EMP-1008', 'Priya',    'Sen',       'priya.sen@company.local',       '+91-9830101008', 'Senior HR Business Partner',   'ACTIVE',    1550000.00, '2023-09-01', 2, 2, 'flyway-seed', 'flyway-seed'),
    (9,  'EMP-1009', 'Devansh',  'Joshi',     'devansh.joshi@company.local',   '+91-9830101009', 'Application Security Engineer','ACTIVE',    1950000.00, '2024-04-15', 4, 3, 'flyway-seed', 'flyway-seed'),
    (10, 'EMP-1010', 'Meera',    'Iyer',      'meera.iyer@company.local',      '+91-9830101010', 'Senior Payroll Specialist',    'ON_LEAVE',  1380000.00, '2023-11-20', 3, 4, 'flyway-seed', 'flyway-seed');