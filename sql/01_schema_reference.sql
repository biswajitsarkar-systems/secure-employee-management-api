-- 01_schema_reference.sql
-- Standalone schema reference matching Flyway V1__init_schema.sql.
-- Tip: In MySQL Workbench, run `Database -> Reverse Engineer...` against `employee_mgmt`
--      after starting the application to export a crisp PNG EER diagram.

USE employee_mgmt;

-- Tables managed by Flyway:
-- 1. departments          (1:N with employees, @Version optimistic locking, audit trail)
-- 2. employees            (N:1 department, self-referencing N:1 manager, soft delete via deleted_at)
-- 3. user_accounts        (1:1 optional employee link, BCrypt password_hash, RBAC role, lockout counters)
-- 4. refresh_tokens       (N:1 user_accounts, SHA-256 token_hash, token_family_id reuse detection)
-- 5. security_audit_logs  (Immutable security & compliance audit trail with correlation_id)

SHOW TABLES;