package io.github.lijunbo66.s2s.client;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a Spring {@code @HttpExchange} interface as an S2S signed HTTP client.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface S2sClient {

    /**
     * Logical downstream service name matching a key under {@code s2s.client.services.<name>}.
     */
    String value();

    /**
     * Optional base URL override (supports Spring placeholders like {@code ${...}}).
     * When empty, {@code s2s.client.services.<value>.base-url} is used.
     */
    String url() default "";
}
