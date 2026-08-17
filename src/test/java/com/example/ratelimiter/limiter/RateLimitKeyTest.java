package com.example.ratelimiter.limiter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RateLimitKeyTest {

    @Test
    void buildsRedisKeyWithPrefix() {
        assertEquals("rate_limit:client-123:payments-api", RateLimitKey.build("client-123", "payments-api"));
    }
}
