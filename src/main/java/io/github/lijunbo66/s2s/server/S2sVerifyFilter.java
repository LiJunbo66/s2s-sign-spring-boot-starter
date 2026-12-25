package io.github.lijunbo66.s2s.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import io.github.lijunbo66.s2s.config.S2sProperties;
import io.github.lijunbo66.s2s.crypto.HmacSignUtils;
import io.github.lijunbo66.s2s.spi.NonceStore;
import io.github.lijunbo66.s2s.spi.SecretProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Servlet filter that verifies incoming S2S HMAC-SHA256 signatures, timestamp freshness, and nonce uniqueness.
 */
public class S2sVerifyFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(S2sVerifyFilter.class);

    private final S2sProperties properties;
    private final SecretProvider secretProvider;
    private final NonceStore nonceStore;
    private final Clock clock;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public S2sVerifyFilter(S2sProperties properties, SecretProvider secretProvider, NonceStore nonceStore) {
        this(properties, secretProvider, nonceStore, Clock.systemUTC());
    }

    public S2sVerifyFilter(S2sProperties properties, SecretProvider secretProvider, NonceStore nonceStore, Clock clock) {
        this.properties = properties;
        this.secretProvider = secretProvider;
        this.nonceStore = nonceStore;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        List<String> patterns = properties.getServer().getPathPatterns();
        if (patterns == null || patterns.isEmpty()) {
            return true;
        }
        String path = extractPath(request);
        for (String pattern : patterns) {
            if (pathMatcher.match(pattern, path)) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        S2sProperties.Headers headerNames = properties.getHeaders();
        String appId = request.getHeader(headerNames.getAppId());
        String timestampHeader = request.getHeader(headerNames.getTimestamp());
        String nonce = request.getHeader(headerNames.getNonce());
        String signature = request.getHeader(headerNames.getSignature());

        if (!StringUtils.hasText(appId)
                || !StringUtils.hasText(timestampHeader)
                || !StringUtils.hasText(nonce)
                || !StringUtils.hasText(signature)) {
            reject(response, "Missing required S2S authentication headers");
            return;
        }

        long timestamp;
        try {
            timestamp = Long.parseLong(timestampHeader.trim());
        } catch (NumberFormatException e) {
            reject(response, "Invalid S2S timestamp header");
            return;
        }

        long toleranceSeconds = properties.getServer().getTimestampToleranceSeconds();
        long diffMillis = Math.abs(clock.millis() - timestamp);
        if (diffMillis > toleranceSeconds * 1000L) {
            log.warn("S2S request timestamp out of tolerance: appId={}, diffMs={}", appId, diffMillis);
            reject(response, "S2S request timestamp expired");
            return;
        }

        List<String> secrets = secretProvider.getSecrets(appId);
        if (secrets == null || secrets.isEmpty()) {
            log.warn("S2S request from untrusted appId={}", appId);
            reject(response, "Untrusted S2S caller");
            return;
        }

        CachedBodyHttpServletRequest wrappedRequest = new CachedBodyHttpServletRequest(request);
        boolean verified = false;
        for (String secret : secrets) {
            if (HmacSignUtils.verify(
                    secret,
                    wrappedRequest.getMethod(),
                    wrappedRequest.getRequestURI(),
                    wrappedRequest.getQueryString(),
                    wrappedRequest.getCachedBody(),
                    appId,
                    timestampHeader,
                    nonce,
                    signature)) {
                verified = true;
                break;
            }
        }

        if (!verified) {
            log.warn("S2S signature verification failed: appId={}, method={}, uri={}",
                    appId, wrappedRequest.getMethod(), wrappedRequest.getRequestURI());
            reject(response, "Invalid S2S signature");
            return;
        }

        // Check nonce AFTER signature verification so unauthenticated requests cannot pollute NonceStore
        if (properties.getServer().isNonceCheckEnabled()) {
            Duration ttl = Duration.ofSeconds(Math.max(toleranceSeconds, 1));
            String nonceKey = appId + ":" + nonce;
            if (!nonceStore.putIfAbsent(nonceKey, ttl)) {
                log.warn("S2S replay detected: appId={}, nonce={}", appId, nonce);
                reject(response, "Replayed S2S request");
                return;
            }
        }

        S2sContext.setCallerAppId(appId);
        try {
            filterChain.doFilter(wrappedRequest, response);
        } finally {
            S2sContext.clear();
        }
    }

    private String extractPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (StringUtils.hasText(contextPath) && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private void reject(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"code\":401,\"message\":\"" + message + "\"}");
    }
}
