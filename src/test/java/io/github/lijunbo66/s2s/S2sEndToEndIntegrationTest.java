package io.github.lijunbo66.s2s;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import io.github.lijunbo66.s2s.client.EnableS2sClients;
import io.github.lijunbo66.s2s.client.S2sClient;
import io.github.lijunbo66.s2s.crypto.HmacSignUtils;
import io.github.lijunbo66.s2s.server.S2sContext;

@SpringBootTest(
        classes = S2sEndToEndIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "s2s.client.app-id=service-a",
                "s2s.client.secret-key=secret-new-key",
                "s2s.client.services.self-old-key.app-id=service-a",
                "s2s.client.services.self-old-key.secret-key=secret-old-key",
                "s2s.server.enabled=true",
                "s2s.server.path-patterns[0]=/internal/**",
                "s2s.server.timestamp-tolerance-seconds=300",
                "s2s.server.trusted-apps.service-a[0]=secret-new-key",
                "s2s.server.trusted-apps.service-a[1]=secret-old-key"
        }
)
class S2sEndToEndIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rawRestTemplate;

    @Lazy
    @Autowired
    private TestInternalClient signedClient;

    @Lazy
    @Autowired
    private TestOldKeyInternalClient oldKeySignedClient;

    @Test
    void signedGetAndPostShouldPassAndExposeCallerContext() {
        Map<String, Object> getResp = signedClient.ping("hello", 42);
        assertThat(getResp)
                .containsEntry("caller", "service-a")
                .containsEntry("msg", "hello")
                .containsEntry("num", 42);

        EchoResponse postResp = signedClient.echo(new EchoRequest("order-99", 199));
        assertThat(postResp.caller()).isEqualTo("service-a");
        assertThat(postResp.orderId()).isEqualTo("order-99");
        assertThat(postResp.amount()).isEqualTo(199);
    }

    @Test
    void keyRotationShouldAcceptBothNewAndOldSecrets() {
        EchoResponse resp = oldKeySignedClient.echo(new EchoRequest("rotated-1", 88));
        assertThat(resp.caller()).isEqualTo("service-a");
        assertThat(resp.orderId()).isEqualTo("rotated-1");
    }

    @Test
    void publicPathShouldNotBeBlockedByS2sFilter() {
        ResponseEntity<String> resp = rawRestTemplate.getForEntity("http://localhost:" + port + "/api/public", String.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isEqualTo("public-ok");
    }

    @Test
    void unsignedRequestToProtectedPathShouldReturn401() {
        ResponseEntity<String> resp = rawRestTemplate.getForEntity(
                "http://localhost:" + port + "/internal/ping?msg=hi&num=1", String.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void tamperedBodyShouldReturn401() {
        String originalBody = "{\"orderId\":\"o1\",\"amount\":100}";
        String tamperedBody = "{\"orderId\":\"o1\",\"amount\":99999}";
        String ts = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString();
        String sig = HmacSignUtils.sign(
                "secret-new-key", "POST", "/internal/echo", null,
                originalBody.getBytes(StandardCharsets.UTF_8), "service-a", ts, nonce);

        HttpHeaders headers = buildHeaders("service-a", ts, nonce, sig);
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> resp = rawRestTemplate.exchange(
                "http://localhost:" + port + "/internal/echo",
                HttpMethod.POST,
                new HttpEntity<>(tamperedBody, headers),
                String.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void expiredTimestampShouldReturn401() {
        String expiredTs = String.valueOf(System.currentTimeMillis() - 10 * 60 * 1000L);
        String nonce = UUID.randomUUID().toString();
        String sig = HmacSignUtils.sign(
                "secret-new-key", "GET", "/internal/ping", "msg=hi&num=1",
                new byte[0], "service-a", expiredTs, nonce);

        HttpHeaders headers = buildHeaders("service-a", expiredTs, nonce, sig);
        ResponseEntity<String> resp = rawRestTemplate.exchange(
                "http://localhost:" + port + "/internal/ping?msg=hi&num=1",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void replayedNonceShouldReturn401OnSecondAttempt() {
        String ts = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString();
        String sig = HmacSignUtils.sign(
                "secret-new-key", "GET", "/internal/ping", "msg=once&num=7",
                new byte[0], "service-a", ts, nonce);

        HttpHeaders headers = buildHeaders("service-a", ts, nonce, sig);
        HttpEntity<Void> entity = new HttpEntity<>(headers);
        String url = "http://localhost:" + port + "/internal/ping?msg=once&num=7";

        ResponseEntity<String> first = rawRestTemplate.exchange(url, HttpMethod.GET, entity, String.class);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> second = rawRestTemplate.exchange(url, HttpMethod.GET, entity, String.class);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static HttpHeaders buildHeaders(String appId, String ts, String nonce, String sig) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-S2S-App-Id", appId);
        headers.set("X-S2S-Timestamp", ts);
        headers.set("X-S2S-Nonce", nonce);
        headers.set("X-S2S-Signature", sig);
        return headers;
    }

    public record EchoRequest(String orderId, int amount) {
    }

    public record EchoResponse(String caller, String orderId, int amount) {
    }

    @Lazy
    @S2sClient(value = "self", url = "http://localhost:${local.server.port}")
    @HttpExchange("/internal")
    public interface TestInternalClient {
        @GetExchange("/ping")
        Map<String, Object> ping(@RequestParam("msg") String msg, @RequestParam("num") int num);

        @PostExchange("/echo")
        EchoResponse echo(@RequestBody EchoRequest req);
    }

    @Lazy
    @S2sClient(value = "self-old-key", url = "http://localhost:${local.server.port}")
    @HttpExchange("/internal")
    public interface TestOldKeyInternalClient {
        @PostExchange("/echo")
        EchoResponse echo(@RequestBody EchoRequest req);
    }

    @SpringBootApplication(exclude = RedisAutoConfiguration.class)
    @EnableS2sClients(basePackageClasses = S2sEndToEndIntegrationTest.class)
    static class TestApp {

        @RestController
        static class TestController {

            @GetMapping("/api/public")
            public String publicEndpoint() {
                return "public-ok";
            }

            @GetMapping("/internal/ping")
            public Map<String, Object> ping(@RequestParam("msg") String msg, @RequestParam("num") int num) {
                return Map.of(
                        "caller", String.valueOf(S2sContext.getCallerAppId()),
                        "msg", msg,
                        "num", num);
            }

            @PostMapping("/internal/echo")
            public EchoResponse echo(@RequestBody EchoRequest req) {
                return new EchoResponse(S2sContext.getCallerAppId(), req.orderId(), req.amount());
            }
        }
    }
}
