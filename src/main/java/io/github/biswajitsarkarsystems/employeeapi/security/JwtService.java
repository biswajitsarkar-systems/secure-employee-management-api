package io.github.biswajitsarkarsystems.employeeapi.security;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.UserAccount;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AppSecurityProperties properties;
    private final SecretKey signingKey;

    public JwtService(AppSecurityProperties properties) {
        this.properties = properties;
        byte[] keyBytes = Base64.getDecoder().decode(properties.getJwt().getSecret().trim());
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(UserAccount account, Instant now) {
        Instant expiresAt = now.plus(properties.getJwt().getAccessTokenExpirationMinutes(), ChronoUnit.MINUTES);
        Long employeeId = account.getEmployee() != null ? account.getEmployee().getId() : null;

        var builder = Jwts.builder()
                .subject(account.getUsername())
                .issuer(properties.getJwt().getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .claim("uid", account.getId())
                .claim("role", account.getRole().name());

        if (employeeId != null) {
            builder.claim("empId", employeeId);
        }

        return builder.signWith(signingKey, Jwts.SIG.HS256).compact();
    }

    public Claims parseAndValidateAccessToken(String token) throws JwtException, IllegalArgumentException {
        return Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(properties.getJwt().getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getAccessTokenExpirationSeconds() {
        return properties.getJwt().getAccessTokenExpirationMinutes() * 60L;
    }

    public Instant calculateRefreshTokenExpiry(Instant now) {
        return now.plus(properties.getJwt().getRefreshTokenExpirationDays(), ChronoUnit.DAYS);
    }

    public String generateOpaqueRefreshToken() {
        byte[] randomBytes = new byte[48];
        SECURE_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    public String hashTokenSha256(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable in JVM", ex);
        }
    }
}