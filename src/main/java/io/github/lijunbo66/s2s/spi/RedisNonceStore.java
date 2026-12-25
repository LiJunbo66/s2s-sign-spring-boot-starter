package io.github.lijunbo66.s2s.spi;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Distributed {@link NonceStore} backed by Redis {@code SETNX} with TTL.
 */
public class RedisNonceStore implements NonceStore {

    private static final String KEY_PREFIX = "s2s:nonce:";

    private final StringRedisTemplate redisTemplate;

    public RedisNonceStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean putIfAbsent(String key, Duration ttl) {
        Boolean result = redisTemplate.opsForValue().setIfAbsent(KEY_PREFIX + key, "1", ttl);
        return Boolean.TRUE.equals(result);
    }
}
