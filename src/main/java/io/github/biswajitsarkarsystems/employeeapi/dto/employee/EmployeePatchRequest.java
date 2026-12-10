package io.github.biswajitsarkarsystems.employeeapi.dto.employee;

import io.github.biswajitsarkarsystems.employeeapi.domain.enums.EmploymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record EmployeePatchRequest(
        @Size(max = 25, message = "Phone number must not exceed 25 characters")
        @Pattern(regexp = "^$|^[0-9+()\\-\\s]{7,25}$", message = "Phone number format is invalid")
        String phone,

        @Size(min = 1, max = 120, message = "Job title must be between 1 and 120 characters")
        String jobTitle,

        EmploymentStatus employmentStatus,

        @DecimalMin(value = "0.01", message = "Salary must be greater than zero")
        @Digits(integer = 10, fraction = 2, message = "Salary must have at most 10 integer digits and 2 decimals")
        BigDecimal salary,

        @Positive(message = "Department ID must be positive")
        Long departmentId,

        @Positive(message = "Manager ID must be positive")
        Long managerId,

        @NotNull(message = "Version is required for optimistic locking")
        @Min(value = 0, message = "Version must be zero or positive")
        Long version
) {
}