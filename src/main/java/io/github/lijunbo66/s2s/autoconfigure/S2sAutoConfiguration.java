package io.github.lijunbo66.s2s.autoconfigure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

import io.github.lijunbo66.s2s.config.S2sProperties;
import io.github.lijunbo66.s2s.server.S2sVerifyFilter;
import io.github.lijunbo66.s2s.spi.InMemoryNonceStore;
import io.github.lijunbo66.s2s.spi.NonceStore;
import io.github.lijunbo66.s2s.spi.PropertiesSecretProvider;
import io.github.lijunbo66.s2s.spi.SecretProvider;

/**
 * Spring Boot 3 auto-configuration for S2S HTTP request signing and verification.
 */
@AutoConfiguration
@EnableConfigurationProperties(S2sProperties.class)
public class S2sAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(S2sAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean
    public SecretProvider s2sSecretProvider(S2sProperties properties) {
        return new PropertiesSecretProvider(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public NonceStore s2sNonceStore() {
        log.info("Initializing InMemoryNonceStore for S2S replay protection. "
                + "Provide StringRedisTemplate or a custom NonceStore bean for multi-instance deployments.");
        return new InMemoryNonceStore();
    }

    @Bean
    @ConditionalOnProperty(prefix = "s2s.server", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean(name = "s2sVerifyFilterRegistration")
    public FilterRegistrationBean<S2sVerifyFilter> s2sVerifyFilterRegistration(
            S2sProperties properties,
            SecretProvider secretProvider,
            NonceStore nonceStore) {
        FilterRegistrationBean<S2sVerifyFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new S2sVerifyFilter(properties, secretProvider, nonceStore));
        registration.addUrlPatterns("/*");
        registration.setOrder(properties.getServer().getFilterOrder());
        registration.setName("s2sVerifyFilter");
        return registration;
    }
}
