package io.github.biswajitsarkarsystems.employeeapi.controller;

import io.github.biswajitsarkarsystems.employeeapi.dto.auth.UserProfileResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.user.UserRoleUpdateRequest;
import io.github.biswajitsarkarsystems.employeeapi.security.AuthenticatedUserPrincipal;
import io.github.biswajitsarkarsystems.employeeapi.service.SecurityAuditService;
import io.github.biswajitsarkarsystems.employeeapi.service.UserAccountAdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserAccountController {

    private final UserAccountAdminService userAccountAdminService;
    private final SecurityAuditService auditService;

    public UserAccountController(
            UserAccountAdminService userAccountAdminService,
            SecurityAuditService auditService) {
        this.userAccountAdminService = userAccountAdminService;
        this.auditService = auditService;
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserProfileResponse> updateRoleAndLink(
            @PathVariable Long id,
            @Valid @RequestBody UserRoleUpdateRequest request,
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        return ResponseEntity.ok(
                userAccountAdminService.updateRoleAndEmployeeLink(id, request, principal.getUsername(), ip));
    }
}