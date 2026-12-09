package io.github.biswajitsarkarsystems.employeeapi.repository;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.SecurityAuditLog;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SecurityAuditLogRepository extends JpaRepository<SecurityAuditLog, Long> {

    Page<SecurityAuditLog> findByEventType(AuditEventType eventType, Pageable pageable);

    Page<SecurityAuditLog> findByActorUsernameContainingIgnoreCase(String actorUsername, Pageable pageable);
}