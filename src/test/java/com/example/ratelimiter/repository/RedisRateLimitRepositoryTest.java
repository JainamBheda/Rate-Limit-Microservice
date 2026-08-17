package com.example.ratelimiter.repository;

import com.example.ratelimiter.model.RateLimitConfig;
import com.example.ratelimiter.model.RateLimitState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RedisRateLimitRepositoryTest {

    private StringRedisTemplate redisTemplate;
    private RedisRateLimitRepository repository;

    @BeforeEach
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        DefaultRedisScript<List<Long>> script = new DefaultRedisScript<>();
        script.setScriptText("return {1, 99, 100, 0}");
        script.setResultType((Class<List<Long>>) (Class<?>) List.class);
        repository = new RedisRateLimitRepository(redisTemplate, script);
    }

    @Test
    void tryConsumeMapsScriptResult() {
        when(redisTemplate.execute(any(), eq(List.of("rate_limit:c:a")), any(), any(), any(), any()))
                .thenReturn(List.of(1L, 99L, 100L, 0L));

        RateLimitState state = repository.tryConsume(
                "rate_limit:c:a",
                new RateLimitConfig(100, 10),
                Duration.ofSeconds(60)
        );

        assertTrue(state.allowed());
        assertEquals(99, state.remaining());
    }

    @Test
    void calculateTtlUsesMaxOfConfiguredAndRefillTime() {
        long ttlMs = repository.calculateTtlMs(new RateLimitConfig(100, 10), Duration.ofSeconds(60));
        assertTrue(ttlMs >= 60_000L);
        assertTrue(ttlMs >= 11_000L);
    }

    @Test
    void getStatusMapsBlockedResult() {
        when(redisTemplate.execute(any(), eq(List.of("rate_limit:c:a")), any(), any(), any(), any()))
                .thenReturn(List.of(0L, 0L, 10L, 2L));

        RateLimitState state = repository.getStatus(
                "rate_limit:c:a",
                new RateLimitConfig(10, 5),
                Duration.ofSeconds(60)
        );

        assertFalse(state.allowed());
        assertEquals(2, state.retryAfterSeconds());
    }
}
