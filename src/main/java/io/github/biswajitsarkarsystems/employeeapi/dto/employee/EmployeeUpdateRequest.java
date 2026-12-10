package io.github.biswajitsarkarsystems.employeeapi.dto.employee;

import io.github.biswajitsarkarsystems.employeeapi.domain.enums.EmploymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record EmployeeUpdateRequest(
        @NotBlank(message = "Employee code is required")
        @Size(min = 3, max = 20, message = "Employee code must be between 3 and 20 characters")
        @Pattern(regexp = "^[A-Z0-9-]+$", message = "Employee code must contain uppercase letters, digits, or hyphens")
        String employeeCode,

        @NotBlank(message = "First name is required")
        @Size(max = 80, message = "First name must not exceed 80 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 80, message = "Last name must not exceed 80 characters")
        String lastName,

        @NotBlank(message = "Work email is required")
        @Email(message = "Work email must be a valid email address")
        @Size(max = 150, message = "Work email must not exceed 150 characters")
        String workEmail,

        @Size(max = 25, message = "Phone number must not exceed 25 characters")
        @Pattern(regexp = "^$|^[0-9+()\\-\\s]{7,25}$", message = "Phone number format is invalid")
        String phone,

        @NotBlank(message = "Job title is required")
        @Size(max = 120, message = "Job title must not exceed 120 characters")
        String jobTitle,

        @NotNull(message = "Employment status is required")
        EmploymentStatus employmentStatus,

        @NotNull(message = "Salary is required")
        @DecimalMin(value = "0.01", message = "Salary must be greater than zero")
        @Digits(integer = 10, fraction = 2, message = "Salary must have at most 10 integer digits and 2 decimals")
        BigDecimal salary,

        @NotNull(message = "Hire date is required")
        @PastOrPresent(message = "Hire date cannot be in the future")
        LocalDate hireDate,

        @NotNull(message = "Department ID is required")
        @Positive(message = "Department ID must be positive")
        Long departmentId,

        @Positive(message = "Manager ID must be positive")
        Long managerId,

        @NotNull(message = "Version is required for optimistic locking")
        @Min(value = 0, message = "Version must be zero or positive")
        Long version
) {
}