package com.example.ratelimiter.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI rateLimitOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Rate Limit Service API")
                        .description("Distributed token-bucket rate limiting microservice backed by Redis.")
                        .version("1.0.0")
                        .contact(new Contact().name("Rate Limit Service")));
    }
}
