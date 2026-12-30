package io.github.lijunbo66.s2s.spi;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class RedisNonceStoreTest {

    @Test
    @SuppressWarnings("unchecked")
    void shouldDelegateSetIfAbsentWithPrefixAndTtl() {
        Set<String> seenKeys = new HashSet<>();
        AtomicReference<Duration> recordedTtl = new AtomicReference<>();

        ValueOperations<String, String> stubValueOps = (ValueOperations<String, String>) Proxy.newProxyInstance(
                ValueOperations.class.getClassLoader(),
                new Class<?>[]{ValueOperations.class},
                (proxy, method, args) -> {
                    if ("setIfAbsent".equals(method.getName()) && args.length == 3) {
                        String key = (String) args[0];
                        recordedTtl.set((Duration) args[2]);
                        return seenKeys.add(key);
                    }
                    throw new UnsupportedOperationException("Unexpected call: " + method.getName());
                });

        StringRedisTemplate stubTemplate = new StringRedisTemplate() {
            @Override
            public ValueOperations<String, String> opsForValue() {
                return stubValueOps;
            }
        };

        Duration ttl = Duration.ofSeconds(300);
        RedisNonceStore store = new RedisNonceStore(stubTemplate);

        assertThat(store.putIfAbsent("service-a:n1", ttl)).isTrue();
        assertThat(store.putIfAbsent("service-a:n1", ttl)).isFalse();
        assertThat(seenKeys).containsExactly("s2s:nonce:service-a:n1");
        assertThat(recordedTtl.get()).isEqualTo(ttl);
    }
}
