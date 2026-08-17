package com.example.ratelimiter.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "rate-limit")
public class RateLimitProperties {

    private int defaultCapacity = 100;
    private double defaultRefillRate = 10.0;
    private long keyTtlSeconds = 60;
}
