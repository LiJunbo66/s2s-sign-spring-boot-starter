package io.github.lijunbo66.s2s.client;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.context.annotation.Import;

/**
 * Enables component scanning for interfaces annotated with {@link S2sClient}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import(S2sClientRegistrar.class)
public @interface EnableS2sClients {

    /**
     * Alias for {@link #basePackages()}.
     */
    String[] value() default {};

    /**
     * Base packages to scan for {@link S2sClient} interfaces.
     * Defaults to the package of the annotated configuration class when empty.
     */
    String[] basePackages() default {};

    /**
     * Type-safe alternative to {@link #basePackages()}.
     */
    Class<?>[] basePackageClasses() default {};
}
