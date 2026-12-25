package io.github.lijunbo66.s2s.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for S2S HTTP request signing and verification.
 */
@ConfigurationProperties(prefix = "s2s")
public class S2sProperties {

    private Headers headers = new Headers();
    private Client client = new Client();
    private Server server = new Server();

    public Headers getHeaders() {
        return headers;
    }

    public void setHeaders(Headers headers) {
        this.headers = headers;
    }

    public Client getClient() {
        return client;
    }

    public void setClient(Client client) {
        this.client = client;
    }

    public Server getServer() {
        return server;
    }

    public void setServer(Server server) {
        this.server = server;
    }

    public static class Headers {
        private String appId = "X-S2S-App-Id";
        private String timestamp = "X-S2S-Timestamp";
        private String nonce = "X-S2S-Nonce";
        private String signature = "X-S2S-Signature";

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(String timestamp) {
            this.timestamp = timestamp;
        }

        public String getNonce() {
            return nonce;
        }

        public void setNonce(String nonce) {
            this.nonce = nonce;
        }

        public String getSignature() {
            return signature;
        }

        public void setSignature(String signature) {
            this.signature = signature;
        }
    }

    public static class Client {
        /**
         * Identity of this service when calling downstream services.
         */
        private String appId;

        /**
         * Secret key of this service used to sign outgoing requests.
         */
        private String secretKey;

        /**
         * Default connect timeout for outgoing S2S requests.
         */
        private Duration defaultConnectTimeout = Duration.ofSeconds(3);

        /**
         * Default read timeout for outgoing S2S requests.
         */
        private Duration defaultReadTimeout = Duration.ofSeconds(10);

        /**
         * Downstream service definitions keyed by logical service name (matches @S2sClient value).
         */
        private Map<String, ServiceConfig> services = new LinkedHashMap<>();

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getSecretKey() {
            return secretKey;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }

        public Duration getDefaultConnectTimeout() {
            return defaultConnectTimeout;
        }

        public void setDefaultConnectTimeout(Duration defaultConnectTimeout) {
            this.defaultConnectTimeout = defaultConnectTimeout;
        }

        public Duration getDefaultReadTimeout() {
            return defaultReadTimeout;
        }

        public void setDefaultReadTimeout(Duration defaultReadTimeout) {
            this.defaultReadTimeout = defaultReadTimeout;
        }

        public Map<String, ServiceConfig> getServices() {
            return services;
        }

        public void setServices(Map<String, ServiceConfig> services) {
            this.services = services;
        }
    }

    public static class ServiceConfig {
        /**
         * Base URL of the downstream service (e.g. https://service-b.example.com).
         */
        private String baseUrl;

        /**
         * Optional per-service appId override; falls back to s2s.client.app-id when blank.
         */
        private String appId;

        /**
         * Optional per-service secretKey override; falls back to s2s.client.secret-key when blank.
         */
        private String secretKey;

        /**
         * Optional per-service connect timeout override.
         */
        private Duration connectTimeout;

        /**
         * Optional per-service read timeout override.
         */
        private Duration readTimeout;

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getSecretKey() {
            return secretKey;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }

        public Duration getConnectTimeout() {
            return connectTimeout;
        }

        public void setConnectTimeout(Duration connectTimeout) {
            this.connectTimeout = connectTimeout;
        }

        public Duration getReadTimeout() {
            return readTimeout;
        }

        public void setReadTimeout(Duration readTimeout) {
            this.readTimeout = readTimeout;
        }
    }

    public static class Server {
        /**
         * Enable server-side S2S signature verification filter.
         */
        private boolean enabled = false;

        /**
         * Ant-style URL path patterns protected by S2S verification.
         */
        private List<String> pathPatterns = new ArrayList<>(List.of("/internal/**"));

        /**
         * Maximum allowed clock skew between caller and server, in seconds.
         */
        private long timestampToleranceSeconds = 300;

        /**
         * Enable nonce-based replay protection within the timestamp window.
         */
        private boolean nonceCheckEnabled = true;

        /**
         * Order of the verification servlet filter.
         */
        private int filterOrder = -100;

        /**
         * Trusted caller apps and their valid secret keys (multiple keys supported for zero-downtime rotation).
         */
        private Map<String, List<String>> trustedApps = new LinkedHashMap<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public List<String> getPathPatterns() {
            return pathPatterns;
        }

        public void setPathPatterns(List<String> pathPatterns) {
            this.pathPatterns = pathPatterns;
        }

        public long getTimestampToleranceSeconds() {
            return timestampToleranceSeconds;
        }

        public void setTimestampToleranceSeconds(long timestampToleranceSeconds) {
            this.timestampToleranceSeconds = timestampToleranceSeconds;
        }

        public boolean isNonceCheckEnabled() {
            return nonceCheckEnabled;
        }

        public void setNonceCheckEnabled(boolean nonceCheckEnabled) {
            this.nonceCheckEnabled = nonceCheckEnabled;
        }

        public int getFilterOrder() {
            return filterOrder;
        }

        public void setFilterOrder(int filterOrder) {
            this.filterOrder = filterOrder;
        }

        public Map<String, List<String>> getTrustedApps() {
            return trustedApps;
        }

        public void setTrustedApps(Map<String, List<String>> trustedApps) {
            this.trustedApps = trustedApps;
        }
    }
}
