package com.example.ratelimiter.limiter;

import com.example.ratelimiter.model.RateLimitConfig;
import com.example.ratelimiter.model.RateLimitState;
import com.example.ratelimiter.repository.RateLimitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenBucketRateLimiterTest {

    @Mock
    private RateLimitRepository rateLimitRepository;

    private TokenBucketRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new TokenBucketRateLimiter(rateLimitRepository, Duration.ofSeconds(60));
    }

    @Test
    void checkAndConsumeDelegatesToRepository() {
        RateLimitConfig config = new RateLimitConfig(100, 10);
        RateLimitState expected = new RateLimitState(true, 99, 100, 0);
        when(rateLimitRepository.tryConsume(eq("rate_limit:client-1:api-1"), eq(config), any()))
                .thenReturn(expected);

        RateLimitState result = rateLimiter.checkAndConsume("client-1", "api-1", config);

        assertEquals(expected, result);
    }

    @Test
    void getStatusReturnsDefaultsWhenKeyMissing() {
        RateLimitConfig config = new RateLimitConfig(100, 10);
        when(rateLimitRepository.get("rate_limit:client-1:api-1")).thenReturn(null);

        RateLimitState result = rateLimiter.getStatus("client-1", "api-1", config);

        assertTrue(result.allowed());
        assertEquals(100, result.remaining());
        verify(rateLimitRepository, never()).getStatus(any(), any(), any());
    }

    @Test
    void getStatusUsesRepositoryWhenKeyExists() {
        RateLimitConfig config = new RateLimitConfig(100, 10);
        when(rateLimitRepository.get("rate_limit:client-1:api-1"))
                .thenReturn(new RateLimitState(true, 72, 100, 0));
        when(rateLimitRepository.getStatus(eq("rate_limit:client-1:api-1"), eq(config), any()))
                .thenReturn(new RateLimitState(true, 72, 100, 0));

        RateLimitState result = rateLimiter.getStatus("client-1", "api-1", config);

        assertEquals(72, result.remaining());
    }

    @Test
    void resetDeletesKey() {
        rateLimiter.reset("client-1", "api-1");
        verify(rateLimitRepository).delete("rate_limit:client-1:api-1");
    }
}
