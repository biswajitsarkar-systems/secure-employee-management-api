package io.github.biswajitsarkarsystems.employeeapi.dto.audit;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.SecurityAuditLog;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import java.time.Instant;

public record SecurityAuditLogResponse(
        Long id,
        AuditEventType eventType,
        String actorUsername,
        String targetEntity,
        String targetId,
        String correlationId,
        String ipAddress,
        String details,
        Instant createdAt
) {
    public static SecurityAuditLogResponse fromEntity(SecurityAuditLog log) {
        return new SecurityAuditLogResponse(
                log.getId(),
                log.getEventType(),
                log.getActorUsername(),
                log.getTargetEntity(),
                log.getTargetId(),
                log.getCorrelationId(),
                log.getIpAddress(),
                log.getDetails(),
                log.getCreatedAt());
    }
}