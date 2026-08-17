package com.example.ratelimiter.repository;

import com.example.ratelimiter.model.RateLimitConfig;
import com.example.ratelimiter.model.RateLimitState;

import java.time.Duration;

public interface RateLimitRepository {

    RateLimitState tryConsume(String key, RateLimitConfig config, Duration ttl);

    RateLimitState getStatus(String key, RateLimitConfig config, Duration ttl);

    RateLimitState get(String key);

    void delete(String key);
}
