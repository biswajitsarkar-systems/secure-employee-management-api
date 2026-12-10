package io.github.biswajitsarkarsystems.employeeapi.service;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.SecurityAuditLog;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import io.github.biswajitsarkarsystems.employeeapi.repository.SecurityAuditLogRepository;
import io.github.biswajitsarkarsystems.employeeapi.security.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Service
public class SecurityAuditService {

    private final SecurityAuditLogRepository auditLogRepository;

    public SecurityAuditService(SecurityAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void record(
            AuditEventType eventType,
            String actorUsername,
            String targetEntity,
            String targetId,
            String ipAddress,
            String details) {

        String correlationId = MDC.get(CorrelationIdFilter.MDC_CORRELATION_ID_KEY);
        SecurityAuditLog entry = SecurityAuditLog.of(
                eventType,
                actorUsername,
                targetEntity,
                targetId,
                correlationId,
                ipAddress,
                details);
        auditLogRepository.save(entry);
    }

    public String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            String firstHop = forwardedFor.split(",")[0].trim();
            return firstHop.length() > 45 ? firstHop.substring(0, 45) : firstHop;
        }
        String remoteAddr = request.getRemoteAddr();
        if (remoteAddr == null) {
            return "unknown";
        }
        return remoteAddr.length() > 45 ? remoteAddr.substring(0, 45) : remoteAddr;
    }
}