# Secure Employee Management REST API

[![Java 17](https://img.shields.io/badge/Java-17%20(Temurin%2025%20JDK)-orange.svg)](https://adoptium.net/)
[![Spring Boot 3.5.14](https://img.shields.io/badge/Spring%20Boot-3.5.14-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![MySQL 8.0](https://img.shields.io/badge/MySQL-8.0-blue.svg)](https://www.mysql.com/)
[![Flyway](https://img.shields.io/badge/Migrations-Flyway-red.svg)](https://flywaydb.org/)
[![OpenAPI 3.1](https://img.shields.io/badge/OpenAPI-3.1%20Swagger%20UI-85EA2D.svg)](https://springdoc.org/)

Production-grade **Secure Employee Management REST API** built for **Week 15 of the Next Gen Software Hub 16-Week Java Programming Internship**. Designed beyond a minimal CRUD demo with a strict 3NF MySQL 8.0 schema, Flyway migrations, stateless JWT authentication with **refresh token rotation and reuse-attack revocation**, **brute-force account lockout (`423 Locked`)**, **RBAC + resource-ownership guards**, **dynamic JPA `Specification` filtering**, **`@EntityGraph` N+1 prevention**, **`@Version` optimistic locking**, and **RFC 7807 `ProblemDetail`** error responses.

---

## Evaluator Quick-Map

| Week 15 Requirement / Production Capability | Implementation Location | Verification |
| --- | --- | --- |
| **3NF Relational Schema & Migrations (5 Tables)** | [`V1__init_schema.sql`](src/main/resources/db/migration/V1__init_schema.sql), [`V2__seed_data.sql`](src/main/resources/db/migration/V2__seed_data.sql) | Flyway auto-migration + `ddl-auto=validate` |
| **JPA Entities, Relationships, Auditing & `@Version`** | [`domain/entity/`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/domain/entity), [`JpaAuditingConfig.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/config/JpaAuditingConfig.java) | `EmployeeCrudAndRbacIntegrationTest` |
| **Repositories, `@EntityGraph` & Dynamic `Specification`** | [`EmployeeRepository.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/repository/EmployeeRepository.java), [`EmployeeSpecifications.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/repository/spec/EmployeeSpecifications.java) | `EmployeeSearchAndDepartmentIntegrationTest` |
| **BCrypt (Cost 12), Strong Password & Brute-Force Lockout (`423`)** | [`StrongPasswordValidator.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/validation/StrongPasswordValidator.java), [`AuthService.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/service/AuthService.java) | `AuthSecurityIntegrationTest` + Postman `04.04` |
| **Stateless JWT + Refresh Rotation & Family Revocation** | [`JwtService.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/security/JwtService.java), [`JwtAuthenticationFilter.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/security/JwtAuthenticationFilter.java) | `AuthSecurityIntegrationTest` + Postman `01.06-07` |
| **RBAC Matrix + BOLA Ownership Guard (`@PreAuthorize`)** | [`EmployeeController.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/controller/EmployeeController.java), [`EmployeeSecurityService.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/security/EmployeeSecurityService.java) | `EmployeeCrudAndRbacIntegrationTest` + Postman `04.01-03` |
| **RFC 7807 `ProblemDetail` + `X-Correlation-ID` Tracing** | [`GlobalExceptionHandler.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/exception/GlobalExceptionHandler.java), [`CorrelationIdFilter.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/security/CorrelationIdFilter.java) | All `400/401/403/404/409/423` tests |
| **OpenAPI 3.1 / Swagger UI with Bearer Auth** | [`OpenApiConfig.java`](src/main/java/io/github/biswajitsarkarsystems/employeeapi/config/OpenApiConfig.java) | `http://localhost:8081/swagger-ui/index.html` |
| **Local MySQL Test Guardrail (`*_test` Only)** | [`TestDatabaseGuardrail.java`](src/test/java/io/github/biswajitsarkarsystems/employeeapi/support/TestDatabaseGuardrail.java) | `DatabaseGuardrailUnitTest` |

---

## Submission Artifacts Index

- **Security Architecture & Threat Model (OWASP API Top 10 + STRIDE + RBAC Matrix):** [`docs/security-architecture.md`](docs/security-architecture.md)
- **Flyway SQL Migrations:** [`src/main/resources/db/migration/V1__init_schema.sql`](src/main/resources/db/migration/V1__init_schema.sql) | [`V2__seed_data.sql`](src/main/resources/db/migration/V2__seed_data.sql)
- **Standalone SQL Scripts:** [`sql/00_create_databases.sql`](sql/00_create_databases.sql) | [`sql/01_schema_reference.sql`](sql/01_schema_reference.sql)
- **Automated Postman Collection & Local Environment:** [`postman/secure-employee-api.postman_collection.json`](postman/secure-employee-api.postman_collection.json) | [`postman/local.postman_environment.json`](postman/local.postman_environment.json)
- **Optional Docker MySQL 8 Setup:** [`docker/docker-compose.yml`](docker/docker-compose.yml) | [`.env.example`](.env.example)

---

## Architecture & System Diagrams

### Relational Database ER Diagram (3NF)

```mermaid
erDiagram
    departments ||--o{ employees : "employs (1:N)"
    employees ||--o{ employees : "manages (self 1:N)"
    employees ||--o| user_accounts : "links optionally (1:1)"
    user_accounts ||--o{ refresh_tokens : "issues (1:N)"
    refresh_tokens ||--o| refresh_tokens : "replaced_by"

    departments {
        BIGINT id PK
        VARCHAR code UK
        VARCHAR name UK
        VARCHAR description
        VARCHAR cost_center
        BIGINT version
        TIMESTAMP created_at
        TIMESTAMP updated_at
        VARCHAR created_by
        VARCHAR updated_by
    }

    employees {
        BIGINT id PK
        VARCHAR employee_code UK
        VARCHAR first_name
        VARCHAR last_name
        VARCHAR work_email UK
        VARCHAR phone
        VARCHAR job_title
        VARCHAR employment_status
        DECIMAL salary
        DATE hire_date
        BIGINT department_id FK
        BIGINT manager_id FK
        TIMESTAMP deleted_at
        BIGINT version
    }

    user_accounts {
        BIGINT id PK
        VARCHAR username UK
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR role
        BOOLEAN enabled
        INT failed_login_attempts
        TIMESTAMP locked_until
        TIMESTAMP last_login_at
        BIGINT employee_id FK
        BIGINT version
    }

    refresh_tokens {
        BIGINT id PK
        BIGINT user_account_id FK
        VARCHAR token_hash UK
        VARCHAR token_family_id
        TIMESTAMP expires_at
        TIMESTAMP revoked_at
        BIGINT replaced_by_token_id FK
        TIMESTAMP created_at
    }

    security_audit_logs {
        BIGINT id PK
        VARCHAR event_type
        VARCHAR actor_username
        VARCHAR target_entity
        VARCHAR target_id
        VARCHAR correlation_id
        VARCHAR ip_address
        VARCHAR details
        TIMESTAMP created_at
    }
```

### JWT Authentication, Lockout & Refresh Rotation Flow

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as Auth API (/api/v1/auth)
    participant DB as MySQL 8.0

    Client->>API: POST /login (usernameOrEmail, password)
    API->>DB: Check account lock + verify BCrypt(12) hash
    alt 5th Failed Attempt
        API->>DB: Set locked_until (+15m) + log ACCOUNT_LOCKED
        API-->>Client: 423 Locked (RFC 7807 ProblemDetail)
    else Valid Credentials
        API->>DB: Store SHA-256(RT1) in family F1 + log LOGIN_SUCCESS
        API-->>Client: 200 OK (Access JWT 15m + Refresh Token RT1 7d)
    end

    Client->>API: POST /refresh (RT1)
    API->>DB: Revoke RT1, link & store SHA-256(RT2) in family F1
    API-->>Client: 200 OK (New Access JWT + RT2)

    Note over Client,DB: Stolen/Replayed Token Detection
    Client->>API: POST /refresh (Replayed RT1)
    API->>DB: RT1 already revoked -> Revoke ALL tokens in F1 + log TOKEN_REUSE_DETECTED
    API-->>Client: 401 Unauthorized
```

---

## Setup & Quick Start (Local MySQL 8.0 First)

### Prerequisites
- **JDK:** Java 17+ (built and verified on Eclipse Temurin JDK 25 targeting `--release 17`)
- **Maven:** Apache Maven 3.9+
- **Database:** Local MySQL 8.0 (or optional Docker via `docker/docker-compose.yml`)

### 1. Create Databases
Run [`sql/00_create_databases.sql`](sql/00_create_databases.sql) in MySQL Workbench or CLI to create `employee_mgmt` and `employee_mgmt_test`.

### 2. Generate a 256-bit Base64 JWT Secret (PowerShell)
```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```

### 3. Configure Local Gitignored Secrets
```powershell
Copy-Item src\main\resources\application-local.yml.example src\main\resources\application-local.yml
Copy-Item src\test\resources\application-test-local.yml.example src\test\resources\application-test-local.yml
```
Update `CHANGE_ME_*` placeholders in both local files with your MySQL password, generated JWT secret, and dev bootstrap `ADMIN`/`HR_MANAGER` passwords.

### 4. Run Application & Open Swagger UI
```powershell
mvn spring-boot:run
```
- **API Base URL:** `http://localhost:8081/api/v1`
- **Swagger UI:** `http://localhost:8081/swagger-ui/index.html`
- **Health Endpoint:** `http://localhost:8081/actuator/health`

### 5. Run Full Integration Test Suite (No Docker Required)
```powershell
mvn clean test
```
> Integration tests automatically verify `TestDatabaseGuardrail` (refusing resets on any non-`_test` schema), cleanly migrate `employee_mgmt_test` via Flyway, and execute all 15 JUnit 5 + MockMvc tests.

### Optional: Run MySQL via Docker Compose
```powershell
Copy-Item .env.example .env
# Fill in CHANGE_ME_* values in .env
docker compose -f docker/docker-compose.yml up -d
```

---

## Verification Screenshots

### 1. OpenAPI 3.1 / Swagger UI with Bearer JWT Auth
![Swagger UI Endpoints and Bearer Auth](docs/screenshots/01-swagger-ui.png)

### 2. Automated Postman Security & CRUD Run (45/45 Assertions Passing)
![Postman Collection Runner Passing](docs/screenshots/02-postman-security-run.png)

### 3. JUnit 5 + MockMvc Integration Test Suite (`mvn clean test`)
![JUnit 5 Integration Tests Passing](docs/screenshots/03-junit-integration-tests.png)

### 4. MySQL Workbench 3NF EER Diagram
![MySQL Workbench EER Diagram](docs/screenshots/04-mysql-eer-diagram.png)

---

## Bonus Production Engineering Features

- **Zero Lombok Architecture:** Uses Java 17 `record` DTOs and clean explicit JPA entities for full compatibility with modern JDKs (JDK 17–25) without annotation-processor fragility.
- **Zero Hardcoded Secrets:** `.env`, `application-local.yml`, and `application-test-local.yml` are gitignored from Commit 1; startup fails fast on missing/weak (<256-bit) JWT secrets or unmodified `CHANGE_ME_` bootstrap passwords.
- **N+1 Query Prevention:** `@EntityGraph(attributePaths = {"department", "manager"})` on `EmployeeRepository` fetches associations in a single join while preserving SQL pagination.
- **Search Safety Guardrails:** Strict sort-field allowlists (`400` on invalid fields), inverted range validation (`minSalary > maxSalary` / `hiredFrom > hiredTo`), and a hard `MAX_PAGE_SIZE = 100` cap.
- **Immutable Security Audit Trail:** Captures `USER_REGISTERED`, `LOGIN_SUCCESS`, `LOGIN_FAILED`, `ACCOUNT_LOCKED`, `TOKEN_REFRESHED`, `TOKEN_REUSE_DETECTED`, `LOGOUT`, `LOGOUT_ALL`, and employee lifecycle mutations with `X-Correlation-ID` and client IP.

---

## Known Limitations & Production Roadmap

- **In-Process Lockout / No Distributed Rate Limiting:** Brute-force lockout is enforced per account in MySQL; a production deployment behind a load balancer should pair this with IP-based distributed rate limiting (e.g., Redis + Bucket4j or API Gateway WAF).
- **Symmetric HS256 JWT Signing:** Currently uses a validated 256-bit HS256 secret; multi-service deployments should migrate to asymmetric RS256/ES256 with JWKS key rotation.
- **No Scheduled Token Cleanup Job:** Expired and revoked `refresh_tokens` rows are retained for audit visibility; a scheduled `@Scheduled` purge job should archive/prune expired records in high-traffic environments.
- **CORS Configuration:** Configured for API clients/Swagger/Postman; browser SPA frontends will require explicit allowed origins via Spring Security CORS config.