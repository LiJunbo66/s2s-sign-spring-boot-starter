package io.github.lijunbo66.s2s.client;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.AbstractBeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.ResourceLoaderAware;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;

/**
 * Scans packages configured via {@link EnableS2sClients} and registers {@link S2sClientFactoryBean}
 * definitions for each {@link S2sClient} interface.
 */
public class S2sClientRegistrar implements ImportBeanDefinitionRegistrar, ResourceLoaderAware, EnvironmentAware {

    private ResourceLoader resourceLoader;
    private Environment environment;

    @Override
    public void setResourceLoader(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void registerBeanDefinitions(AnnotationMetadata importingClassMetadata, BeanDefinitionRegistry registry) {
        Set<String> basePackages = resolveBasePackages(importingClassMetadata);

        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(
                false, environment) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
                AnnotationMetadata metadata = beanDefinition.getMetadata();
                return metadata.isIndependent() && metadata.isInterface();
            }
        };
        scanner.setResourceLoader(resourceLoader);
        scanner.addIncludeFilter(new AnnotationTypeFilter(S2sClient.class));

        for (String basePackage : basePackages) {
            for (BeanDefinition candidate : scanner.findCandidateComponents(basePackage)) {
                if (candidate instanceof AnnotatedBeanDefinition annotated) {
                    registerClient(annotated, registry);
                }
            }
        }
    }

    private void registerClient(AnnotatedBeanDefinition candidate, BeanDefinitionRegistry registry) {
        AnnotationMetadata metadata = candidate.getMetadata();
        Map<String, Object> attrs = metadata.getAnnotationAttributes(S2sClient.class.getName());
        if (attrs == null) {
            return;
        }
        String className = metadata.getClassName();
        String serviceName = (String) attrs.get("value");

        BeanDefinitionBuilder builder = BeanDefinitionBuilder.genericBeanDefinition(S2sClientFactoryBean.class);
        builder.addPropertyValue("interfaceClass", className);
        builder.addPropertyValue("serviceName", serviceName);
        builder.setAutowireMode(AbstractBeanDefinition.AUTOWIRE_BY_TYPE);

        AbstractBeanDefinition beanDefinition = builder.getBeanDefinition();
        beanDefinition.setPrimary(true);
        if (metadata.isAnnotated(org.springframework.context.annotation.Lazy.class.getName())) {
            beanDefinition.setLazyInit(true);
        }
        registry.registerBeanDefinition(className, beanDefinition);
    }

    private Set<String> resolveBasePackages(AnnotationMetadata metadata) {
        Map<String, Object> attrs = metadata.getAnnotationAttributes(EnableS2sClients.class.getName());
        Set<String> packages = new LinkedHashSet<>();
        if (attrs != null) {
            for (String pkg : (String[]) attrs.get("value")) {
                if (StringUtils.hasText(pkg)) {
                    packages.add(pkg);
                }
            }
            for (String pkg : (String[]) attrs.get("basePackages")) {
                if (StringUtils.hasText(pkg)) {
                    packages.add(pkg);
                }
            }
            for (Class<?> clazz : (Class<?>[]) attrs.get("basePackageClasses")) {
                packages.add(ClassUtils.getPackageName(clazz));
            }
        }
        if (packages.isEmpty()) {
            packages.add(ClassUtils.getPackageName(metadata.getClassName()));
        }
        return packages;
    }
}
