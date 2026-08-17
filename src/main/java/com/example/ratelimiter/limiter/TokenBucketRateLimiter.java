package com.example.ratelimiter.limiter;

import com.example.ratelimiter.model.RateLimitConfig;
import com.example.ratelimiter.model.RateLimitState;
import com.example.ratelimiter.repository.RateLimitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class TokenBucketRateLimiter implements RateLimiter {

    private final RateLimitRepository rateLimitRepository;
    private final Duration keyTtl;

    @Override
    public RateLimitState checkAndConsume(String clientId, String apiKey, RateLimitConfig config) {
        String key = RateLimitKey.build(clientId, apiKey);
        return rateLimitRepository.tryConsume(key, config, keyTtl);
    }

    @Override
    public RateLimitState getStatus(String clientId, String apiKey, RateLimitConfig config) {
        String key = RateLimitKey.build(clientId, apiKey);
        RateLimitState existing = rateLimitRepository.get(key);
        if (existing == null) {
            return new RateLimitState(true, config.capacity(), config.capacity(), 0);
        }
        return rateLimitRepository.getStatus(key, config, keyTtl);
    }

    @Override
    public void reset(String clientId, String apiKey) {
        rateLimitRepository.delete(RateLimitKey.build(clientId, apiKey));
    }
}
