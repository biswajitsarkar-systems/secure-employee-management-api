# Security Architecture & Threat Model

This document details the authentication, authorization, cryptography, data-integrity, and operational security controls implemented in the **Secure Employee Management REST API**.

---

## 1. Security Architecture Overview

The API enforces a **stateless, defense-in-depth** Spring Security 6 architecture:

- **Stateless Session Management:** `SessionCreationPolicy.STATELESS` with HTTP Basic, Form Login, and CSRF cookies disabled for pure Bearer-token REST APIs.
- **Request Correlation & Traceability:** `CorrelationIdFilter` runs at the front of the filter chain, validates or generates a safe `X-Correlation-ID`, binds it to SLF4J `MDC`, returns it in every response header, and embeds it inside every RFC 7807 `ProblemDetail` payload and `security_audit_logs` record.
- **Strict Secret Hygiene:** Zero credentials or signing keys are stored in Git, Flyway SQL, or `docker-compose.yml`. `AppSecurityProperties` validates at startup that `APP_JWT_SECRET` is valid Base64 with at least **256 bits (32 bytes)** of entropy, failing fast if missing or weak.
- **Deterministic Error Contract:** Custom `ProblemDetailAuthenticationEntryPoint` (`401`), `ProblemDetailAccessDeniedHandler` (`403`), and `GlobalExceptionHandler` return standardized **RFC 7807 `application/problem+json`** payloads without leaking stack traces or internal SQL details.

---

## 2. JWT Authentication & Refresh Token Rotation Flow

- **Access Token:** Short-lived (`15 minutes`), HS256-signed JWT containing `sub` (username), `iss`, `iat`, `exp`, `uid`, `role`, and optional `empId`. Validated statelessly on every request by `JwtAuthenticationFilter`, which also verifies that the backing account is still enabled and unlocked.
- **Refresh Token:** Long-lived (`7 days`), cryptographically random 48-byte URL-safe opaque token (`SecureRandom`). **Only the SHA-256 hex digest (`token_hash`) is persisted in MySQL** — raw refresh tokens are never stored at rest.
- **Rotation & Reuse Detection:** Every `/api/v1/auth/refresh` call revokes the presented token, links it via `replaced_by_token_id` to a newly minted token inside the same `token_family_id`, and returns a fresh pair. If a previously revoked token is replayed (indicating theft/replay), the server immediately revokes **all active tokens in that `token_family_id`**, writes a `TOKEN_REUSE_DETECTED` audit record, and rejects the request with `401 Unauthorized`.

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant Filter as CorrelationId + JwtFilter
    participant Auth as AuthController / AuthService
    participant DB as MySQL (user_accounts, refresh_tokens, security_audit_logs)

    Client->>Filter: POST /api/v1/auth/login (usernameOrEmail, password)
    Filter->>Auth: Forward with X-Correlation-ID
    Auth->>DB: Load user_account & verify lock status
    alt Account Locked (locked_until > now)
        Auth->>DB: Insert LOGIN_FAILED audit entry
        Auth-->>Client: 423 Locked (RFC 7807 ProblemDetail + lockedUntil)
    else Invalid Password (attempts < 5)
        Auth->>DB: Increment failed_login_attempts + LOGIN_FAILED audit
        Auth-->>Client: 401 Unauthorized
    else Invalid Password (5th attempt)
        Auth->>DB: Set locked_until = now + 15m + ACCOUNT_LOCKED audit
        Auth-->>Client: 423 Locked (RFC 7807 ProblemDetail + lockedUntil)
    else Valid Password (BCrypt cost 12)
        Auth->>DB: Reset failures, store SHA-256(RT1) with family F1, log LOGIN_SUCCESS
        Auth-->>Client: 200 OK (Access JWT 15m + Refresh Token RT1 7d)
    end

    Client->>Auth: POST /api/v1/auth/refresh (RT1)
    Auth->>DB: Lookup SHA-256(RT1) -> active -> revoke RT1 & store SHA-256(RT2) in F1
    Auth-->>Client: 200 OK (New Access JWT + RT2)

    Note over Client,DB: Replay / Token Theft Scenario
    Client->>Auth: POST /api/v1/auth/refresh (Replayed RT1)
    Auth->>DB: RT1 already revoked -> REVOKE ALL active tokens in family F1 + log TOKEN_REUSE_DETECTED
    Auth-->>Client: 401 Unauthorized (Session family revoked)
