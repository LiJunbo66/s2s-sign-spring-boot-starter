package io.github.lijunbo66.s2s.spi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class InMemoryNonceStoreTest {

    @Test
    void shouldRejectDuplicateWithinTtlAndAllowAfterExpiration() {
        AtomicReference<Instant> current = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        Clock mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return current.get();
            }
        };

        InMemoryNonceStore store = new InMemoryNonceStore(mutableClock);

        assertThat(store.putIfAbsent("svc-a:n1", Duration.ofSeconds(60))).isTrue();
        assertThat(store.putIfAbsent("svc-a:n1", Duration.ofSeconds(60))).isFalse();

        // Advance 30s -> still within TTL
        current.set(current.get().plusSeconds(30));
        assertThat(store.putIfAbsent("svc-a:n1", Duration.ofSeconds(60))).isFalse();

        // Advance another 31s -> expired
        current.set(current.get().plusSeconds(31));
        assertThat(store.putIfAbsent("svc-a:n1", Duration.ofSeconds(60))).isTrue();
    }
}
