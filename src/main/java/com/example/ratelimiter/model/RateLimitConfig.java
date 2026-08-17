package com.example.ratelimiter.model;

public record RateLimitConfig(
        int capacity,
        double refillRate
) {
}
