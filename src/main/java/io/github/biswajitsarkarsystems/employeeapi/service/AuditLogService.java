package io.github.biswajitsarkarsystems.employeeapi.service;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.SecurityAuditLog;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import io.github.biswajitsarkarsystems.employeeapi.dto.audit.SecurityAuditLogResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.common.PageResponse;
import io.github.biswajitsarkarsystems.employeeapi.repository.SecurityAuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    private static final int MAX_PAGE_SIZE = 100;

    private final SecurityAuditLogRepository auditLogRepository;

    public AuditLogService(SecurityAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<SecurityAuditLogResponse> listAuditLogs(
            AuditEventType eventType,
            String actorUsername,
            int page,
            int size) {

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<SecurityAuditLog> result;
        if (eventType != null) {
            result = auditLogRepository.findByEventType(eventType, pageable);
        } else if (actorUsername != null && !actorUsername.isBlank()) {
            result = auditLogRepository.findByActorUsernameContainingIgnoreCase(actorUsername.trim(), pageable);
        } else {
            result = auditLogRepository.findAll(pageable);
        }

        return PageResponse.from(result.map(SecurityAuditLogResponse::fromEntity));
    }
}