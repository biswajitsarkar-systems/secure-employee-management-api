package io.github.biswajitsarkarsystems.employeeapi.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, "urn:problem-type:not-found", "Resource Not Found", detail);
    }
}