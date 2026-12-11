# Security Architecture & Threat Model

This document details the authentication, authorization, cryptography, data-integrity, and operational security controls implemented in the **Secure Employee Management REST API**.

---

## 1. Security Architecture Overview

The API enforces a **stateless, defense-in-depth** Spring Security 6 architecture:

- **Stateless Session Management:** `SessionCreationPolicy.STATELESS` with HTTP Basic, Form Login, and CSRF cookies disabled for pure Bearer-token REST APIs.
- **Request Correlation & Traceability:** `CorrelationIdFilter` validates or generates a safe `X-Correlation-ID`, binds it to SLF4J `MDC`, returns it in every response header, and embeds it inside every RFC 7807 `ProblemDetail` payload and `security_audit_logs` entry.
- **Spoof-Resistant Client IP Attribution:** `SecurityAuditService` reads `HttpServletRequest.getRemoteAddr()` directly instead of trusting raw client-supplied `X-Forwarded-For` headers. When deploying behind a trusted reverse proxy or load balancer, enable `server.forward-headers-strategy=native` together with `server.tomcat.remoteip.internal-proxies` restricted to your proxy CIDR/IPs so Tomcat only rewrites `remoteAddr` from trusted hops.
- **Production Swagger Hardening:** `application-prod.yml` disables `/v3/api-docs`, `/swagger-ui/**`, and `app.bootstrap.enabled` under the `prod` profile.
- **Strict Secret Hygiene:** Zero credentials or signing keys are stored in Git, Flyway SQL, standalone SQL, or `docker-compose.yml`. `AppSecurityProperties` fails fast on startup if `APP_JWT_SECRET` is missing, non-Base64, or shorter than **256 bits (32 bytes)**.
- **Deterministic Error Contract:** Custom `ProblemDetailAuthenticationEntryPoint` (`401`), `ProblemDetailAccessDeniedHandler` (`403`), and `GlobalExceptionHandler` return standardized **RFC 7807 `application/problem+json`** payloads without leaking stack traces or SQL internals.

---

## 2. JWT Authentication & Refresh Token Rotation Flow

- **Access Token:** Short-lived (`15 minutes`), HS256-signed JWT containing `sub`, `iss`, `iat`, `exp`, `uid`, `role`, and optional `empId`. Validated on every request by `JwtAuthenticationFilter`, which also verifies the backing account is still enabled and unlocked.
- **Refresh Token:** Long-lived (`7 days`), cryptographically random 48-byte URL-safe opaque token (`SecureRandom`). **Only the SHA-256 hex digest (`token_hash`) is persisted in MySQL** — raw refresh tokens are never stored at rest.
- **Rotation & Reuse Detection:** Every `/api/v1/auth/refresh` call first checks whether the account is enabled and unlocked (preventing terminated/disabled users from generating false reuse alerts), then checks token revocation. Active tokens are rotated within the same `token_family_id` via `replaced_by_token_id`. Replaying an already-revoked token for an active account immediately revokes **all active tokens in that `token_family_id`**, records `TOKEN_REUSE_DETECTED`, and returns `401 Unauthorized`.

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant Filter as CorrelationId + JwtFilter
    participant Auth as AuthController / AuthService
    participant DB as MySQL (user_accounts, refresh_tokens, security_audit_logs)

    Client->>Filter: POST /api/v1/auth/login (usernameOrEmail, password)
    Filter->>Auth: Forward with X-Correlation-ID
    Auth->>DB: Load user_account & verify enabled + lock status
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
    Auth->>DB: Verify account enabled/unlocked -> active RT1 -> revoke RT1 & store SHA-256(RT2) in F1
    Auth-->>Client: 200 OK (New Access JWT + RT2)

    Note over Client,DB: Replay / Token Theft Scenario
    Client->>Auth: POST /api/v1/auth/refresh (Replayed RT1)
    Auth->>DB: Active account + RT1 already revoked -> REVOKE ALL active tokens in family F1 + log TOKEN_REUSE_DETECTED
    Auth-->>Client: 401 Unauthorized (Session family revoked)
