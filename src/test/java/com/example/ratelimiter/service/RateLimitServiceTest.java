package com.example.ratelimiter.service;

import com.example.ratelimiter.config.RateLimitProperties;
import com.example.ratelimiter.exception.RateLimitExceededException;
import com.example.ratelimiter.limiter.RateLimiter;
import com.example.ratelimiter.model.RateLimitConfig;
import com.example.ratelimiter.model.RateLimitRequest;
import com.example.ratelimiter.model.RateLimitResponse;
import com.example.ratelimiter.model.RateLimitState;
import com.example.ratelimiter.model.RateLimitStatusResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock
    private RateLimiter rateLimiter;

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setDefaultCapacity(100);
        properties.setDefaultRefillRate(10);
        rateLimitService = new RateLimitService(rateLimiter, properties);
    }

    @Test
    void checkReturnsResponseWhenAllowed() {
        RateLimitRequest request = new RateLimitRequest("client-123", "payments-api", 100, 10);
        when(rateLimiter.checkAndConsume(eq("client-123"), eq("payments-api"), any(RateLimitConfig.class)))
                .thenReturn(new RateLimitState(true, 98, 100, 0));

        RateLimitResponse response = rateLimitService.check(request);

        assertEquals(true, response.allowed());
        assertEquals(98, response.remaining());
    }

    @Test
    void checkThrowsWhenBlocked() {
        RateLimitRequest request = new RateLimitRequest("client-123", "payments-api", 100, 10);
        when(rateLimiter.checkAndConsume(eq("client-123"), eq("payments-api"), any(RateLimitConfig.class)))
                .thenReturn(new RateLimitState(false, 0, 100, 5));

        assertThrows(RateLimitExceededException.class, () -> rateLimitService.check(request));
    }

    @Test
    void getStatusReturnsMappedResponse() {
        when(rateLimiter.getStatus(eq("client-123"), eq("payments-api"), any(RateLimitConfig.class)))
                .thenReturn(new RateLimitState(true, 72, 100, 0));

        RateLimitStatusResponse response = rateLimitService.getStatus("client-123", "payments-api");

        assertEquals("client-123", response.clientId());
        assertEquals(72, response.remaining());
    }

    @Test
    void resetDelegatesToLimiter() {
        rateLimitService.reset("client-123", "payments-api");
        verify(rateLimiter).reset("client-123", "payments-api");
    }
}
