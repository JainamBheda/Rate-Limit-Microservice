package com.example.ratelimiter.web;

import com.example.ratelimiter.model.RateLimitResponse;
import com.example.ratelimiter.model.RateLimitState;
import com.example.ratelimiter.model.RateLimitStatusResponse;
import org.springframework.http.HttpHeaders;

public final class RateLimitHeaderWriter {

    public static final String HEADER_LIMIT = "X-RateLimit-Limit";
    public static final String HEADER_REMAINING = "X-RateLimit-Remaining";
    public static final String HEADER_RESET = "X-RateLimit-Reset";
    public static final String HEADER_RETRY_AFTER = "Retry-After";

    private RateLimitHeaderWriter() {
    }

    public static void apply(HttpHeaders headers, RateLimitResponse response) {
        apply(headers, response.limit(), response.remaining(), response.retryAfterSeconds(), response.allowed());
    }

    public static void apply(HttpHeaders headers, RateLimitStatusResponse response) {
        apply(headers, response.limit(), response.remaining(), response.retryAfterSeconds(), response.allowed());
    }

    public static void apply(HttpHeaders headers, RateLimitState state) {
        apply(headers, state.limit(), state.remaining(), state.retryAfterSeconds(), state.allowed());
    }

    private static void apply(
            HttpHeaders headers,
            int limit,
            int remaining,
            int retryAfterSeconds,
            boolean allowed
    ) {
        headers.set(HEADER_LIMIT, String.valueOf(limit));
        headers.set(HEADER_REMAINING, String.valueOf(remaining));
        long resetEpochSeconds = InstantProvider.nowEpochSeconds()
                + (allowed ? 0 : Math.max(retryAfterSeconds, 0));
        headers.set(HEADER_RESET, String.valueOf(resetEpochSeconds));
        if (!allowed && retryAfterSeconds > 0) {
            headers.set(HEADER_RETRY_AFTER, String.valueOf(retryAfterSeconds));
        }
    }
}
