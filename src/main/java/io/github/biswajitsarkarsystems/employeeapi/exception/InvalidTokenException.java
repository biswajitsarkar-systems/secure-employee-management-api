package io.github.biswajitsarkarsystems.employeeapi.exception;

import org.springframework.http.HttpStatus;

public class InvalidTokenException extends ApiException {

    public InvalidTokenException(String detail) {
        super(HttpStatus.UNAUTHORIZED, "urn:problem-type:invalid-token", "Invalid Refresh Token", detail);
    }
}