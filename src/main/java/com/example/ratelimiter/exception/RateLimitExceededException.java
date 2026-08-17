package com.example.ratelimiter.exception;

import com.example.ratelimiter.model.RateLimitState;
import lombok.Getter;

@Getter
public class RateLimitExceededException extends RuntimeException {

    private final RateLimitState state;

    public RateLimitExceededException(RateLimitState state) {
        super("Rate limit exceeded");
        this.state = state;
    }
}
