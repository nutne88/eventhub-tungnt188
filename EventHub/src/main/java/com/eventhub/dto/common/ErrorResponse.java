package com.eventhub.dto.common;

import java.time.Instant;
import java.util.List;

/**
 * Single, consistent API error contract used for every 4xx/5xx response,
 * including Spring Security authentication/authorization failures.
 * Never contains a stack trace, SQL text, class name, or secret.
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        List<FieldViolation> violations
) {
    public record FieldViolation(String field, String message) {
    }

    public static ErrorResponse of(int status, String code, String message, String path) {
        return new ErrorResponse(Instant.now(), status, code, message, path, List.of());
    }

    public static ErrorResponse of(int status, String code, String message, String path,
                                    List<FieldViolation> violations) {
        return new ErrorResponse(Instant.now(), status, code, message, path, violations);
    }
}