```

---

## 3. Role-Based Access Control (RBAC) & Ownership Matrix

Method-level authorization (`@EnableMethodSecurity`) enforces both role hierarchy and object-level ownership (`@employeeSecurity.isOwner(#id, authentication)`):

| Endpoint | Method | Public | `EMPLOYEE` | `HR_MANAGER` | `ADMIN` | Enforcement Mechanism |
| --- | --- | :---: | :---: | :---: | :---: | --- |
| `/api/v1/auth/register` | `POST` | Yes | Yes | Yes | Yes | Always assigns default `EMPLOYEE` role (prevents mass-assignment escalation) |
| `/api/v1/auth/login`, `/refresh` | `POST` | Yes | Yes | Yes | Yes | Lockout check + SHA-256 token rotation |
| `/api/v1/auth/logout`, `/logout-all`, `/me` | `POST` / `GET` | No | Own | Own | Own | Authenticated principal only |
| `/api/v1/departments`, `/{id}` | `GET` | No | Yes | Yes | Yes | Any authenticated user |
| `/api/v1/departments`, `/{id}` | `POST` / `PUT` / `DELETE` | No | No (`403`) | No (`403`) | Yes | `@PreAuthorize("hasRole('ADMIN')")` + active-employee delete guard (`409`) |
| `/api/v1/employees` | `GET` | No | No (`403`) | Yes | Yes | `@PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")` |
| `/api/v1/employees/{id}` | `GET` | No | **Owner Only** | Yes | Yes | `@PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or @employeeSecurity.isOwner(#id, authentication)")` |
| `/api/v1/employees`, `/{id}` | `POST` / `PUT` / `PATCH` | No | No (`403`) | Yes | Yes | `@PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")` + `@Version` optimistic lock |
| `/api/v1/employees/{id}` | `DELETE` | No | No (`403`) | No (`403`) | Yes | `@PreAuthorize("hasRole('ADMIN')")` — Soft delete + audit log |
| `/api/v1/audit-logs` | `GET` | No | No (`403`) | No (`403`) | Yes | `@PreAuthorize("hasRole('ADMIN')")` |

---

## 4. Password, Brute-Force Lockout & Data Integrity Policies

- **Password Hashing:** `BCryptPasswordEncoder(12)` (`$2a$12$...`), balancing login responsiveness (~250–350 ms) with strong offline cracking resistance.
- **Password Complexity (`@StrongPassword`):** Enforces 12–72 characters (respecting BCrypt's 72-byte input boundary), at least 1 uppercase letter, 1 lowercase letter, 1 digit, 1 special character, and zero whitespace.
- **Account Lockout Policy:** After **5 consecutive failed logins**, `locked_until` is set to `now + 15 minutes` and subsequent attempts return `423 Locked` (even with the correct password until expiry). Failed-attempt updates use `@Transactional(noRollbackFor = ...)` so lockout counters and `ACCOUNT_LOCKED` audit rows are never lost on exception.
- **Optimistic Locking & Soft Delete:** Both `departments` and `employees` carry JPA `@Version` columns; stale `PUT`/`PATCH` requests fail deterministically with `409 Conflict`. Employee deletions set `deleted_at` and transition `employment_status` to `TERMINATED` to preserve historical reporting and audit integrity.

---

## 5. OWASP API Security Top 10 (2023) Mapping

| OWASP API Risk | Concrete Mitigation in This Codebase |
| --- | --- |
| **API1: Broken Object Level Authorization (BOLA)** | `GET /api/v1/employees/{id}` enforces `@employeeSecurity.isOwner(#id, authentication)` against the JWT-authenticated principal's linked `employeeId`. |
| **API2: Broken Authentication** | BCrypt cost 12, `@StrongPassword`, 256-bit minimum JWT key validation at startup, 5-attempt / 15-min lockout (`423`), SHA-256 refresh token storage, and rotation with family-wide reuse revocation. |
| **API3: Broken Object Property Level Authorization** | Java 17 `record` DTOs strictly separate API payloads from JPA entities; `/auth/register` ignores any client-supplied roles and hardcodes `Role.EMPLOYEE`; password hashes and token hashes are never serialized. |
| **API4: Unrestricted Resource Consumption** | Server-side `MAX_PAGE_SIZE = 100` cap on all paginated endpoints, strict sort-field allowlists (`ALLOWED_SORT_FIELDS`), and `@EntityGraph` joins preventing N+1 query amplification. |
| **API5: Broken Function Level Authorization** | Explicit `@PreAuthorize` guards on every privileged endpoint (`ADMIN` / `HR_MANAGER`) combined with deny-by-default `.anyRequest().authenticated()`. |
| **API6: Unrestricted Access to Sensitive Business Flows** | Brute-force lockout on authentication, active-employee referential guard before department deletion (`409`), and optimistic locking preventing lost-update overwrites on salary/title changes. |
| **API8: Security Misconfiguration** | `spring.jpa.open-in-view=false`, `ddl-auto=validate`, zero hardcoded secrets in Git/SQL/Docker, sanitized RFC 7807 `500` responses without stack traces, and Actuator limited to `health,info`. |
| **API9: Improper Inventory Management** | Versioned URL namespace (`/api/v1/...`) documented via live OpenAPI 3.1 / Swagger UI (`OpenApiConfig`). |

---

## 6. Threat Model Summary (STRIDE)

| Threat Category | Attack Scenario | Implemented Control |
| --- | --- | --- |
| **Spoofing** | Forging JWTs or credential stuffing | HS256 with >= 256-bit secret + issuer validation + 5-attempt account lockout (`423`). |
| **Tampering** | Concurrent salary overwrite / privilege escalation via registration | `@Version` optimistic locking (`409`), dedicated `record` DTOs, hardcoded `EMPLOYEE` default role. |
| **Repudiation** | Disputing who deleted an employee or triggered suspicious logins | Immutable `security_audit_logs` table + JPA `AuditorAware` (`created_by`, `updated_by`) + `correlation_id`. |
| **Information Disclosure** | Unauthorized employee profile reads, DB leaks, stack traces | BOLA ownership guard, SHA-256 token hashing, BCrypt cost 12, RFC 7807 sanitized error bodies. |
| **Denial of Service** | Huge `size=100000` pagination queries or invalid sort fields | `MAX_PAGE_SIZE = 100` cap, sort-field allowlist (`400`), indexed query columns, `@EntityGraph`. |
| **Elevation of Privilege** | `EMPLOYEE` calling HR/Admin endpoints or `HR_MANAGER` deleting records | Deny-by-default filter chain + `@PreAuthorize` RBAC matrix verified by MockMvc & Postman suites. |

---

## 7. Secret Management & Test Database Guardrail

- **Gitignored Local Secrets:** `.env`, `application-local.yml`, and `application-test-local.yml` are excluded from Git from Commit 1. Committed templates (`.env.example`, `application-local.yml.example`, `application-test-local.yml.example`) use `CHANGE_ME_...` placeholders only.
- **Dev Bootstrap Isolation:** `DevBootstrapInitializer` only creates initial `ADMIN` and `HR_MANAGER` accounts when `app.bootstrap.enabled=true` and rejects any password still starting with `CHANGE_ME_`.
- **Integration Test Safety Guardrail:** `TestDatabaseGuardrail` inspects both `SELECT DATABASE()` and the active JDBC URL before running `flyway.clean()`, refusing destructive resets on any schema whose name does not end with `_test`.