```

---

## 3. Role-Based Access Control (RBAC) & Ownership Matrix

Method-level authorization (`@EnableMethodSecurity`) enforces both role hierarchy and object-level ownership (`@employeeSecurity.isOwner(#id, authentication)`):

| Endpoint | Method | Public | `EMPLOYEE` | `HR_MANAGER` | `ADMIN` | Enforcement Mechanism |
| --- | --- | :---: | :---: | :---: | :---: | --- |
| `/api/v1/auth/register` | `POST` | Yes | Yes | Yes | Yes | Always assigns default `EMPLOYEE` role with `employeeId = null` (no unverified auto-linking) |
| `/api/v1/auth/login`, `/refresh` | `POST` | Yes | Yes | Yes | Yes | Enabled check + lockout check (`423`) + SHA-256 token rotation |
| `/api/v1/auth/logout`, `/logout-all`, `/me` | `POST` / `GET` | No | Own | Own | Own | Authenticated principal only |
| `/api/v1/users/{id}/role` | `PATCH` | No | No (`403`) | No (`403`) | Yes | `@PreAuthorize("hasRole('ADMIN')")` — Assigns role & employee link + `ROLE_CHANGED` audit; blocks self-demotion (`400`) |
| `/api/v1/departments`, `/{id}` | `GET` | No | Yes | Yes | Yes | Any authenticated user |
| `/api/v1/departments`, `/{id}` | `POST` / `PUT` / `DELETE` | No | No (`403`) | No (`403`) | Yes | `@PreAuthorize("hasRole('ADMIN')")` + active-employee delete guard (`409`) |
| `/api/v1/employees` | `GET` | No | No (`403`) | Yes | Yes | `@PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")` |
| `/api/v1/employees/{id}` | `GET` | No | **Owner Only** | Yes | Yes | `@PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or @employeeSecurity.isOwner(#id, authentication)")` |
| `/api/v1/employees`, `/{id}` | `POST` / `PUT` / `PATCH` | No | No (`403`) | Yes | Yes | `@PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")` + `@Version` optimistic lock + manager cycle check |
| `/api/v1/employees/{id}` | `DELETE` | No | No (`403`) | No (`403`) | Yes | `@PreAuthorize("hasRole('ADMIN')")` — Soft delete + disables linked account + revokes active refresh tokens + audit |
| `/api/v1/audit-logs` | `GET` | No | No (`403`) | No (`403`) | Yes | `@PreAuthorize("hasRole('ADMIN')")` |

---

## 4. Password, Lockout, Account Lifecycle & Integrity Policies

- **Password Hashing:** `BCryptPasswordEncoder(12)` (`$2a$12$...`), balancing login latency with offline brute-force resistance.
- **Password Complexity (`@StrongPassword`):** Enforces 12–72 characters (respecting BCrypt's 72-byte input boundary), uppercase, lowercase, digit, special character, and zero whitespace.
- **Brute-Force Account Lockout:** 5 consecutive failed logins lock the account for 15 minutes (`423 Locked`), even if the valid password is supplied during the lock window. Lockout state updates use `@Transactional(noRollbackFor = ...)` so counters and `ACCOUNT_LOCKED` audit rows persist atomically.
- **Safe Account-to-Employee Linking:** Self-registration never auto-links a new account to an existing `employees` row based on an unverified email address (preventing pre-hijacking/BOLA exposure of employee salaries). Only an `ADMIN` can explicitly link a user account to an employee via `PATCH /api/v1/users/{id}/role`.
- **Termination Deprovisioning:** Soft-deleting an employee (`DELETE /api/v1/employees/{id}`) atomically sets `deleted_at`, marks `employment_status = TERMINATED`, disables any linked `user_accounts` row (`enabled = false`), and revokes all active refresh tokens. Subsequent refresh attempts by the disabled account are rejected cleanly as `User account is disabled or locked.` without raising false `TOKEN_REUSE_DETECTED` alerts.
- **Hierarchy & Concurrency Integrity:** Both `departments` and `employees` use `@Version` optimistic locking (`409 Conflict` on stale updates). Manager assignments walk the ancestor chain to block both self-management and indirect reporting cycles (`A -> B -> A`).

---

## 5. OWASP API Security Top 10 (2023) Mapping

| OWASP API Risk | Concrete Mitigation in This Codebase |
| --- | --- |
| **API1: Broken Object Level Authorization (BOLA)** | `GET /api/v1/employees/{id}` enforces `@employeeSecurity.isOwner(#id, authentication)`. Unverified email auto-linking at signup is explicitly disabled so attackers cannot claim another employee's record. |
| **API2: Broken Authentication** | BCrypt cost 12, `@StrongPassword`, 256-bit minimum JWT secret validation at startup, 5-attempt / 15-min lockout (`423`), SHA-256 refresh token storage, rotation with family revocation, and immediate deprovisioning upon employee termination. |
| **API3: Broken Object Property Level Authorization** | Java 17 `record` DTOs strictly isolate API contracts from JPA entities; registration hardcodes `Role.EMPLOYEE`; password/token hashes are never serialized. |
| **API4: Unrestricted Resource Consumption** | Server-side `MAX_PAGE_SIZE = 100` cap, strict `ALLOWED_SORT_FIELDS` allowlists, escaped LIKE wildcards (`%`/`_`), and `@EntityGraph` joins preventing N+1 query amplification. |
| **API5: Broken Function Level Authorization** | Explicit `@PreAuthorize` guards across all privileged endpoints (`ADMIN` / `HR_MANAGER`) including `PATCH /api/v1/users/{id}/role`, backed by deny-by-default `.anyRequest().authenticated()`. |
| **API6: Unrestricted Access to Sensitive Business Flows** | Brute-force lockout, active-employee guard before department deletion (`409`), circular manager hierarchy prevention (`400`), admin self-demotion guard (`400`), and `@Version` optimistic locking (`409`). |
| **API8: Security Misconfiguration** | `open-in-view=false`, `ddl-auto=validate`, `application-prod.yml` disabling Swagger/OpenAPI & dev bootstrap in production, spoof-resistant `remoteAddr` IP extraction, and sanitized RFC 7807 `500` responses. |
| **API9: Improper Inventory Management** | Versioned `/api/v1/...` namespace documented via OpenAPI 3.1 (`OpenApiConfig`) in non-prod environments. |

---

## 6. Threat Model Summary (STRIDE)

| Threat Category | Attack Scenario | Implemented Control |
| --- | --- | --- |
| **Spoofing** | Forging JWTs, credential stuffing, or spoofing `X-Forwarded-For` audit IPs | HS256 with >= 256-bit secret + issuer validation + 5-attempt lockout (`423`) + `getRemoteAddr()` (proxy headers disabled unless `native` + `internal-proxies` configured). |
| **Tampering** | Concurrent salary overwrite, manager reporting loops, or mass-assignment role escalation | `@Version` optimistic locking (`409`), ancestor-chain cycle detection (`400`), dedicated `record` DTOs, hardcoded `EMPLOYEE` signup role. |
| **Repudiation** | Disputing role changes, employee deletions, or token replay attempts | Immutable `security_audit_logs` table (`ROLE_CHANGED`, `EMPLOYEE_SOFT_DELETED`, `TOKEN_REUSE_DETECTED`, etc.) + JPA `AuditorAware` (`created_by`, `updated_by`) + `X-Correlation-ID`. |
| **Information Disclosure** | Pre-hijacking a colleague's email to view salary, DB leaks, exposed prod Swagger, stack traces | Unverified email auto-link removed (ADMIN-only explicit linking), BOLA ownership guard, SHA-256 token hashing, BCrypt cost 12, `application-prod.yml` disabling Swagger, sanitized RFC 7807 error bodies. |
| **Denial of Service** | Oversized `size=100000` pagination, LIKE wildcard abuse, or invalid sort injection | `MAX_PAGE_SIZE = 100` cap, sort-field allowlist (`400`), `%`/`_` LIKE escaping, indexed query columns, `@EntityGraph`. |
| **Elevation of Privilege** | `EMPLOYEE` calling HR/Admin endpoints, `HR_MANAGER` changing roles or deleting records, or terminated employees retaining access | Deny-by-default filter chain, `@PreAuthorize` RBAC matrix, `ADMIN`-only `/users/{id}/role`, and atomic account disable + token revocation on soft-delete. |

---

## 7. Secret Management & Test Database Guardrail

- **Gitignored Local Secrets:** `.env`, `application-local.yml`, and `application-test-local.yml` are excluded from Git. Committed templates (`.env.example`, `application-local.yml.example`, `application-test-local.yml.example`) contain `CHANGE_ME_...` placeholders only.
- **Dev Bootstrap Isolation:** `DevBootstrapInitializer` runs only when `app.bootstrap.enabled=true` (forced `false` in `application-prod.yml`) and throws an `IllegalStateException` if any configured bootstrap password still starts with `CHANGE_ME_`.
- **Integration Test Safety Guardrail:** `TestDatabaseGuardrail` inspects both `SELECT DATABASE()` and the active JDBC URL before invoking `flyway.clean()`, refusing destructive resets on any schema whose name does not end with `_test`.

---

## 8. Design Decisions & Accepted Trade-Offs

- **User Enumeration vs. UX Clarity:** Registration returns distinct conflict messages for duplicate username/email, and login distinguishes locked (`423`) and disabled (`401`) accounts to support clear enterprise IT/HR troubleshooting and test observability. High-security public consumer deployments should unify auth failure messages and introduce CAPTCHA/rate-limiting at the edge.
- **Leading-Wildcard Keyword Search (`%query%`):** `EmployeeSpecifications` escapes user-supplied `%` and `_` characters so searches match literally, while retaining leading-wildcard substring search for ergonomic HR directory lookup. At large employee counts (100k+ rows), replace `LIKE '%...%'` with MySQL `FULLTEXT` indexes or OpenSearch.
- **Clearing `managerId` via `PUT` vs. `PATCH`:** `PATCH /api/v1/employees/{id}` treats omitted/`null` fields as "no change" to avoid third-party nullable-wrapper complexity. Clearing an employee's manager (`managerId = null`) is cleanly supported via `PUT /api/v1/employees/{id}`.