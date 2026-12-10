package io.github.biswajitsarkarsystems.employeeapi.exception;

import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;

public class AccountLockedException extends ApiException {

    public AccountLockedException(Instant lockedUntil) {
        super(
                HttpStatus.LOCKED,
                "urn:problem-type:account-locked",
                "Account Locked",
                "Account is temporarily locked due to multiple failed login attempts. Try again later.",
                Map.of("lockedUntil", lockedUntil.toString()));
    }
}