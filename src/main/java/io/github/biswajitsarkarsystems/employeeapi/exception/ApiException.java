package io.github.biswajitsarkarsystems.employeeapi.exception;

import java.net.URI;
import java.util.Collections;
import java.util.Map;
import org.springframework.http.HttpStatus;

public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final URI type;
    private final String title;
    private final Map<String, Object> properties;

    protected ApiException(HttpStatus status, String typeUrn, String title, String detail) {
        this(status, typeUrn, title, detail, Collections.emptyMap());
    }

    protected ApiException(
            HttpStatus status,
            String typeUrn,
            String title,
            String detail,
            Map<String, Object> properties) {
        super(detail);
        this.status = status;
        this.type = URI.create(typeUrn);
        this.title = title;
        this.properties = properties == null ? Collections.emptyMap() : Map.copyOf(properties);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public URI getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public Map<String, Object> getProperties() {
        return properties;
    }
}