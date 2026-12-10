package io.github.biswajitsarkarsystems.employeeapi.exception;

import io.github.biswajitsarkarsystems.employeeapi.security.CorrelationIdFilter;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApiException(
            ApiException ex,
            HttpServletRequest request) {
        ProblemDetail problem = buildProblem(
                ex.getStatus(),
                ex.getType(),
                ex.getTitle(),
                ex.getMessage(),
                request);
        ex.getProperties().forEach(problem::setProperty);
        return toResponse(ex.getStatus(), problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationErrors(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                URI.create("urn:problem-type:validation-error"),
                "Validation Failed",
                "One or more request fields failed validation.",
                request);
        problem.setProperty("errors", fieldErrors);
        return toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            ConstraintViolationException ex,
            HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(violation ->
                fieldErrors.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                URI.create("urn:problem-type:validation-error"),
                "Validation Failed",
                "One or more request parameters failed validation.",
                request);
        problem.setProperty("errors", fieldErrors);
        return toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<ProblemDetail> handleMalformedRequest(
            Exception ex,
            HttpServletRequest request) {
        String detail = "Request payload or query parameter is malformed or has an invalid value.";
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            detail = "Invalid value for parameter '" + mismatch.getName() + "'.";
        } else if (ex instanceof MissingServletRequestParameterException missing) {
            detail = "Required query parameter '" + missing.getParameterName() + "' is missing.";
        }

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                URI.create("urn:problem-type:malformed-request"),
                "Malformed Request",
                detail,
                request);
        return toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthenticationException(
            AuthenticationException ex,
            HttpServletRequest request) {
        ProblemDetail problem = buildProblem(
                HttpStatus.UNAUTHORIZED,
                URI.create("urn:problem-type:unauthorized"),
                "Unauthorized",
                "Authentication is required or credentials are invalid.",
                request);
        return toResponse(HttpStatus.UNAUTHORIZED, problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDeniedException(
            AccessDeniedException ex,
            HttpServletRequest request) {
        ProblemDetail problem = buildProblem(
                HttpStatus.FORBIDDEN,
                URI.create("urn:problem-type:forbidden"),
                "Forbidden",
                "You do not have sufficient permissions to perform this action.",
                request);
        return toResponse(HttpStatus.FORBIDDEN, problem);
    }

    @ExceptionHandler({
            ObjectOptimisticLockingFailureException.class,
            OptimisticLockException.class
    })
    public ResponseEntity<ProblemDetail> handleOptimisticLockConflict(
            Exception ex,
            HttpServletRequest request) {
        ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                URI.create("urn:problem-type:optimistic-lock-conflict"),
                "Concurrent Modification Conflict",
                "The resource was updated by another request. Reload the latest version and retry.",
                request);
        return toResponse(HttpStatus.CONFLICT, problem);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(
            DataIntegrityViolationException ex,
            HttpServletRequest request) {
        log.warn("Database integrity violation on {} [correlationId={}]: {}",
                request.getRequestURI(),
                MDC.get(CorrelationIdFilter.MDC_CORRELATION_ID_KEY),
                ex.getMostSpecificCause().getMessage());

        ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                URI.create("urn:problem-type:data-integrity-conflict"),
                "Data Integrity Conflict",
                "The operation conflicts with existing data or relational constraints.",
                request);
        return toResponse(HttpStatus.CONFLICT, problem);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResourceFound(
            NoResourceFoundException ex,
            HttpServletRequest request) {
        ProblemDetail problem = buildProblem(
                HttpStatus.NOT_FOUND,
                URI.create("urn:problem-type:not-found"),
                "Endpoint Not Found",
                "The requested resource path does not exist.",
                request);
        return toResponse(HttpStatus.NOT_FOUND, problem);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex,
            HttpServletRequest request) {
        ProblemDetail problem = buildProblem(
                HttpStatus.METHOD_NOT_ALLOWED,
                URI.create("urn:problem-type:method-not-allowed"),
                "Method Not Allowed",
                "HTTP method '" + ex.getMethod() + "' is not supported for this endpoint.",
                request);
        return toResponse(HttpStatus.METHOD_NOT_ALLOWED, problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnhandledException(
            Exception ex,
            HttpServletRequest request) {
        String correlationId = MDC.get(CorrelationIdFilter.MDC_CORRELATION_ID_KEY);
        log.error("Unhandled exception on {} [correlationId={}]", request.getRequestURI(), correlationId, ex);

        ProblemDetail problem = buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                URI.create("urn:problem-type:internal-error"),
                "Internal Server Error",
                "An unexpected error occurred. Reference correlationId when contacting support.",
                request);
        return toResponse(HttpStatus.INTERNAL_SERVER_ERROR, problem);
    }

    private ProblemDetail buildProblem(
            HttpStatus status,
            URI type,
            String title,
            String detail,
            HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(type);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now().toString());
        problem.setProperty("correlationId", MDC.get(CorrelationIdFilter.MDC_CORRELATION_ID_KEY));
        return problem;
    }

    private ResponseEntity<ProblemDetail> toResponse(HttpStatus status, ProblemDetail problem) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}