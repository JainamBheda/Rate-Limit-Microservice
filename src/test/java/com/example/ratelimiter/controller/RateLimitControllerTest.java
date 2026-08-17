package com.example.ratelimiter.controller;

import com.example.ratelimiter.exception.GlobalExceptionHandler;
import com.example.ratelimiter.exception.RateLimitExceededException;
import com.example.ratelimiter.model.RateLimitRequest;
import com.example.ratelimiter.model.RateLimitResponse;
import com.example.ratelimiter.model.RateLimitState;
import com.example.ratelimiter.model.RateLimitStatusResponse;
import com.example.ratelimiter.model.ResetResponse;
import com.example.ratelimiter.service.RateLimitService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RateLimitController.class)
@Import(GlobalExceptionHandler.class)
class RateLimitControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private ObjectMapper objectMapper;

    @MockitoBean
    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
    }

    @Test
    void checkReturns200WhenAllowed() throws Exception {
        when(rateLimitService.check(any(RateLimitRequest.class)))
                .thenReturn(new RateLimitResponse(true, 98, 100, 0));

        mockMvc.perform(post("/api/v1/rate-limit/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RateLimitRequest("client-123", "payments-api", 100, 10))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.remaining").value(98))
                .andExpect(header().string("X-RateLimit-Limit", "100"))
                .andExpect(header().string("X-RateLimit-Remaining", "98"));
    }

    @Test
    void checkReturns429WhenBlocked() throws Exception {
        doThrow(new RateLimitExceededException(new RateLimitState(false, 0, 100, 5)))
                .when(rateLimitService).check(any(RateLimitRequest.class));

        mockMvc.perform(post("/api/v1/rate-limit/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RateLimitRequest("client-123", "payments-api", 100, 10))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.retryAfterSeconds").value(5))
                .andExpect(header().string("Retry-After", "5"));
    }

    @Test
    void checkReturns400ForInvalidRequest() throws Exception {
        mockMvc.perform(post("/api/v1/rate-limit/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": "",
                                  "apiKey": "payments-api",
                                  "limit": 0,
                                  "refillRate": -1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    void statusReturnsCurrentState() throws Exception {
        when(rateLimitService.getStatus("client-123", "payments-api"))
                .thenReturn(new RateLimitStatusResponse("client-123", "payments-api", true, 72, 100, 0));

        mockMvc.perform(get("/api/v1/rate-limit/status/client-123/payments-api"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remaining").value(72));
    }

    @Test
    void resetReturnsSuccessMessage() throws Exception {
        when(rateLimitService.reset("client-123", "payments-api"))
                .thenReturn(new ResetResponse("Rate limit reset successfully"));

        mockMvc.perform(delete("/api/v1/rate-limit/client-123/payments-api"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Rate limit reset successfully"));
    }
}
