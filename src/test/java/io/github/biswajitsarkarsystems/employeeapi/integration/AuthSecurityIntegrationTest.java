package io.github.biswajitsarkarsystems.employeeapi.integration;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.LoginRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.LogoutRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.RefreshTokenRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.RegisterRequest;
import io.github.biswajitsarkarsystems.employeeapi.repository.SecurityAuditLogRepository;
import io.github.biswajitsarkarsystems.employeeapi.security.CorrelationIdFilter;
import io.github.biswajitsarkarsystems.employeeapi.support.BaseIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthSecurityIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private SecurityAuditLogRepository auditLogRepository;

    @Test
    @DisplayName("Register assigns default EMPLOYEE role without unverified employee auto-linking")
    void registerSuccessAndMeEndpoint() throws Exception {
        RegisterRequest registerRequest = new RegisterRequest(
                "sneha.banerjee",
                "sneha.banerjee@company.local",
                "Sneha#StrongPass2026");

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(CorrelationIdFilter.CORRELATION_ID_HEADER))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andExpect(jsonPath("$.user.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.user.employeeId", nullValue()))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        String accessToken = json.get("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("sneha.banerjee"))
                .andExpect(jsonPath("$.employeeId", nullValue()));

        // Security check: registering with a colleague's work_email must NOT grant access to their employee record
        mockMvc.perform(get("/api/v1/employees/6")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Register rejects weak password with 400 RFC 7807 ProblemDetail field errors")
    void registerRejectsWeakPassword() throws Exception {
        RegisterRequest weakRequest = new RegisterRequest("weak.user", "weak@company.local", "short123");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(weakRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.correlationId", notNullValue()))
                .andExpect(jsonPath("$.errors.password", containsString("12-72")));
    }

    @Test
    @DisplayName("Protected endpoint without Bearer token returns 401 RFC 7807 ProblemDetail")
    void unauthenticatedRequestReturnsProblemDetail401() throws Exception {
        mockMvc.perform(get("/api/v1/employees"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists(CorrelationIdFilter.CORRELATION_ID_HEADER))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.correlationId", notNullValue()));
    }

    @Test
    @DisplayName("5 consecutive failed login attempts lock account (423 Locked) and log ACCOUNT_LOCKED")
    void bruteForceLoginLockoutReturns423() throws Exception {
        LoginRequest wrongLogin = new LoginRequest(TEST_HR_USERNAME, "WrongPass#9999");

        for (int attempt = 1; attempt <= 4; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(wrongLogin)))
                    .andExpect(status().isUnauthorized());
        }

        // 5th failed attempt triggers lockout (423 Locked)
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongLogin)))
                .andExpect(status().isLocked())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Account Locked"))
                .andExpect(jsonPath("$.lockedUntil", notNullValue()));

        // Even the correct password is rejected while locked
        LoginRequest validLogin = new LoginRequest(TEST_HR_USERNAME, TEST_HR_PASSWORD);
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isLocked());

        var lockedLogs = auditLogRepository.findByEventType(AuditEventType.ACCOUNT_LOCKED, PageRequest.of(0, 10));
        assertTrue(lockedLogs.getTotalElements() >= 1);
    }

    @Test
    @DisplayName("Refresh token rotates cleanly; reusing revoked token revokes entire family and logs attack")
    void refreshTokenRotationAndReuseDetection() throws Exception {
        AuthTokens initialTokens = loginAs(TEST_ADMIN_USERNAME, TEST_ADMIN_PASSWORD);

        // Rotate refresh token -> receives token #2
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(initialTokens.refreshToken()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andReturn();

        String rotatedRefreshToken = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("refreshToken").asText();

        // Replay old revoked token #1 -> reuse attack detected (401) + family revoked
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(initialTokens.refreshToken()))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail", containsString("reuse detected")));

        // Token #2 in the same family must now also be invalid (401)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(rotatedRefreshToken))))
                .andExpect(status().isUnauthorized());

        var reuseLogs = auditLogRepository.findByEventType(
                AuditEventType.TOKEN_REUSE_DETECTED, PageRequest.of(0, 10));
        assertTrue(reuseLogs.getTotalElements() >= 1);
    }

    @Test
    @DisplayName("Single-session logout and logout-all invalidate active refresh tokens")
    void logoutAndLogoutAllRevokeRefreshTokens() throws Exception {
        AuthTokens sessionOne = loginAs(TEST_ADMIN_USERNAME, TEST_ADMIN_PASSWORD);
        AuthTokens sessionTwo = loginAs(TEST_ADMIN_USERNAME, TEST_ADMIN_PASSWORD);

        // Single-session logout revokes sessionOne only
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, sessionOne.bearerHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LogoutRequest(sessionOne.refreshToken()))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(sessionOne.refreshToken()))))
                .andExpect(status().isUnauthorized());

        // Logout-all revokes remaining active sessionTwo
        mockMvc.perform(post("/api/v1/auth/logout-all")
                        .header(HttpHeaders.AUTHORIZATION, sessionTwo.bearerHeader()))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(sessionTwo.refreshToken()))))
                .andExpect(status().isUnauthorized());
    }
}