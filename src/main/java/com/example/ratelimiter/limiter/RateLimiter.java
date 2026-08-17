package com.example.ratelimiter.limiter;

import com.example.ratelimiter.model.RateLimitConfig;
import com.example.ratelimiter.model.RateLimitState;

public interface RateLimiter {

    RateLimitState checkAndConsume(String clientId, String apiKey, RateLimitConfig config);

    RateLimitState getStatus(String clientId, String apiKey, RateLimitConfig config);

    void reset(String clientId, String apiKey);
}
