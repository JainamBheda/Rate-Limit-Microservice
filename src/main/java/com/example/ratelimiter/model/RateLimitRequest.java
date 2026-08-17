package com.example.ratelimiter.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record RateLimitRequest(
        @NotBlank(message = "clientId must not be blank")
        String clientId,

        @NotBlank(message = "apiKey must not be blank")
        String apiKey,

        @Positive(message = "limit must be greater than 0")
        int limit,

        @Positive(message = "refillRate must be greater than 0")
        double refillRate
) {
}
