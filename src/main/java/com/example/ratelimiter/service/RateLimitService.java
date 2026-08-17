package com.example.ratelimiter.service;

import com.example.ratelimiter.config.RateLimitProperties;
import com.example.ratelimiter.exception.RateLimitExceededException;
import com.example.ratelimiter.limiter.RateLimiter;
import com.example.ratelimiter.model.RateLimitConfig;
import com.example.ratelimiter.model.RateLimitRequest;
import com.example.ratelimiter.model.RateLimitResponse;
import com.example.ratelimiter.model.RateLimitState;
import com.example.ratelimiter.model.RateLimitStatusResponse;
import com.example.ratelimiter.model.ResetResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimitService {

    private final RateLimiter rateLimiter;
    private final RateLimitProperties properties;

    public RateLimitResponse check(RateLimitRequest request) {
        RateLimitConfig config = toConfig(request.limit(), request.refillRate());
        RateLimitState state = rateLimiter.checkAndConsume(
                request.clientId(),
                request.apiKey(),
                config
        );

        log.info(
                "Rate limit check clientId={} apiKey={} allowed={} remaining={}",
                request.clientId(),
                request.apiKey(),
                state.allowed(),
                state.remaining()
        );

        if (!state.allowed()) {
            throw new RateLimitExceededException(state);
        }

        return toResponse(state);
    }

    public RateLimitStatusResponse getStatus(String clientId, String apiKey) {
        RateLimitConfig config = defaultConfig();
        RateLimitState state = rateLimiter.getStatus(clientId, apiKey, config);

        log.info(
                "Rate limit status clientId={} apiKey={} allowed={} remaining={}",
                clientId,
                apiKey,
                state.allowed(),
                state.remaining()
        );

        return new RateLimitStatusResponse(
                clientId,
                apiKey,
                state.allowed(),
                state.remaining(),
                state.limit(),
                state.retryAfterSeconds()
        );
    }

    public ResetResponse reset(String clientId, String apiKey) {
        rateLimiter.reset(clientId, apiKey);
        log.info("Rate limit reset clientId={} apiKey={}", clientId, apiKey);
        return new ResetResponse("Rate limit reset successfully");
    }

    public RateLimitConfig defaultConfig() {
        return new RateLimitConfig(properties.getDefaultCapacity(), properties.getDefaultRefillRate());
    }

    private RateLimitConfig toConfig(int limit, double refillRate) {
        return new RateLimitConfig(limit, refillRate);
    }

    private RateLimitResponse toResponse(RateLimitState state) {
        return new RateLimitResponse(
                state.allowed(),
                state.remaining(),
                state.limit(),
                state.retryAfterSeconds()
        );
    }
}
