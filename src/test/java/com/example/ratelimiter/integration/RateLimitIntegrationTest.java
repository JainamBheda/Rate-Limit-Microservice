package com.example.ratelimiter.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import com.example.ratelimiter.TestRestClientConfig;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
@EnabledIf("com.example.ratelimiter.support.DockerConditions#isDockerAvailable")
@Import(TestRestClientConfig.class)
class RateLimitIntegrationTest {

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void registerRedisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private RestClient.Builder restClientBuilder;

    private RestClient restClient;

    @BeforeEach
    void setUp() {
        restClient = restClientBuilder.baseUrl("http://localhost:" + port).build();
    }

    @Test
    void checkAllowsRequestsUntilCapacityIsReached() {
        String clientId = "integration-client-" + System.nanoTime();
        String body = checkBody(clientId, 5, 10);

        for (int i = 0; i < 5; i++) {
            Map<?, ?> response = postCheck(body);
            assertEquals(true, response.get("allowed"));
        }

        ResponseEntity<Map> blocked = restClient.post()
                .uri("/api/v1/rate-limit/check")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                })
                .toEntity(Map.class);

        assertEquals(429, blocked.getStatusCode().value());
        assertEquals("RATE_LIMIT_EXCEEDED", blocked.getBody().get("code"));
    }

    @Test
    void statusDoesNotCreateKeyWhenMissing() {
        String clientId = "missing-client-" + System.nanoTime();

        Map<?, ?> response = restClient.get()
                .uri("/api/v1/rate-limit/status/{clientId}/{apiKey}", clientId, "payments-api")
                .retrieve()
                .body(Map.class);

        assertEquals(100, response.get("remaining"));
        assertEquals(true, response.get("allowed"));
    }

    @Test
    void resetRestoresFullCapacity() {
        String clientId = "reset-client-" + System.nanoTime();
        String body = checkBody(clientId, 3, 10);

        for (int i = 0; i < 3; i++) {
            postCheck(body);
        }

        restClient.delete()
                .uri("/api/v1/rate-limit/{clientId}/{apiKey}", clientId, "payments-api")
                .retrieve()
                .toBodilessEntity();

        Map<?, ?> response = postCheck(body);

        assertEquals(true, response.get("allowed"));
        assertEquals(2, response.get("remaining"));
    }

    @Test
    void concurrentRequestsRespectCapacity() throws Exception {
        String clientId = "concurrent-client-" + System.nanoTime();
        String body = checkBody(clientId, 10, 10);

        int totalRequests = 100;
        AtomicInteger allowedCount = new AtomicInteger();
        AtomicInteger rejectedCount = new AtomicInteger();
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalRequests);

        try (ExecutorService executor = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < totalRequests; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        ResponseEntity<Map> response = restClient.post()
                                .uri("/api/v1/rate-limit/check")
                                .contentType(MediaType.APPLICATION_JSON)
                                .body(body)
                                .retrieve()
                                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                                })
                                .toEntity(Map.class);

                        if (response.getStatusCode().is2xxSuccessful()) {
                            allowedCount.incrementAndGet();
                        } else if (response.getStatusCode().value() == 429) {
                            rejectedCount.incrementAndGet();
                        }
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await();
        }

        assertEquals(10, allowedCount.get());
        assertEquals(90, rejectedCount.get());
    }

    @Test
    void tokensRefillOverTime() throws InterruptedException {
        String clientId = "refill-client-" + System.nanoTime();
        String body = checkBody(clientId, 2, 5);

        for (int i = 0; i < 2; i++) {
            postCheck(body);
        }

        Thread.sleep(1200);

        Map<?, ?> response = postCheck(body);
        assertTrue((Boolean) response.get("allowed"));
    }

    @Test
    void invalidRequestReturns400() {
        ResponseEntity<Map> response = restClient.post()
                .uri("/api/v1/rate-limit/check")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "clientId": "",
                          "apiKey": "",
                          "limit": 0,
                          "refillRate": 0
                        }
                        """)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                })
                .toEntity(Map.class);

        assertEquals(400, response.getStatusCode().value());
        assertEquals("VALIDATION_ERROR", response.getBody().get("code"));
    }

    private Map<?, ?> postCheck(String body) {
        return restClient.post()
                .uri("/api/v1/rate-limit/check")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
    }

    private String checkBody(String clientId, int limit, double refillRate) {
        return """
                {
                  "clientId": "%s",
                  "apiKey": "payments-api",
                  "limit": %d,
                  "refillRate": %s
                }
                """.formatted(clientId, limit, refillRate);
    }
}
