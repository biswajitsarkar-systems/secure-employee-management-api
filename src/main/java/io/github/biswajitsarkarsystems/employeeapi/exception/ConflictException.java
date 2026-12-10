package io.github.biswajitsarkarsystems.employeeapi.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends ApiException {

    public ConflictException(String detail) {
        super(HttpStatus.CONFLICT, "urn:problem-type:conflict", "Conflict", detail);
    }
}