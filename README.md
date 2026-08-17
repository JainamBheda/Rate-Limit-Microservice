# Rate Limit Microservice

Production-ready distributed rate limiting microservice built with **Spring Boot 4.1**, **Java 21**, and **Redis**. Other microservices call this service to decide whether an API request should be allowed, how many requests remain, and when the limit resets.

## 1. Project Overview

This service implements a **Token Bucket** rate limiter backed by Redis. It is designed for horizontal scaling: multiple instances can run concurrently and share consistent bucket state through atomic Redis Lua scripts.

**Key capabilities:**
- Check and consume rate limit tokens (`POST /api/v1/rate-limit/check`)
- Read current bucket status without consuming (`GET /api/v1/rate-limit/status/{clientId}/{apiKey}`)
- Reset a client/API bucket (`DELETE /api/v1/rate-limit/{clientId}/{apiKey}`)
- Standard rate-limit HTTP headers and `429 Too Many Requests` responses
- Health checks via Spring Boot Actuator
- OpenAPI/Swagger documentation

## 2. Architecture

```text
controller
    ↓
service
    ↓
rate limiter (TokenBucketRateLimiter)
    ↓
redis repository (RedisRateLimitRepository)
    ↓
Redis (Lua script: token_bucket.lua)
```

```text
Client / Calling Microservice
          |
          v
   Rate Limit Service (N instances)
          |
          v
         Redis
```

**Package structure:**

```text
com.example.ratelimiter
├── controller
├── service
├── limiter
├── repository
├── model
├── config
├── exception
└── web
```

## 3. Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Runtime |
| Spring Boot 4.1 | Application framework |
| Spring WebMVC | REST APIs |
| Spring Data Redis | Redis integration |
| Redis 7 | Distributed state store |
| Lombok | Boilerplate reduction |
| Bean Validation | Request validation |
| Spring Actuator | Health endpoints |
| springdoc-openapi 3.1 | API documentation |
| JUnit 5 / Mockito | Unit tests |
| Testcontainers | Integration tests |

## 4. Token Bucket Algorithm

Each `(clientId, apiKey)` pair has its own bucket:

- **capacity** — maximum tokens (burst size)
- **refillRate** — tokens added per second

Every allowed request consumes **one token**. If no token is available, the request is rejected.

Example configuration:

```text
capacity = 100
refillRate = 10 tokens/second
```

Behavior:
1. New bucket starts full at `capacity`
2. Tokens refill continuously at `refillRate`
3. Tokens never exceed `capacity`
4. When empty, `retryAfterSeconds = ceil((1 - tokens) / refillRate)`

All consume/status mutations run inside a single **Redis Lua script** so concurrent requests from multiple service instances remain safe.

## 5. Redis Data Model

**Key format:**

```text
rate_limit:{clientId}:{apiKey}
```

**Hash fields:**

| Field | Type | Description |
|---|---|---|
| `tokens` | double | Current token count |
| `lastRefillMs` | long | Last refill timestamp (ms) |
| `capacity` | int | Bucket capacity |
| `refillRate` | double | Tokens per second |

**TTL:** Keys expire after idle time (`rate-limit.key-ttl-seconds`) or the time needed for a full refill, whichever is longer.

## 6. API Documentation

Base URL: `http://localhost:8080`

Swagger UI: `http://localhost:8080/swagger-ui.html`

OpenAPI JSON: `http://localhost:8080/api-docs`

### POST `/api/v1/rate-limit/check`

Checks the limit and atomically consumes one token.

**Request:**

```json
{
  "clientId": "client-123",
  "apiKey": "payments-api",
  "limit": 100,
  "refillRate": 10
}
```

**200 OK (allowed):**

```json
{
  "allowed": true,
  "remaining": 98,
  "limit": 100,
  "retryAfterSeconds": 0
}
```

**429 Too Many Requests (blocked):**

```json
{
  "code": "RATE_LIMIT_EXCEEDED",
  "message": "Rate limit exceeded",
  "retryAfterSeconds": 5
}
```

**Headers (check and status):**
- `X-RateLimit-Limit`
- `X-RateLimit-Remaining`
- `X-RateLimit-Reset` (Unix epoch seconds when one token is available)
- `Retry-After` (only when blocked)

### GET `/api/v1/rate-limit/status/{clientId}/{apiKey}`

Returns current status without consuming a token. If no Redis key exists, returns default full capacity without creating a key.

**Response:**

```json
{
  "clientId": "client-123",
  "apiKey": "payments-api",
  "allowed": true,
  "remaining": 72,
  "limit": 100,
  "retryAfterSeconds": 0
}
```

