package io.github.biswajitsarkarsystems.employeeapi.dto.auth;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.UserAccount;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.Role;
import java.time.Instant;

public record UserProfileResponse(
        Long id,
        String username,
        String email,
        Role role,
        Long employeeId,
        Instant lastLoginAt
) {
    public static UserProfileResponse fromEntity(UserAccount account) {
        Long empId = account.getEmployee() != null ? account.getEmployee().getId() : null;
        return new UserProfileResponse(
                account.getId(),
                account.getUsername(),
                account.getEmail(),
                account.getRole(),
                empId,
                account.getLastLoginAt());
    }
}