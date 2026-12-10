package io.github.biswajitsarkarsystems.employeeapi.exception;

import org.springframework.http.HttpStatus;

public class BadRequestException extends ApiException {

    public BadRequestException(String detail) {
        super(HttpStatus.BAD_REQUEST, "urn:problem-type:bad-request", "Bad Request", detail);
    }
}