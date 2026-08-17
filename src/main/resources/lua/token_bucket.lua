-- Atomic token bucket rate limiter for Redis.
-- KEYS[1]: bucket key (hash)
-- ARGV[1]: capacity (integer)
-- ARGV[2]: refillRate (tokens per second, float)
-- ARGV[3]: ttlMs (key expiration in milliseconds)
-- ARGV[4]: consume (1 = consume token, 0 = status only)
--
-- Returns: { allowed (0|1), remaining (int), capacity (int), retryAfterSeconds (int) }

local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local refillRate = tonumber(ARGV[2])
local ttlMs = tonumber(ARGV[3])
local consume = tonumber(ARGV[4])

local timeResult = redis.call('TIME')
local nowMs = (tonumber(timeResult[1]) * 1000) + math.floor(tonumber(timeResult[2]) / 1000)

local tokensField = redis.call('HGET', key, 'tokens')
local lastRefillField = redis.call('HGET', key, 'lastRefillMs')

local tokens
local lastRefillMs

if tokensField == false or lastRefillField == false then
    tokens = capacity
    lastRefillMs = nowMs
else
    tokens = tonumber(tokensField)
    lastRefillMs = tonumber(lastRefillField)
    local elapsedSeconds = (nowMs - lastRefillMs) / 1000.0
    if elapsedSeconds > 0 then
        tokens = math.min(capacity, tokens + (elapsedSeconds * refillRate))
        lastRefillMs = nowMs
    end
end

local allowed = 0
local retryAfter = 0

if consume == 1 then
    if tokens >= 1 then
        tokens = tokens - 1
        allowed = 1
        retryAfter = 0
    else
        allowed = 0
        local deficit = 1 - tokens
        retryAfter = math.ceil(deficit / refillRate)
        if retryAfter < 1 then
            retryAfter = 1
        end
    end
else
    if tokens >= 1 then
        allowed = 1
        retryAfter = 0
    else
        allowed = 0
        local deficit = 1 - tokens
        retryAfter = math.ceil(deficit / refillRate)
        if retryAfter < 1 then
            retryAfter = 1
        end
    end
end

redis.call('HSET', key,
    'tokens', tostring(tokens),
    'lastRefillMs', tostring(lastRefillMs),
    'capacity', tostring(capacity),
    'refillRate', tostring(refillRate)
)
redis.call('PEXPIRE', key, ttlMs)

local remaining = math.floor(tokens)
if remaining < 0 then
    remaining = 0
end

return { allowed, remaining, capacity, retryAfter }
