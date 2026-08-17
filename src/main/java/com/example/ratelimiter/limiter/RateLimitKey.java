package com.example.ratelimiter.limiter;

public final class RateLimitKey {

    private static final String PREFIX = "rate_limit:";

    private RateLimitKey() {
    }

    public static String build(String clientId, String apiKey) {
        return PREFIX + clientId + ":" + apiKey;
    }
}
