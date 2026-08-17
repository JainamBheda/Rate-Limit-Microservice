package com.example.ratelimiter.controller;

import com.example.ratelimiter.model.RateLimitRequest;
import com.example.ratelimiter.model.RateLimitResponse;
import com.example.ratelimiter.model.RateLimitStatusResponse;
import com.example.ratelimiter.model.ResetResponse;
import com.example.ratelimiter.service.RateLimitService;
import com.example.ratelimiter.web.RateLimitHeaderWriter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rate-limit")
@Validated
@RequiredArgsConstructor
@Tag(name = "Rate Limit", description = "Distributed token-bucket rate limiting APIs")
public class RateLimitController {

    private final RateLimitService rateLimitService;

    @PostMapping("/check")
    @Operation(
            summary = "Check and consume a rate limit token",
            description = "Evaluates whether a request is allowed and atomically consumes one token when allowed."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Request allowed",
                    headers = {
                            @Header(name = RateLimitHeaderWriter.HEADER_LIMIT, description = "Configured bucket capacity"),
                            @Header(name = RateLimitHeaderWriter.HEADER_REMAINING, description = "Remaining tokens"),
                            @Header(name = RateLimitHeaderWriter.HEADER_RESET, description = "Unix epoch seconds when one token is available")
                    },
                    content = @Content(schema = @Schema(implementation = RateLimitResponse.class))
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Rate limit exceeded",
                    headers = {
                            @Header(name = RateLimitHeaderWriter.HEADER_LIMIT, description = "Configured bucket capacity"),
                            @Header(name = RateLimitHeaderWriter.HEADER_REMAINING, description = "Remaining tokens"),
                            @Header(name = RateLimitHeaderWriter.HEADER_RESET, description = "Unix epoch seconds when one token is available"),
                            @Header(name = RateLimitHeaderWriter.HEADER_RETRY_AFTER, description = "Seconds until one token is available")
                    }
            ),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "503", description = "Redis unavailable")
    })
    public ResponseEntity<RateLimitResponse> check(@Valid @RequestBody RateLimitRequest request) {
        RateLimitResponse response = rateLimitService.check(request);
        HttpHeaders headers = new HttpHeaders();
        RateLimitHeaderWriter.apply(headers, response);
        return ResponseEntity.ok().headers(headers).body(response);
    }

    @GetMapping("/status/{clientId}/{apiKey}")
    @Operation(
            summary = "Get current rate limit status",
            description = "Returns the current bucket state without consuming a token."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Current status",
                    headers = {
                            @Header(name = RateLimitHeaderWriter.HEADER_LIMIT, description = "Configured bucket capacity"),
                            @Header(name = RateLimitHeaderWriter.HEADER_REMAINING, description = "Remaining tokens"),
                            @Header(name = RateLimitHeaderWriter.HEADER_RESET, description = "Unix epoch seconds when one token is available")
                    },
                    content = @Content(schema = @Schema(implementation = RateLimitStatusResponse.class))
            ),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "503", description = "Redis unavailable")
    })
    public ResponseEntity<RateLimitStatusResponse> status(
            @PathVariable @NotBlank(message = "clientId must not be blank") String clientId,
            @PathVariable @NotBlank(message = "apiKey must not be blank") String apiKey
    ) {
        RateLimitStatusResponse response = rateLimitService.getStatus(clientId, apiKey);
        HttpHeaders headers = new HttpHeaders();
        RateLimitHeaderWriter.apply(headers, response);
        return ResponseEntity.ok().headers(headers).body(response);
    }

    @DeleteMapping("/{clientId}/{apiKey}")
    @Operation(summary = "Reset rate limit", description = "Deletes the Redis bucket for the client/API pair.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rate limit reset"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "503", description = "Redis unavailable")
    })
    public ResponseEntity<ResetResponse> reset(
            @PathVariable @NotBlank(message = "clientId must not be blank") String clientId,
            @PathVariable @NotBlank(message = "apiKey must not be blank") String apiKey
    ) {
        return ResponseEntity.ok(rateLimitService.reset(clientId, apiKey));
    }
}
