package io.github.biswajitsarkarsystems.employeeapi.controller;

import io.github.biswajitsarkarsystems.employeeapi.dto.auth.AuthTokenResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.LoginRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.LogoutRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.RefreshTokenRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.RegisterRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.UserProfileResponse;
import io.github.biswajitsarkarsystems.employeeapi.security.AuthenticatedUserPrincipal;
import io.github.biswajitsarkarsystems.employeeapi.service.AuthService;
import io.github.biswajitsarkarsystems.employeeapi.service.SecurityAuditService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final SecurityAuditService auditService;

    public AuthController(AuthService authService, SecurityAuditService auditService) {
        this.authService = authService;
        this.auditService = auditService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthTokenResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        String userAgent = httpRequest.getHeader(HttpHeaders.USER_AGENT);
        AuthTokenResponse response = authService.register(request, ip, userAgent);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthTokenResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        String userAgent = httpRequest.getHeader(HttpHeaders.USER_AGENT);
        return ResponseEntity.ok(authService.login(request, ip, userAgent));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthTokenResponse> refresh(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        String userAgent = httpRequest.getHeader(HttpHeaders.USER_AGENT);
        return ResponseEntity.ok(authService.refresh(request.refreshToken(), ip, userAgent));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody LogoutRequest request,
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        authService.logout(request.refreshToken(), principal.getUsername(), ip);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        authService.logoutAll(principal.getId(), principal.getUsername(), ip);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentUserProfile(principal.getId()));
    }
}