### DELETE `/api/v1/rate-limit/{clientId}/{apiKey}`

Deletes the Redis bucket.

**Response:**

```json
{
  "message": "Rate limit reset successfully"
}
```

### Error Responses

| HTTP | Code | When |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Invalid request body/path params |
| 429 | `RATE_LIMIT_EXCEEDED` | Bucket empty on check |
| 503 | `REDIS_UNAVAILABLE` | Redis connection/operation failure |
| 500 | `INTERNAL_ERROR` | Unexpected server error |

## 7. Local Setup

**Prerequisites:**
- Java 21
- Maven 3.6+
- Redis 7 (local or Docker)

**Start Redis locally:**

```bash
docker run -d --name redis -p 6379:6379 redis:7-alpine
```

**Run the service:**

```bash
mvn spring-boot:run
```

Service starts on `http://localhost:8080`.

## 8. Docker Setup

Build and run with Docker Compose:

```bash
docker compose up --build
```

This starts:
- `redis` on port 6379
- `rate-limit-service` on port 8080

Inside Docker, the app connects to Redis using the service name `redis`.

## 9. Configuration

Environment variables (with defaults):

| Variable | Default | Description |
|---|---|---|
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6379` | Redis port |
| `REDIS_PASSWORD` | empty | Redis password |
| `RATE_LIMIT_CAPACITY` | `100` | Default bucket capacity for status endpoint |
| `RATE_LIMIT_REFILL_RATE` | `10` | Default refill rate for status endpoint |
| `RATE_LIMIT_KEY_TTL_SECONDS` | `60` | Idle key TTL |

Example `application.yml`:

```yaml
server:
  port: 8080

spring:
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}

rate-limit:
  default-capacity: ${RATE_LIMIT_CAPACITY:100}
  default-refill-rate: ${RATE_LIMIT_REFILL_RATE:10}
  key-ttl-seconds: ${RATE_LIMIT_KEY_TTL_SECONDS:60}
```

**Health check:**

```bash
curl http://localhost:8080/actuator/health
```

## 10. Running Tests

```bash
mvn clean test
```

**Test coverage:**
- Unit tests for limiter, service, controller, headers, repository mapping
- Integration tests with Testcontainers Redis (requires Docker)
- Concurrency test: 100 parallel requests with capacity 10 → exactly 10 allowed, 90 rejected

Integration tests are automatically skipped when Docker is unavailable.

## 11. Example curl Commands

**Check rate limit:**

```bash
curl -i -X POST http://localhost:8080/api/v1/rate-limit/check \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "client-123",
    "apiKey": "payments-api",
    "limit": 100,
    "refillRate": 10
  }'
```

**Get status:**

```bash
curl -i http://localhost:8080/api/v1/rate-limit/status/client-123/payments-api
```

**Reset limit:**

```bash
curl -i -X DELETE http://localhost:8080/api/v1/rate-limit/client-123/payments-api
```

## 12. Example Postman Requests

Import these into Postman:

| Method | URL | Body |
|---|---|---|
| POST | `http://localhost:8080/api/v1/rate-limit/check` | JSON body from section 6 |
| GET | `http://localhost:8080/api/v1/rate-limit/status/client-123/payments-api` | none |
| DELETE | `http://localhost:8080/api/v1/rate-limit/client-123/payments-api` | none |

Set header `Content-Type: application/json` for POST requests.

## 13. Concurrency Considerations

**Problem:** Multiple service instances handling the same client concurrently must not corrupt bucket state.

**Solution:** All token consume/status updates execute in one atomic Redis Lua script (`src/main/resources/lua/token_bucket.lua`). Redis executes Lua scripts atomically, so the pattern:

```text
GET → calculate locally → SET   ❌ NOT used
EVAL lua script atomically      ✅ used
```

**Guarantee:** For a bucket with capacity `N`, at most `N` concurrent check requests can succeed, even under heavy parallel load across multiple app instances.

## Future Extensibility

The `RateLimiter` interface allows adding additional algorithms later without rewriting the service:

```text
RateLimiter
 ├── TokenBucketRateLimiter   (implemented)
 ├── SlidingWindowRateLimiter (future)
 ├── FixedWindowRateLimiter   (future)
 └── LeakyBucketRateLimiter   (future)
```

Per-user, per-IP, per-plan (FREE/BASIC/PREMIUM/ENTERPRISE) limits can be layered on top of the same repository abstraction.

## License

Apache License 2.0
