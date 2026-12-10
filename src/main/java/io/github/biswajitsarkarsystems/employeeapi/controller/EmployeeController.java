package io.github.biswajitsarkarsystems.employeeapi.controller;

import io.github.biswajitsarkarsystems.employeeapi.domain.enums.EmploymentStatus;
import io.github.biswajitsarkarsystems.employeeapi.dto.common.PageResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeeCreateRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeePatchRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeeResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeeUpdateRequest;
import io.github.biswajitsarkarsystems.employeeapi.security.AuthenticatedUserPrincipal;
import io.github.biswajitsarkarsystems.employeeapi.service.EmployeeService;
import io.github.biswajitsarkarsystems.employeeapi.service.SecurityAuditService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {

    private final EmployeeService employeeService;
    private final SecurityAuditService auditService;

    public EmployeeController(EmployeeService employeeService, SecurityAuditService auditService) {
        this.employeeService = employeeService;
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")
    public ResponseEntity<PageResponse<EmployeeResponse>> searchEmployees(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) EmploymentStatus status,
            @RequestParam(required = false) BigDecimal minSalary,
            @RequestParam(required = false) BigDecimal maxSalary,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hiredFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hiredTo,
            @RequestParam(defaultValue = "false") boolean includeDeleted,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {

        return ResponseEntity.ok(employeeService.searchEmployees(
                q, departmentId, status, minSalary, maxSalary,
                hiredFrom, hiredTo, includeDeleted, page, size, sortBy, direction));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or @employeeSecurity.isOwner(#id, authentication)")
    public ResponseEntity<EmployeeResponse> getEmployee(@PathVariable Long id) {
        return ResponseEntity.ok(employeeService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")
    public ResponseEntity<EmployeeResponse> createEmployee(
            @Valid @RequestBody EmployeeCreateRequest request,
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        EmployeeResponse created = employeeService.create(request, principal.getUsername(), ip);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")
    public ResponseEntity<EmployeeResponse> updateEmployee(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeUpdateRequest request,
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        return ResponseEntity.ok(employeeService.update(id, request, principal.getUsername(), ip));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")
    public ResponseEntity<EmployeeResponse> patchEmployee(
            @PathVariable Long id,
            @Valid @RequestBody EmployeePatchRequest request,
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        return ResponseEntity.ok(employeeService.patch(id, request, principal.getUsername(), ip));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteEmployee(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            HttpServletRequest httpRequest) {
        String ip = auditService.extractClientIp(httpRequest);
        employeeService.softDelete(id, principal.getUsername(), ip);
        return ResponseEntity.noContent().build();
    }
}