package io.github.lijunbo66.s2s.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

import io.github.lijunbo66.s2s.spi.NonceStore;
import io.github.lijunbo66.s2s.spi.RedisNonceStore;

/**
 * Optional Redis auto-configuration providing a distributed {@link NonceStore} when
 * {@link StringRedisTemplate} is present on the classpath and in the application context.
 */
@AutoConfiguration(after = RedisAutoConfiguration.class, before = S2sAutoConfiguration.class)
@ConditionalOnClass(StringRedisTemplate.class)
public class S2sRedisAutoConfiguration {

    @Bean
    @ConditionalOnBean(StringRedisTemplate.class)
    @ConditionalOnMissingBean(NonceStore.class)
    public NonceStore s2sRedisNonceStore(StringRedisTemplate redisTemplate) {
        return new RedisNonceStore(redisTemplate);
    }
}
