package io.github.biswajitsarkarsystems.employeeapi.service;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Employee;
import io.github.biswajitsarkarsystems.employeeapi.domain.entity.UserAccount;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.Role;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.UserProfileResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.user.UserRoleUpdateRequest;
import io.github.biswajitsarkarsystems.employeeapi.exception.BadRequestException;
import io.github.biswajitsarkarsystems.employeeapi.exception.ConflictException;
import io.github.biswajitsarkarsystems.employeeapi.exception.ResourceNotFoundException;
import io.github.biswajitsarkarsystems.employeeapi.repository.EmployeeRepository;
import io.github.biswajitsarkarsystems.employeeapi.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAccountAdminService {

    private final UserAccountRepository userAccountRepository;
    private final EmployeeRepository employeeRepository;
    private final SecurityAuditService auditService;

    public UserAccountAdminService(
            UserAccountRepository userAccountRepository,
            EmployeeRepository employeeRepository,
            SecurityAuditService auditService) {
        this.userAccountRepository = userAccountRepository;
        this.employeeRepository = employeeRepository;
        this.auditService = auditService;
    }

    @Transactional
    public UserProfileResponse updateRoleAndEmployeeLink(
            Long userId,
            UserRoleUpdateRequest request,
            String actorUsername,
            String clientIp) {

        UserAccount account = userAccountRepository.findByIdWithEmployee(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found with id: " + userId));

        if (account.getUsername().equalsIgnoreCase(actorUsername) && request.role() != Role.ADMIN) {
            throw new BadRequestException("Administrators cannot demote their own active account.");
        }

        if (Boolean.TRUE.equals(request.unlinkEmployee()) && request.employeeId() != null) {
            throw new BadRequestException("Cannot set both employeeId and unlinkEmployee=true in the same request.");
        }

        Role previousRole = account.getRole();
        account.setRole(request.role());

        if (Boolean.TRUE.equals(request.unlinkEmployee())) {
            account.setEmployee(null);
        } else if (request.employeeId() != null) {
            Employee employee = employeeRepository.findWithDetailsByIdAndDeletedAtIsNull(request.employeeId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Active employee not found with id: " + request.employeeId()));
            if (userAccountRepository.existsByEmployeeIdAndIdNot(employee.getId(), account.getId())) {
                throw new ConflictException(
                        "Employee id " + employee.getId() + " is already linked to another user account.");
            }
            account.setEmployee(employee);
        }

        UserAccount saved = userAccountRepository.saveAndFlush(account);

        Long linkedEmpId = saved.getEmployee() != null ? saved.getEmployee().getId() : null;
        auditService.record(
                AuditEventType.ROLE_CHANGED,
                actorUsername,
                "UserAccount",
                String.valueOf(saved.getId()),
                clientIp,
                "Updated user '" + saved.getUsername() + "' role " + previousRole + " -> "
                        + saved.getRole() + " (employeeId=" + linkedEmpId + ")");

        return UserProfileResponse.fromEntity(saved);
    }
}