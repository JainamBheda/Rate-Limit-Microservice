package com.example.ratelimiter.web;

import java.time.Instant;

public final class InstantProvider {

    private InstantProvider() {
    }

    public static long nowEpochSeconds() {
        return Instant.now().getEpochSecond();
    }
}
