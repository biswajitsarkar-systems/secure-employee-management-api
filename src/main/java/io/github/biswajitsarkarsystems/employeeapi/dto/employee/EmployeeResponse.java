package io.github.biswajitsarkarsystems.employeeapi.dto.employee;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Department;
import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Employee;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.EmploymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record EmployeeResponse(
        Long id,
        String employeeCode,
        String firstName,
        String lastName,
        String workEmail,
        String phone,
        String jobTitle,
        EmploymentStatus employmentStatus,
        BigDecimal salary,
        LocalDate hireDate,
        Long departmentId,
        String departmentCode,
        String departmentName,
        Long managerId,
        String managerName,
        Instant deletedAt,
        Long version,
        Instant createdAt,
        Instant updatedAt,
        String createdBy,
        String updatedBy
) {
    public static EmployeeResponse fromEntity(Employee employee) {
        Department dept = employee.getDepartment();
        Employee mgr = employee.getManager();
        String managerFullName = mgr != null ? mgr.getFirstName() + " " + mgr.getLastName() : null;

        return new EmployeeResponse(
                employee.getId(),
                employee.getEmployeeCode(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getWorkEmail(),
                employee.getPhone(),
                employee.getJobTitle(),
                employee.getEmploymentStatus(),
                employee.getSalary(),
                employee.getHireDate(),
                dept != null ? dept.getId() : null,
                dept != null ? dept.getCode() : null,
                dept != null ? dept.getName() : null,
                mgr != null ? mgr.getId() : null,
                managerFullName,
                employee.getDeletedAt(),
                employee.getVersion(),
                employee.getCreatedAt(),
                employee.getUpdatedAt(),
                employee.getCreatedBy(),
                employee.getUpdatedBy());
    }
}