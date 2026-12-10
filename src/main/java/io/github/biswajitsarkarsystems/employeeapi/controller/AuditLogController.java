package io.github.biswajitsarkarsystems.employeeapi.controller;

import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import io.github.biswajitsarkarsystems.employeeapi.dto.audit.SecurityAuditLogResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.common.PageResponse;
import io.github.biswajitsarkarsystems.employeeapi.service.AuditLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PageResponse<SecurityAuditLogResponse>> listAuditLogs(
            @RequestParam(required = false) AuditEventType eventType,
            @RequestParam(required = false) String actorUsername,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(auditLogService.listAuditLogs(eventType, actorUsername, page, size));
    }
}