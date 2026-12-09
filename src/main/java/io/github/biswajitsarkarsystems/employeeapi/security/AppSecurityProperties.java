package io.github.biswajitsarkarsystems.employeeapi.security;

import jakarta.annotation.PostConstruct;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app")
public class AppSecurityProperties {

    private final Jwt jwt = new Jwt();
    private final Security security = new Security();
    private final Bootstrap bootstrap = new Bootstrap();

    @PostConstruct
    public void validate() {
        String secret = jwt.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "APP_JWT_SECRET is missing. Configure a Base64-encoded 256-bit (32-byte) secret key.");
        }
        final byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "APP_JWT_SECRET must be valid Base64-encoded bytes.", ex);
        }
        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "APP_JWT_SECRET is too weak (" + (keyBytes.length * 8)
                            + " bits). Minimum required key length is 256 bits (32 bytes).");
        }
    }

    public Jwt getJwt() {
        return jwt;
    }

    public Security getSecurity() {
        return security;
    }

    public Bootstrap getBootstrap() {
        return bootstrap;
    }

    public static class Jwt {
        private String secret;
        private String issuer = "secure-employee-management-api";
        private long accessTokenExpirationMinutes = 15;
        private long refreshTokenExpirationDays = 7;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public long getAccessTokenExpirationMinutes() {
            return accessTokenExpirationMinutes;
        }

        public void setAccessTokenExpirationMinutes(long accessTokenExpirationMinutes) {
            this.accessTokenExpirationMinutes = accessTokenExpirationMinutes;
        }

        public long getRefreshTokenExpirationDays() {
            return refreshTokenExpirationDays;
        }

        public void setRefreshTokenExpirationDays(long refreshTokenExpirationDays) {
            this.refreshTokenExpirationDays = refreshTokenExpirationDays;
        }
    }

    public static class Security {
        private final Lockout lockout = new Lockout();

        public Lockout getLockout() {
            return lockout;
        }

        public static class Lockout {
            private int maxFailedAttempts = 5;
            private long lockDurationMinutes = 15;

            public int getMaxFailedAttempts() {
                return maxFailedAttempts;
            }

            public void setMaxFailedAttempts(int maxFailedAttempts) {
                this.maxFailedAttempts = maxFailedAttempts;
            }

            public long getLockDurationMinutes() {
                return lockDurationMinutes;
            }

            public void setLockDurationMinutes(long lockDurationMinutes) {
                this.lockDurationMinutes = lockDurationMinutes;
            }
        }
    }

    public static class Bootstrap {
        private boolean enabled = false;
        private final AccountCredentials admin = new AccountCredentials();
        private final AccountCredentials hr = new AccountCredentials();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public AccountCredentials getAdmin() {
            return admin;
        }

        public AccountCredentials getHr() {
            return hr;
        }

        public static class AccountCredentials {
            private String email;
            private String password;

            public String getEmail() {
                return email;
            }

            public void setEmail(String email) {
                this.email = email;
            }

            public String getPassword() {
                return password;
            }

            public void setPassword(String password) {
                this.password = password;
            }
        }
    }
}