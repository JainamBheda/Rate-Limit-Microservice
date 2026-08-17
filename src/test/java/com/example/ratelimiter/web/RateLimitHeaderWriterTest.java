package com.example.ratelimiter.web;

import com.example.ratelimiter.model.RateLimitResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitHeaderWriterTest {

    @Test
    void writesHeadersForAllowedRequest() {
        HttpHeaders headers = new HttpHeaders();
        RateLimitHeaderWriter.apply(headers, new RateLimitResponse(true, 98, 100, 0));

        assertEquals("100", headers.getFirst(RateLimitHeaderWriter.HEADER_LIMIT));
        assertEquals("98", headers.getFirst(RateLimitHeaderWriter.HEADER_REMAINING));
        assertFalse(headers.containsHeader(RateLimitHeaderWriter.HEADER_RETRY_AFTER));
    }

    @Test
    void writesHeadersForBlockedRequest() {
        HttpHeaders headers = new HttpHeaders();
        RateLimitHeaderWriter.apply(headers, new RateLimitResponse(false, 0, 100, 5));

        assertEquals("100", headers.getFirst(RateLimitHeaderWriter.HEADER_LIMIT));
        assertEquals("0", headers.getFirst(RateLimitHeaderWriter.HEADER_REMAINING));
        assertEquals("5", headers.getFirst(RateLimitHeaderWriter.HEADER_RETRY_AFTER));
        long reset = Long.parseLong(headers.getFirst(RateLimitHeaderWriter.HEADER_RESET));
        assertTrue(reset >= InstantProvider.nowEpochSeconds());
    }
}
