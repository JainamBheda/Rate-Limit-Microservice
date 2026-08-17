package com.example.ratelimiter.repository;

import com.example.ratelimiter.exception.RateLimitException;
import com.example.ratelimiter.model.RateLimitConfig;
import com.example.ratelimiter.model.RateLimitState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Slf4j
@Repository
@RequiredArgsConstructor
public class RedisRateLimitRepository implements RateLimitRepository {

    private static final String CONSUME_FLAG = "1";
    private static final String STATUS_FLAG = "0";

    private final StringRedisTemplate redisTemplate;
    private final RedisScript<List<Long>> tokenBucketScript;

    @Override
    public RateLimitState tryConsume(String key, RateLimitConfig config, Duration ttl) {
        return executeScript(key, config, ttl, CONSUME_FLAG);
    }

    @Override
    public RateLimitState getStatus(String key, RateLimitConfig config, Duration ttl) {
        return executeScript(key, config, ttl, STATUS_FLAG);
    }

    @Override
    public RateLimitState get(String key) {
        try {
            Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
            if (entries.isEmpty()) {
                return null;
            }
            double tokens = parseDouble(entries.get("tokens"));
            int capacity = parseInt(entries.get("capacity"));
            return new RateLimitState(tokens >= 1, (int) Math.floor(tokens), capacity, 0);
        } catch (DataAccessException ex) {
            log.error("Rate limiter Redis operation failed for key={}", key, ex);
            throw new RateLimitException("Redis operation failed", ex);
        }
    }

    @Override
    public void delete(String key) {
        try {
            redisTemplate.delete(key);
        } catch (DataAccessException ex) {
            log.error("Rate limiter Redis operation failed for key={}", key, ex);
            throw new RateLimitException("Redis operation failed", ex);
        }
    }

    private RateLimitState executeScript(String key, RateLimitConfig config, Duration ttl, String consumeFlag) {
        try {
            long ttlMs = calculateTtlMs(config, ttl);
            List<Long> result = redisTemplate.execute(
                    tokenBucketScript,
                    List.of(key),
                    String.valueOf(config.capacity()),
                    String.valueOf(config.refillRate()),
                    String.valueOf(ttlMs),
                    consumeFlag
            );

            if (result == null || result.size() < 4) {
                throw new RateLimitException("Unexpected Redis script response");
            }

            return mapResult(result);
        } catch (DataAccessException ex) {
            log.error("Rate limiter Redis operation failed for key={}", key, ex);
            throw new RateLimitException("Redis operation failed", ex);
        }
    }

    /**
     * Ensures the bucket key survives long enough for a full refill cycle.
     */
    long calculateTtlMs(RateLimitConfig config, Duration configuredTtl) {
        long refillMs = (long) Math.ceil((config.capacity() / config.refillRate()) * 1000.0) + 1000L;
        return Math.max(configuredTtl.toMillis(), refillMs);
    }

    private RateLimitState mapResult(List<Long> result) {
        boolean allowed = result.get(0) == 1L;
        int remaining = result.get(1).intValue();
        int limit = result.get(2).intValue();
        int retryAfterSeconds = result.get(3).intValue();
        return new RateLimitState(allowed, remaining, limit, retryAfterSeconds);
    }

    private double parseDouble(Object value) {
        if (value == null) {
            return 0.0;
        }
        return Double.parseDouble(value.toString());
    }

    private int parseInt(Object value) {
        if (value == null) {
            return 0;
        }
        return Integer.parseInt(value.toString());
    }
}
