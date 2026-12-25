package io.github.lijunbo66.s2s.spi;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Default in-memory {@link NonceStore} with lazy expiration cleanup.
 * Suitable for single-instance deployments and testing; use {@link RedisNonceStore} for multi-instance clusters.
 */
public class InMemoryNonceStore implements NonceStore {

    private static final int CLEANUP_THRESHOLD = 4096;

    private final ConcurrentHashMap<String, Long> store = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryNonceStore() {
        this(Clock.systemUTC());
    }

    public InMemoryNonceStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean putIfAbsent(String key, Duration ttl) {
        long now = clock.millis();
        if (store.size() >= CLEANUP_THRESHOLD) {
            evictExpired(now);
        }
        long expireAt = now + ttl.toMillis();
        AtomicBoolean inserted = new AtomicBoolean(false);
        store.compute(key, (k, existingExpireAt) -> {
            if (existingExpireAt == null || existingExpireAt <= now) {
                inserted.set(true);
                return expireAt;
            }
            return existingExpireAt;
        });
        return inserted.get();
    }

    private void evictExpired(long now) {
        store.entrySet().removeIf(entry -> entry.getValue() <= now);
    }
}
