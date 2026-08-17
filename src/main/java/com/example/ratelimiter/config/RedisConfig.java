package com.example.ratelimiter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

@Configuration
public class RedisConfig {

    @Bean
    RedisScript<List<Long>> tokenBucketScript() throws IOException {
        DefaultRedisScript<List<Long>> script = new DefaultRedisScript<>();
        script.setResultType((Class<List<Long>>) (Class<?>) List.class);
        try (var inputStream = getClass().getClassLoader().getResourceAsStream("lua/token_bucket.lua")) {
            if (inputStream == null) {
                throw new IllegalStateException("Lua script token_bucket.lua not found on classpath");
            }
            script.setScriptText(new String(inputStream.readAllBytes(), StandardCharsets.UTF_8));
        }
        return script;
    }

    @Bean
    Duration rateLimitKeyTtl(RateLimitProperties properties) {
        return Duration.ofSeconds(properties.getKeyTtlSeconds());
    }
}
