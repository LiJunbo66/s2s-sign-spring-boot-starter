package io.github.lijunbo66.s2s.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

import io.github.lijunbo66.s2s.spi.InMemoryNonceStore;
import io.github.lijunbo66.s2s.spi.NonceStore;
import io.github.lijunbo66.s2s.spi.RedisNonceStore;

class S2sAutoConfigurationOrderTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    S2sAutoConfiguration.class,
                    S2sRedisAutoConfiguration.class,
                    RedisAutoConfiguration.class));

    @Test
    void shouldUseRedisNonceStoreWhenStringRedisTemplateIsAutoConfiguredBySpringBoot() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(StringRedisTemplate.class);
            assertThat(context).hasSingleBean(NonceStore.class);
            assertThat(context.getBean(NonceStore.class)).isInstanceOf(RedisNonceStore.class);
        });
    }

    @Test
    void shouldFallbackToInMemoryNonceStoreWhenRedisIsAbsentFromClasspath() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        S2sAutoConfiguration.class,
                        S2sRedisAutoConfiguration.class))
                .withClassLoader(new FilteredClassLoader(StringRedisTemplate.class))
                .run(context -> {
                    assertThat(context).hasSingleBean(NonceStore.class);
                    assertThat(context.getBean(NonceStore.class)).isInstanceOf(InMemoryNonceStore.class);
                });
    }

    @Test
    void shouldFallbackToInMemoryNonceStoreWhenNoStringRedisTemplateBeanExists() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        S2sAutoConfiguration.class,
                        S2sRedisAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(StringRedisTemplate.class);
                    assertThat(context).hasSingleBean(NonceStore.class);
                    assertThat(context.getBean(NonceStore.class)).isInstanceOf(InMemoryNonceStore.class);
                });
    }

    @Test
    void shouldPreferCustomUserNonceStoreOverAutoConfiguredRedisNonceStore() {
        contextRunner
                .withUserConfiguration(CustomNonceStoreConfig.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(StringRedisTemplate.class);
                    assertThat(context).hasSingleBean(NonceStore.class);
                    assertThat(context.getBean(NonceStore.class)).isInstanceOf(CustomNonceStore.class);
                });
    }

    static class CustomNonceStore implements NonceStore {
        @Override
        public boolean putIfAbsent(String key, java.time.Duration ttl) {
            return true;
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomNonceStoreConfig {
        @Bean
        NonceStore customNonceStore() {
            return new CustomNonceStore();
        }
    }
}
