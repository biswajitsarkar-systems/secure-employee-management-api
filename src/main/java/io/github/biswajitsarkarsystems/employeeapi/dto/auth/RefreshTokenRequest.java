package io.github.biswajitsarkarsystems.employeeapi.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshTokenRequest(
        @NotBlank(message = "Refresh token is required")
        @Size(max = 512, message = "Refresh token length is invalid")
        String refreshToken
) {
}