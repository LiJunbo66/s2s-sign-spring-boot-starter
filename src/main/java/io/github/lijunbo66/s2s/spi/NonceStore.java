package io.github.lijunbo66.s2s.spi;

import java.time.Duration;

/**
 * SPI for storing used nonces within the timestamp tolerance window to prevent replay attacks.
 */
public interface NonceStore {

    /**
     * Atomically records a nonce if it does not already exist (or has expired).
     *
     * @param key unique nonce key (typically {@code appId:nonce})
     * @param ttl expiration duration
     * @return {@code true} if the nonce was newly recorded; {@code false} if it was already seen (replay)
     */
    boolean putIfAbsent(String key, Duration ttl);
}
