package com.example.ratelimiter.model;

public record RateLimitState(
        boolean allowed,
        int remaining,
        int limit,
        int retryAfterSeconds
) {
}
