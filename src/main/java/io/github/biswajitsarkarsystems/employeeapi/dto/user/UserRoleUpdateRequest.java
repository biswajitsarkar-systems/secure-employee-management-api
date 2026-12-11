package io.github.biswajitsarkarsystems.employeeapi.dto.user;

import io.github.biswajitsarkarsystems.employeeapi.domain.enums.Role;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UserRoleUpdateRequest(
        @NotNull(message = "Role is required")
        Role role,

        @Positive(message = "Employee ID must be positive")
        Long employeeId,

        Boolean unlinkEmployee
) {
}