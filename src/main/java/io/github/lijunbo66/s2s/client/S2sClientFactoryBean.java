package io.github.lijunbo66.s2s.client;

import java.time.Duration;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.env.Environment;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import io.github.lijunbo66.s2s.config.S2sProperties;

/**
 * {@link FactoryBean} that creates a Spring {@code @HttpExchange} proxy backed by a signed {@link RestClient}.
 */
public class S2sClientFactoryBean<T> implements FactoryBean<T>, ApplicationContextAware {

    private Class<T> interfaceClass;
    private String serviceName;
    private String url;
    private ApplicationContext applicationContext;

    public void setInterfaceClass(Class<T> interfaceClass) {
        this.interfaceClass = interfaceClass;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    @Override
    public T getObject() {
        S2sProperties properties = applicationContext.getBean(S2sProperties.class);
        Environment environment = applicationContext.getEnvironment();
        S2sProperties.Client clientProps = properties.getClient();
        S2sProperties.ServiceConfig serviceConfig = clientProps.getServices().get(serviceName);

        String resolvedBaseUrl = resolveBaseUrl(environment, serviceConfig);
        String resolvedAppId = resolveNonBlank(
                serviceConfig != null ? serviceConfig.getAppId() : null,
                clientProps.getAppId(),
                "Missing S2S client appId for service '" + serviceName + "' (set s2s.client.app-id)");
        String resolvedSecret = resolveNonBlank(
                serviceConfig != null ? serviceConfig.getSecretKey() : null,
                clientProps.getSecretKey(),
                "Missing S2S client secretKey for service '" + serviceName + "' (set s2s.client.secret-key)");

        Duration connectTimeout = (serviceConfig != null && serviceConfig.getConnectTimeout() != null)
                ? serviceConfig.getConnectTimeout()
                : clientProps.getDefaultConnectTimeout();
        Duration readTimeout = (serviceConfig != null && serviceConfig.getReadTimeout() != null)
                ? serviceConfig.getReadTimeout()
                : clientProps.getDefaultReadTimeout();

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        if (connectTimeout != null) {
            requestFactory.setConnectTimeout(connectTimeout);
        }
        if (readTimeout != null) {
            requestFactory.setReadTimeout(readTimeout);
        }

        ObjectProvider<RestClient.Builder> builderProvider =
                applicationContext.getBeanProvider(RestClient.Builder.class);
        RestClient.Builder builder = builderProvider.getIfAvailable(RestClient::builder).clone();

        RestClient restClient = builder
                .baseUrl(resolvedBaseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(new S2sSignRequestInterceptor(resolvedAppId, resolvedSecret, properties.getHeaders()))
                .build();

        HttpServiceProxyFactory proxyFactory = HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(restClient))
                .build();
        return proxyFactory.createClient(interfaceClass);
    }

    private String resolveBaseUrl(Environment environment, S2sProperties.ServiceConfig serviceConfig) {
        S2sClient annotation = interfaceClass.getAnnotation(S2sClient.class);
        String annotatedUrl = (annotation != null) ? annotation.url() : null;
        String candidate = StringUtils.hasText(url)
                ? url
                : (StringUtils.hasText(annotatedUrl)
                        ? annotatedUrl
                        : (serviceConfig != null ? serviceConfig.getBaseUrl() : null));
        if (!StringUtils.hasText(candidate)) {
            throw new IllegalStateException(
                    "Missing baseUrl for @S2sClient('" + serviceName
                            + "'). Configure s2s.client.services." + serviceName + ".base-url or @S2sClient(url=...).");
        }
        return environment.resolvePlaceholders(candidate);
    }

    private static String resolveNonBlank(String primary, String fallback, String errorMessage) {
        if (StringUtils.hasText(primary)) {
            return primary;
        }
        if (StringUtils.hasText(fallback)) {
            return fallback;
        }
        throw new IllegalStateException(errorMessage);
    }

    @Override
    public Class<?> getObjectType() {
        return interfaceClass;
    }

    @Override
    public boolean isSingleton() {
        return true;
    }
}
