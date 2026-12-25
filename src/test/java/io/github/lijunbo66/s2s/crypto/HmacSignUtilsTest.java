package io.github.lijunbo66.s2s.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class HmacSignUtilsTest {

    @Test
    void canonicalQueryShouldSortParametersLexicographically() {
        assertThat(HmacSignUtils.canonicalQuery(null)).isEmpty();
        assertThat(HmacSignUtils.canonicalQuery("")).isEmpty();
        assertThat(HmacSignUtils.canonicalQuery("b=2&a=1&c=3")).isEqualTo("a=1&b=2&c=3");
        assertThat(HmacSignUtils.canonicalQuery("b=2&&a=1&")).isEqualTo("a=1&b=2");
    }

    @Test
    void signAndVerifyShouldSucceedForIdenticalRequestWithReorderedQuery() {
        byte[] body = "{\"orderId\":1001,\"name\":\"测试订单\"}".getBytes(StandardCharsets.UTF_8);
        String signature = HmacSignUtils.sign(
                "secret-a", "POST", "/internal/orders", "b=2&a=1", body, "service-a", "1735109000000", "nonce-1");

        boolean valid = HmacSignUtils.verify(
                "secret-a", "post", "/internal/orders", "a=1&b=2", body, "service-a", "1735109000000", "nonce-1",
                signature);
        assertThat(valid).isTrue();
    }

    @Test
    void verifyShouldFailWhenAnyComponentIsTampered() {
        byte[] body = "{\"amount\":100}".getBytes(StandardCharsets.UTF_8);
        String sig = HmacSignUtils.sign(
                "secret-a", "POST", "/internal/pay", "env=prod", body, "service-a", "1735109000000", "nonce-1");

        // Tampered body
        assertThat(HmacSignUtils.verify(
                "secret-a", "POST", "/internal/pay", "env=prod",
                "{\"amount\":999}".getBytes(StandardCharsets.UTF_8), "service-a", "1735109000000", "nonce-1", sig))
                .isFalse();

        // Tampered path
        assertThat(HmacSignUtils.verify(
                "secret-a", "POST", "/internal/refund", "env=prod", body, "service-a", "1735109000000", "nonce-1", sig))
                .isFalse();

        // Tampered query
        assertThat(HmacSignUtils.verify(
                "secret-a", "POST", "/internal/pay", "env=dev", body, "service-a", "1735109000000", "nonce-1", sig))
                .isFalse();

        // Wrong secret
        assertThat(HmacSignUtils.verify(
                "wrong-secret", "POST", "/internal/pay", "env=prod", body, "service-a", "1735109000000", "nonce-1", sig))
                .isFalse();
    }
}
