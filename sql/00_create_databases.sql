-- Standalone database initialization script for local MySQL 8.0 and Docker bootstrap.
-- Creates separate development and integration-test databases with UTF8MB4 collation.

CREATE DATABASE IF NOT EXISTS employee_mgmt
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

CREATE DATABASE IF NOT EXISTS employee_mgmt_test
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- Optional: Create a dedicated least-privilege application user for local MySQL.
-- Uncomment and replace CHANGE_ME_STRONG_APP_PASSWORD locally (never commit real passwords).
--
-- CREATE USER IF NOT EXISTS 'employee_app'@'localhost' IDENTIFIED BY 'CHANGE_ME_STRONG_APP_PASSWORD';
-- GRANT ALL PRIVILEGES ON employee_mgmt.* TO 'employee_app'@'localhost';
-- GRANT ALL PRIVILEGES ON employee_mgmt_test.* TO 'employee_app'@'localhost';
-- FLUSH PRIVILEGES;