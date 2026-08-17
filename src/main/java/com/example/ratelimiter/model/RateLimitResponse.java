package com.example.ratelimiter.model;

public record RateLimitResponse(
        boolean allowed,
        int remaining,
        int limit,
        int retryAfterSeconds
) {
}
