package io.github.biswajitsarkarsystems.employeeapi.dto.auth;

public record AuthTokenResponse(
        String tokenType,
        String accessToken,
        long expiresInSeconds,
        String refreshToken,
        UserProfileResponse user
) {
    public static AuthTokenResponse bearer(
            String accessToken,
            long expiresInSeconds,
            String refreshToken,
            UserProfileResponse user) {
        return new AuthTokenResponse("Bearer", accessToken, expiresInSeconds, refreshToken, user);
    }
}