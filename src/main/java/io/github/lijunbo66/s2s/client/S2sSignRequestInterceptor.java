package io.github.lijunbo66.s2s.client;

import java.io.IOException;
import java.time.Clock;
import java.util.UUID;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.Assert;

import io.github.lijunbo66.s2s.config.S2sProperties;
import io.github.lijunbo66.s2s.crypto.HmacSignUtils;

/**
 * {@link ClientHttpRequestInterceptor} that computes an HMAC-SHA256 signature and attaches
 * the S2S authentication headers to every outgoing request.
 */
public class S2sSignRequestInterceptor implements ClientHttpRequestInterceptor {

    private final String appId;
    private final String secretKey;
    private final S2sProperties.Headers headers;
    private final Clock clock;

    public S2sSignRequestInterceptor(String appId, String secretKey, S2sProperties.Headers headers) {
        this(appId, secretKey, headers, Clock.systemUTC());
    }

    public S2sSignRequestInterceptor(String appId, String secretKey, S2sProperties.Headers headers, Clock clock) {
        Assert.hasText(appId, "s2s client appId must not be blank");
        Assert.hasText(secretKey, "s2s client secretKey must not be blank");
        Assert.notNull(headers, "headers must not be null");
        Assert.notNull(clock, "clock must not be null");
        this.appId = appId;
        this.secretKey = secretKey;
        this.headers = headers;
        this.clock = clock;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        String timestamp = String.valueOf(clock.millis());
        String nonce = UUID.randomUUID().toString();
        String signature = HmacSignUtils.sign(
                secretKey,
                request.getMethod().name(),
                request.getURI().getRawPath(),
                request.getURI().getRawQuery(),
                body,
                appId,
                timestamp,
                nonce);

        request.getHeaders().set(headers.getAppId(), appId);
        request.getHeaders().set(headers.getTimestamp(), timestamp);
        request.getHeaders().set(headers.getNonce(), nonce);
        request.getHeaders().set(headers.getSignature(), signature);

        return execution.execute(request, body);
    }
}
