package io.github.biswajitsarkarsystems.employeeapi.dto.department;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Department;
import java.time.Instant;

public record DepartmentResponse(
        Long id,
        String code,
        String name,
        String description,
        String costCenter,
        Long version,
        Instant createdAt,
        Instant updatedAt,
        String createdBy,
        String updatedBy
) {
    public static DepartmentResponse fromEntity(Department department) {
        return new DepartmentResponse(
                department.getId(),
                department.getCode(),
                department.getName(),
                department.getDescription(),
                department.getCostCenter(),
                department.getVersion(),
                department.getCreatedAt(),
                department.getUpdatedAt(),
                department.getCreatedBy(),
                department.getUpdatedBy());
    }
}