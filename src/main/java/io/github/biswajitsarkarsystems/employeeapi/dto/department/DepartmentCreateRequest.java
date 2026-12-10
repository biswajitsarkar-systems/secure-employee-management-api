package io.github.biswajitsarkarsystems.employeeapi.dto.department;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DepartmentCreateRequest(
        @NotBlank(message = "Department code is required")
        @Size(min = 2, max = 20, message = "Department code must be between 2 and 20 characters")
        @Pattern(regexp = "^[A-Z0-9_-]+$", message = "Department code must contain uppercase letters, digits, underscores, or hyphens")
        String code,

        @NotBlank(message = "Department name is required")
        @Size(min = 2, max = 100, message = "Department name must be between 2 and 100 characters")
        String name,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        @Size(max = 30, message = "Cost center must not exceed 30 characters")
        String costCenter
) {
}