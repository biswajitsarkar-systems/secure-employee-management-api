package io.github.biswajitsarkarsystems.employeeapi.service;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Department;
import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Employee;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.EmploymentStatus;
import io.github.biswajitsarkarsystems.employeeapi.dto.common.PageResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeeCreateRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeePatchRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeeResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeeUpdateRequest;
import io.github.biswajitsarkarsystems.employeeapi.exception.BadRequestException;
import io.github.biswajitsarkarsystems.employeeapi.exception.ConflictException;
import io.github.biswajitsarkarsystems.employeeapi.exception.ResourceNotFoundException;
import io.github.biswajitsarkarsystems.employeeapi.repository.DepartmentRepository;
import io.github.biswajitsarkarsystems.employeeapi.repository.EmployeeRepository;
import io.github.biswajitsarkarsystems.employeeapi.repository.spec.EmployeeSpecifications;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "employeeCode", "firstName", "lastName", "workEmail",
            "jobTitle", "employmentStatus", "salary", "hireDate", "createdAt", "updatedAt");

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final SecurityAuditService auditService;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            DepartmentRepository departmentRepository,
            SecurityAuditService auditService) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> searchEmployees(
            String query,
            Long departmentId,
            EmploymentStatus status,
            BigDecimal minSalary,
            BigDecimal maxSalary,
            LocalDate hiredFrom,
            LocalDate hiredTo,
            boolean includeDeleted,
            int page,
            int size,
            String sortBy,
            String direction) {

        if (minSalary != null && maxSalary != null && minSalary.compareTo(maxSalary) > 0) {
            throw new BadRequestException("minSalary cannot be greater than maxSalary.");
        }
        if (hiredFrom != null && hiredTo != null && hiredFrom.isAfter(hiredTo)) {
            throw new BadRequestException("hiredFrom cannot be after hiredTo.");
        }

        Pageable pageable = buildSafePageable(page, size, sortBy, direction);
        Specification<Employee> spec = EmployeeSpecifications.withFilters(
                query, departmentId, status, minSalary, maxSalary, hiredFrom, hiredTo, includeDeleted);

        Page<EmployeeResponse> result = employeeRepository.findAll(spec, pageable)
                .map(EmployeeResponse::fromEntity);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getById(Long id) {
        Employee employee = employeeRepository.findWithDetailsByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));
        return EmployeeResponse.fromEntity(employee);
    }

    @Transactional
    public EmployeeResponse create(EmployeeCreateRequest request, String actorUsername, String clientIp) {
        String employeeCode = request.employeeCode().trim().toUpperCase(Locale.ROOT);
        String workEmail = request.workEmail().trim().toLowerCase(Locale.ROOT);

        if (employeeRepository.existsByEmployeeCodeIgnoreCase(employeeCode)) {
            throw new ConflictException("Employee code already exists: " + employeeCode);
        }
        if (employeeRepository.existsByWorkEmailIgnoreCase(workEmail)) {
            throw new ConflictException("Work email already exists: " + workEmail);
        }
        if (request.employmentStatus() == EmploymentStatus.TERMINATED) {
            throw new BadRequestException("Cannot create a new employee with TERMINATED status.");
        }

        Department department = findDepartmentOrThrow(request.departmentId());
        Employee manager = resolveManager(request.managerId(), null);

        Employee employee = new Employee();
        employee.setEmployeeCode(employeeCode);
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setWorkEmail(workEmail);
        employee.setPhone(trimToNull(request.phone()));
        employee.setJobTitle(request.jobTitle().trim());
        employee.setEmploymentStatus(request.employmentStatus());
        employee.setSalary(request.salary());
        employee.setHireDate(request.hireDate());
        employee.setDepartment(department);
        employee.setManager(manager);

        Employee saved = employeeRepository.saveAndFlush(employee);

        auditService.record(
                AuditEventType.EMPLOYEE_CREATED,
                actorUsername,
                "Employee",
                String.valueOf(saved.getId()),
                clientIp,
                "Created employee " + saved.getEmployeeCode() + " in department " + department.getCode());

        return EmployeeResponse.fromEntity(saved);
    }

    @Transactional
    public EmployeeResponse update(Long id, EmployeeUpdateRequest request, String actorUsername, String clientIp) {
        Employee employee = employeeRepository.findWithDetailsByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));

        verifyOptimisticLockVersion(employee, request.version());

        String employeeCode = request.employeeCode().trim().toUpperCase(Locale.ROOT);
        String workEmail = request.workEmail().trim().toLowerCase(Locale.ROOT);

        if (employeeRepository.existsByEmployeeCodeIgnoreCaseAndIdNot(employeeCode, id)) {
            throw new ConflictException("Employee code already exists: " + employeeCode);
        }
        if (employeeRepository.existsByWorkEmailIgnoreCaseAndIdNot(workEmail, id)) {
            throw new ConflictException("Work email already exists: " + workEmail);
        }

        Department department = findDepartmentOrThrow(request.departmentId());
        Employee manager = resolveManager(request.managerId(), id);

        employee.setEmployeeCode(employeeCode);
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setWorkEmail(workEmail);
        employee.setPhone(trimToNull(request.phone()));
        employee.setJobTitle(request.jobTitle().trim());
        employee.setEmploymentStatus(request.employmentStatus());
        employee.setSalary(request.salary());
        employee.setHireDate(request.hireDate());
        employee.setDepartment(department);
        employee.setManager(manager);

        Employee saved = employeeRepository.saveAndFlush(employee);

        auditService.record(
                AuditEventType.EMPLOYEE_UPDATED,
                actorUsername,
                "Employee",
                String.valueOf(saved.getId()),
                clientIp,
                "Updated employee " + saved.getEmployeeCode() + " (version " + saved.getVersion() + ")");

        return EmployeeResponse.fromEntity(saved);
    }

    @Transactional
    public EmployeeResponse patch(Long id, EmployeePatchRequest request, String actorUsername, String clientIp) {
        Employee employee = employeeRepository.findWithDetailsByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));

        verifyOptimisticLockVersion(employee, request.version());

        if (request.phone() != null) {
            employee.setPhone(trimToNull(request.phone()));
        }
        if (request.jobTitle() != null) {
            employee.setJobTitle(request.jobTitle().trim());
        }
        if (request.employmentStatus() != null) {
            employee.setEmploymentStatus(request.employmentStatus());
        }
        if (request.salary() != null) {
            employee.setSalary(request.salary());
        }
        if (request.departmentId() != null) {
            employee.setDepartment(findDepartmentOrThrow(request.departmentId()));
        }
        if (request.managerId() != null) {
            employee.setManager(resolveManager(request.managerId(), id));
        }

        Employee saved = employeeRepository.saveAndFlush(employee);

        auditService.record(
                AuditEventType.EMPLOYEE_UPDATED,
                actorUsername,
                "Employee",
                String.valueOf(saved.getId()),
                clientIp,
                "Patched employee " + saved.getEmployeeCode() + " (version " + saved.getVersion() + ")");

        return EmployeeResponse.fromEntity(saved);
    }

    @Transactional
    public void softDelete(Long id, String actorUsername, String clientIp) {
        Employee employee = employeeRepository.findWithDetailsByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));

        employee.softDelete(Instant.now());
        employeeRepository.saveAndFlush(employee);

        auditService.record(
                AuditEventType.EMPLOYEE_SOFT_DELETED,
                actorUsername,
                "Employee",
                String.valueOf(employee.getId()),
                clientIp,
                "Soft-deleted employee " + employee.getEmployeeCode() + " (" + employee.getWorkEmail() + ")");
    }

    private void verifyOptimisticLockVersion(Employee employee, Long expectedVersion) {
        if (!Objects.equals(employee.getVersion(), expectedVersion)) {
            throw new ConflictException(
                    "Employee record was modified by another request. Current version is "
                            + employee.getVersion() + ", but received " + expectedVersion + ".");
        }
    }

    private Department findDepartmentOrThrow(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
    }

    private Employee resolveManager(Long managerId, Long selfEmployeeId) {
        if (managerId == null) {
            return null;
        }
        if (selfEmployeeId != null && selfEmployeeId.equals(managerId)) {
            throw new BadRequestException("An employee cannot be assigned as their own manager.");
        }
        return employeeRepository.findWithDetailsByIdAndDeletedAtIsNull(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found with id: " + managerId));
    }

    private Pageable buildSafePageable(int page, int size, String sortBy, String direction) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String safeSortField = (sortBy == null || sortBy.isBlank()) ? "id" : sortBy.trim();

        if (!ALLOWED_SORT_FIELDS.contains(safeSortField)) {
            throw new BadRequestException("Unsupported sort field for employees: " + safeSortField);
        }

        Sort.Direction sortDir;
        try {
            sortDir = Sort.Direction.fromString(
                    (direction == null || direction.isBlank()) ? "asc" : direction.trim());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unsupported sort direction: " + direction + ". Use 'asc' or 'desc'.");
        }

        return PageRequest.of(safePage, safeSize, Sort.by(sortDir, safeSortField));
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}