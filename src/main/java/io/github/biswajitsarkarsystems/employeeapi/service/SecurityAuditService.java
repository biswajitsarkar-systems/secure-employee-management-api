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

    /**
     * Uses servlet remoteAddr directly rather than blindly trusting raw X-Forwarded-For headers.
     * Behind a trusted reverse proxy, configure server.forward-headers-strategy=framework and trusted proxies.
     */
    public String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String remoteAddr = request.getRemoteAddr();
        if (remoteAddr == null || remoteAddr.isBlank()) {
            return "unknown";
        }
        return remoteAddr.length() > 45 ? remoteAddr.substring(0, 45) : remoteAddr;
    }
}