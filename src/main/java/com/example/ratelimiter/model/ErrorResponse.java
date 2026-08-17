package com.example.ratelimiter.model;

import java.util.List;

public record ErrorResponse(
        String code,
        String message,
        List<String> details,
        Integer retryAfterSeconds
) {
    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(code, message, null, null);
    }

    public static ErrorResponse validation(String message, List<String> details) {
        return new ErrorResponse("VALIDATION_ERROR", message, details, null);
    }

    public static ErrorResponse rateLimitExceeded(int retryAfterSeconds) {
        return new ErrorResponse(
                "RATE_LIMIT_EXCEEDED",
                "Rate limit exceeded",
                null,
                retryAfterSeconds
        );
    }
}
