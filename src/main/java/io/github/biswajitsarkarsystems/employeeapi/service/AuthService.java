package io.github.biswajitsarkarsystems.employeeapi.service;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Employee;
import io.github.biswajitsarkarsystems.employeeapi.domain.entity.RefreshToken;
import io.github.biswajitsarkarsystems.employeeapi.domain.entity.UserAccount;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.AuditEventType;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.Role;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.AuthTokenResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.LoginRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.RegisterRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.UserProfileResponse;
import io.github.biswajitsarkarsystems.employeeapi.exception.AccountLockedException;
import io.github.biswajitsarkarsystems.employeeapi.exception.AuthenticationFailedException;
import io.github.biswajitsarkarsystems.employeeapi.exception.ConflictException;
import io.github.biswajitsarkarsystems.employeeapi.exception.InvalidTokenException;
import io.github.biswajitsarkarsystems.employeeapi.exception.ResourceNotFoundException;
import io.github.biswajitsarkarsystems.employeeapi.repository.EmployeeRepository;
import io.github.biswajitsarkarsystems.employeeapi.repository.RefreshTokenRepository;
import io.github.biswajitsarkarsystems.employeeapi.repository.UserAccountRepository;
import io.github.biswajitsarkarsystems.employeeapi.security.AppSecurityProperties;
import io.github.biswajitsarkarsystems.employeeapi.security.JwtService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserAccountRepository userAccountRepository;
    private final EmployeeRepository employeeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AppSecurityProperties properties;
    private final SecurityAuditService auditService;

    public AuthService(
            UserAccountRepository userAccountRepository,
            EmployeeRepository employeeRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AppSecurityProperties properties,
            SecurityAuditService auditService) {
        this.userAccountRepository = userAccountRepository;
        this.employeeRepository = employeeRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.properties = properties;
        this.auditService = auditService;
    }

    @Transactional
    public AuthTokenResponse register(RegisterRequest request, String clientIp, String userAgent) {
        String normalizedUsername = request.username().trim();
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        if (userAccountRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new ConflictException("Username is already taken: " + normalizedUsername);
        }
        if (userAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Email is already registered: " + normalizedEmail);
        }

        Instant now = Instant.now();
        UserAccount account = new UserAccount();
        account.setUsername(normalizedUsername);
        account.setEmail(normalizedEmail);
        account.setPasswordHash(passwordEncoder.encode(request.password()));
        account.setRole(Role.EMPLOYEE);
        account.setEnabled(true);
        account.setLastLoginAt(now);

        // Auto-link to an unlinked active employee profile if work_email matches
        Optional<Employee> matchingEmployee =
                employeeRepository.findByWorkEmailIgnoreCaseAndDeletedAtIsNull(normalizedEmail);
        if (matchingEmployee.isPresent()
                && !userAccountRepository.existsByEmployeeId(matchingEmployee.get().getId())) {
            account.setEmployee(matchingEmployee.get());
        }

        UserAccount saved = userAccountRepository.save(account);
        String familyId = UUID.randomUUID().toString();
        String rawRefreshToken = issueRefreshToken(saved, familyId, now, clientIp, userAgent);
        String accessToken = jwtService.generateAccessToken(saved, now);

        auditService.record(
                AuditEventType.USER_REGISTERED,
                saved.getUsername(),
                "UserAccount",
                String.valueOf(saved.getId()),
                clientIp,
                "New user registered with default EMPLOYEE role");

        return AuthTokenResponse.bearer(
                accessToken,
                jwtService.getAccessTokenExpirationSeconds(),
                rawRefreshToken,
                UserProfileResponse.fromEntity(saved));
    }

    @Transactional(noRollbackFor = {AuthenticationFailedException.class, AccountLockedException.class})
    public AuthTokenResponse login(LoginRequest request, String clientIp, String userAgent) {
        String identifier = request.usernameOrEmail().trim();
        Instant now = Instant.now();

        UserAccount account = userAccountRepository.findByUsernameOrEmailWithEmployee(identifier)
                .orElseThrow(() -> {
                    auditService.record(
                            AuditEventType.LOGIN_FAILED,
                            identifier,
                            "UserAccount",
                            null,
                            clientIp,
                            "Unknown username or email");
                    return new AuthenticationFailedException("Invalid username/email or password.");
                });

        if (!account.isEnabled()) {
            auditService.record(
                    AuditEventType.LOGIN_FAILED,
                    account.getUsername(),
                    "UserAccount",
                    String.valueOf(account.getId()),
                    clientIp,
                    "Attempted login to disabled account");
            throw new AuthenticationFailedException("Account is disabled.");
        }

        if (account.isLockedAt(now)) {
            auditService.record(
                    AuditEventType.LOGIN_FAILED,
                    account.getUsername(),
                    "UserAccount",
                    String.valueOf(account.getId()),
                    clientIp,
                    "Login blocked while account is locked until " + account.getLockedUntil());
            throw new AccountLockedException(account.getLockedUntil());
        }

        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            handleFailedPasswordAttempt(account, now, clientIp);
        }

        account.recordSuccessfulLogin(now);
        userAccountRepository.save(account);

        String familyId = UUID.randomUUID().toString();
        String rawRefreshToken = issueRefreshToken(account, familyId, now, clientIp, userAgent);
        String accessToken = jwtService.generateAccessToken(account, now);

        auditService.record(
                AuditEventType.LOGIN_SUCCESS,
                account.getUsername(),
                "UserAccount",
                String.valueOf(account.getId()),
                clientIp,
                "Successful authentication");

        return AuthTokenResponse.bearer(
                accessToken,
                jwtService.getAccessTokenExpirationSeconds(),
                rawRefreshToken,
                UserProfileResponse.fromEntity(account));
    }

    private void handleFailedPasswordAttempt(UserAccount account, Instant now, String clientIp) {
        if (account.getLockedUntil() != null && !account.getLockedUntil().isAfter(now)) {
            account.setFailedLoginAttempts(0);
            account.setLockedUntil(null);
        }

        int attempts = account.getFailedLoginAttempts() + 1;
        account.setFailedLoginAttempts(attempts);

        int maxAttempts = properties.getSecurity().getLockout().getMaxFailedAttempts();
        if (attempts >= maxAttempts) {
            long lockMinutes = properties.getSecurity().getLockout().getLockDurationMinutes();
            Instant lockedUntil = now.plus(lockMinutes, ChronoUnit.MINUTES);
            account.setLockedUntil(lockedUntil);
            userAccountRepository.save(account);

            auditService.record(
                    AuditEventType.ACCOUNT_LOCKED,
                    account.getUsername(),
                    "UserAccount",
                    String.valueOf(account.getId()),
                    clientIp,
                    "Account locked for " + lockMinutes + " minutes after " + attempts + " failed attempts");
            throw new AccountLockedException(lockedUntil);
        }

        userAccountRepository.save(account);
        auditService.record(
                AuditEventType.LOGIN_FAILED,
                account.getUsername(),
                "UserAccount",
                String.valueOf(account.getId()),
                clientIp,
                "Invalid password (" + attempts + "/" + maxAttempts + " attempts)");
        throw new AuthenticationFailedException("Invalid username/email or password.");
    }

    @Transactional(noRollbackFor = InvalidTokenException.class)
    public AuthTokenResponse refresh(String rawRefreshToken, String clientIp, String userAgent) {
        String tokenHash = jwtService.hashTokenSha256(rawRefreshToken.trim());
        Instant now = Instant.now();

        RefreshToken existingToken = refreshTokenRepository.findByTokenHashWithUser(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid."));

        UserAccount account = existingToken.getUserAccount();

        if (existingToken.isRevoked()) {
            int revokedCount = refreshTokenRepository.revokeActiveTokensInFamily(
                    existingToken.getTokenFamilyId(), now);
            log.warn("Refresh token reuse detected for user '{}' in family '{}'. Revoked {} active token(s).",
                    account.getUsername(), existingToken.getTokenFamilyId(), revokedCount);

            auditService.record(
                    AuditEventType.TOKEN_REUSE_DETECTED,
                    account.getUsername(),
                    "RefreshToken",
                    String.valueOf(existingToken.getId()),
                    clientIp,
                    "Revoked refresh token reused; invalidated token family " + existingToken.getTokenFamilyId());
            throw new InvalidTokenException("Refresh token reuse detected. Session family has been revoked.");
        }

        if (existingToken.isExpiredAt(now)) {
            existingToken.setRevokedAt(now);
            refreshTokenRepository.save(existingToken);
            throw new InvalidTokenException("Refresh token has expired.");
        }

        if (!account.isEnabled() || account.isLockedAt(now)) {
            existingToken.setRevokedAt(now);
            refreshTokenRepository.save(existingToken);
            throw new InvalidTokenException("User account is disabled or locked.");
        }

        String newRawRefreshToken = jwtService.generateOpaqueRefreshToken();
        RefreshToken replacement = new RefreshToken();
        replacement.setUserAccount(account);
        replacement.setTokenHash(jwtService.hashTokenSha256(newRawRefreshToken));
        replacement.setTokenFamilyId(existingToken.getTokenFamilyId());
        replacement.setExpiresAt(jwtService.calculateRefreshTokenExpiry(now));
        replacement.setCreatedAt(now);
        replacement.setCreatedByIp(truncate(clientIp, 45));
        replacement.setUserAgent(truncate(userAgent, 255));
        RefreshToken savedReplacement = refreshTokenRepository.save(replacement);

        existingToken.setRevokedAt(now);
        existingToken.setReplacedByToken(savedReplacement);
        refreshTokenRepository.save(existingToken);

        String newAccessToken = jwtService.generateAccessToken(account, now);

        auditService.record(
                AuditEventType.TOKEN_REFRESHED,
                account.getUsername(),
                "UserAccount",
                String.valueOf(account.getId()),
                clientIp,
                "Rotated refresh token in family " + existingToken.getTokenFamilyId());

        return AuthTokenResponse.bearer(
                newAccessToken,
                jwtService.getAccessTokenExpirationSeconds(),
                newRawRefreshToken,
                UserProfileResponse.fromEntity(account));
    }

    @Transactional
    public void logout(String rawRefreshToken, String actorUsername, String clientIp) {
        String tokenHash = jwtService.hashTokenSha256(rawRefreshToken.trim());
        Instant now = Instant.now();

        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.setRevokedAt(now);
                refreshTokenRepository.save(token);
            }
        });

        auditService.record(
                AuditEventType.LOGOUT,
                actorUsername,
                "UserAccount",
                null,
                clientIp,
                "Single-session logout completed");
    }

    @Transactional
    public void logoutAll(Long userAccountId, String actorUsername, String clientIp) {
        Instant now = Instant.now();
        int revokedCount = refreshTokenRepository.revokeAllActiveTokensForUser(userAccountId, now);

        auditService.record(
                AuditEventType.LOGOUT_ALL,
                actorUsername,
                "UserAccount",
                String.valueOf(userAccountId),
                clientIp,
                "Revoked " + revokedCount + " active refresh token(s)");
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUserProfile(Long userAccountId) {
        UserAccount account = userAccountRepository.findByIdWithEmployee(userAccountId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        return UserProfileResponse.fromEntity(account);
    }

    private String issueRefreshToken(
            UserAccount account,
            String familyId,
            Instant now,
            String clientIp,
            String userAgent) {
        String rawRefreshToken = jwtService.generateOpaqueRefreshToken();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUserAccount(account);
        refreshToken.setTokenHash(jwtService.hashTokenSha256(rawRefreshToken));
        refreshToken.setTokenFamilyId(familyId);
        refreshToken.setExpiresAt(jwtService.calculateRefreshTokenExpiry(now));
        refreshToken.setCreatedAt(now);
        refreshToken.setCreatedByIp(truncate(clientIp, 45));
        refreshToken.setUserAgent(truncate(userAgent, 255));
        refreshTokenRepository.save(refreshToken);
        return rawRefreshToken;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}