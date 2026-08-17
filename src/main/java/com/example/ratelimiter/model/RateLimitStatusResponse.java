package com.example.ratelimiter.model;

public record RateLimitStatusResponse(
        String clientId,
        String apiKey,
        boolean allowed,
        int remaining,
        int limit,
        int retryAfterSeconds
) {
}
