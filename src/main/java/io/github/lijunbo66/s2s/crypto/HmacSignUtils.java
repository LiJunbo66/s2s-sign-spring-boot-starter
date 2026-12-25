package io.github.lijunbo66.s2s.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Stateless HMAC-SHA256 signing and verification utility using standard JDK cryptography.
 */
public final class HmacSignUtils {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String SHA_256 = "SHA-256";
    private static final HexFormat HEX = HexFormat.of();

    private HmacSignUtils() {
    }

    /**
     * Canonicalizes a raw query string by sorting non-empty parameter pairs lexicographically.
     */
    public static String canonicalQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return "";
        }
        return Arrays.stream(rawQuery.split("&"))
                .filter(part -> !part.isEmpty())
                .sorted()
                .collect(Collectors.joining("&"));
    }

    /**
     * Computes lowercase hex SHA-256 digest of the given bytes (empty array if null).
     */
    public static String sha256Hex(byte[] body) {
        try {
            MessageDigest digest = MessageDigest.getInstance(SHA_256);
            byte[] hash = digest.digest(body == null ? new byte[0] : body);
            return HEX.formatHex(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Builds the canonical string to sign.
     *
     * <pre>
     * HTTP_METHOD + "\n"
     * + RAW_PATH + "\n"
     * + CANONICAL_QUERY + "\n"
     * + SHA256_HEX(BODY_BYTES) + "\n"
     * + APP_ID + "\n"
     * + TIMESTAMP + "\n"
     * + NONCE
     * </pre>
     */
    public static String buildStringToSign(
            String httpMethod,
            String rawPath,
            String rawQuery,
            byte[] body,
            String appId,
            String timestamp,
            String nonce) {
        String method = httpMethod == null ? "" : httpMethod.toUpperCase(Locale.ROOT);
        String path = rawPath == null ? "" : rawPath;
        String query = canonicalQuery(rawQuery);
        String bodyHash = sha256Hex(body);
        return method + "\n"
                + path + "\n"
                + query + "\n"
                + bodyHash + "\n"
                + (appId == null ? "" : appId) + "\n"
                + (timestamp == null ? "" : timestamp) + "\n"
                + (nonce == null ? "" : nonce);
    }

    /**
     * Computes lowercase hex HMAC-SHA256 signature.
     */
    public static String sign(
            String secretKey,
            String httpMethod,
            String rawPath,
            String rawQuery,
            byte[] body,
            String appId,
            String timestamp,
            String nonce) {
        String stringToSign = buildStringToSign(httpMethod, rawPath, rawQuery, body, appId, timestamp, nonce);
        return hmacSha256Hex(secretKey, stringToSign);
    }

    /**
     * Computes lowercase hex HMAC-SHA256 for an arbitrary message.
     */
    public static String hmacSha256Hex(String secretKey, String message) {
        if (secretKey == null || secretKey.isEmpty()) {
            throw new IllegalArgumentException("secretKey must not be null or empty");
        }
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            SecretKeySpec keySpec = new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
            mac.init(keySpec);
            byte[] rawHmac = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(rawHmac);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", e);
        }
    }

    /**
     * Verifies a signature in constant time to prevent timing side-channel attacks.
     */
    public static boolean verify(
            String secretKey,
            String httpMethod,
            String rawPath,
            String rawQuery,
            byte[] body,
            String appId,
            String timestamp,
            String nonce,
            String providedSignature) {
        if (secretKey == null || secretKey.isEmpty()
                || providedSignature == null || providedSignature.isEmpty()) {
            return false;
        }
        String expected = sign(secretKey, httpMethod, rawPath, rawQuery, body, appId, timestamp, nonce);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSignature.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }
}
