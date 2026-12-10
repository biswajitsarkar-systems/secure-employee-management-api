package io.github.biswajitsarkarsystems.employeeapi.exception;

import org.springframework.http.HttpStatus;

public class AuthenticationFailedException extends ApiException {

    public AuthenticationFailedException(String detail) {
        super(HttpStatus.UNAUTHORIZED, "urn:problem-type:authentication-failed", "Authentication Failed", detail);
    }
}