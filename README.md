# s2s-sign-spring-boot-starter

[![CI](https://github.com/LiJunbo66/s2s-sign-spring-boot-starter/actions/workflows/ci.yml/badge.svg)](https://github.com/LiJunbo66/s2s-sign-spring-boot-starter/actions/workflows/ci.yml)
[![JitPack](https://jitpack.io/v/LiJunbo66/s2s-sign-spring-boot-starter.svg)](https://jitpack.io/#LiJunbo66/s2s-sign-spring-boot-starter)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

Lightweight **Spring Boot 3** native starter for **Service-to-Service (S2S) HTTP HMAC-SHA256 request signing & verification**, built directly on Spring's `@HttpExchange`, `RestClient`, and `OncePerRequestFilter` — **no OpenFeign, no Retrofit2, no heavy RPC framework required**.

## Features

- **100% Spring Boot 3 Native**: Declarative HTTP clients via `@HttpExchange` + `RestClient`, automatic scanning via `@EnableS2sClients` & `@S2sClient`.
- **HMAC-SHA256 Request Signing**: Verifies caller identity and prevents tampering across HTTP method, path, query string, and request body while keeping JSON payloads readable.
- **Replay Attack Protection**: Enforces timestamp tolerance windows plus nonce deduplication (`RedisNonceStore` automatically enabled when `StringRedisTemplate` is present; falls back to `InMemoryNonceStore`).
- **Zero-Downtime Key Rotation**: Each trusted `appId` supports multiple valid secrets simultaneously.
- **Extensible SPIs**: Replace `SecretProvider` (e.g., load from DB / Nacos / Vault) or `NonceStore` simply by declaring your own Spring `@Bean`.

---

## Quick Start

### 1. Add Dependency (via JitPack)

```xml
<repositories>
    <repository>
        <id>central</id>
        <url>https://repo.maven.apache.org/maven2</url>
    </repository>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
        <snapshots>
            <enabled>false</enabled>
        </snapshots>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>com.github.LiJunbo66</groupId>
        <artifactId>s2s-sign-spring-boot-starter</artifactId>
        <version>v0.1.1</version>
    </dependency>
</dependencies>
```

> **Tip**: If your `~/.m2/settings.xml` uses `<mirrorOf>*</mirrorOf>` or `<mirrorOf>external:*</mirrorOf>`, change it to `<mirrorOf>*,!jitpack.io</mirrorOf>` (or `external:*,!jitpack.io`) so Maven does not redirect JitPack requests.

### 2. Configure `application.yml`

```yaml
s2s:
  # Outgoing calls (Caller side)
  client:
    app-id: service-a
    secret-key: ${S2S_SECRET_A}
    services:
      service-b:
        base-url: https://service-b.example.com
        connect-timeout: 3s
        read-timeout: 10s

  # Incoming calls (Server side)
  server:
    enabled: true
    path-patterns:
      - /internal/**
    timestamp-tolerance-seconds: 300
    trusted-apps:
      service-a:
        - ${S2S_SECRET_A}          # current key
        - ${S2S_SECRET_A_PREVIOUS} # optional previous key during rotation
```

### 3. Declare & Call an S2S Client (Caller Side)

Enable scanning on your Spring Boot application class:

```java
@SpringBootApplication
@EnableS2sClients
public class ServiceAApplication {
    public static void main(String[] args) {
        SpringApplication.run(ServiceAApplication.class, args);
    }
}
```

Declare an `@HttpExchange` interface annotated with `@S2sClient`:

```java
@S2sClient("service-b")
@HttpExchange("/internal/orders")
public interface OrderInternalClient {

    @PostExchange("/sync")
    SyncResult syncOrder(@RequestBody SyncOrderReq req);
}
```

Inject and call it like a normal Spring Bean — signing headers are attached automatically.

### 4. Protect Endpoints (Server Side)

Any endpoint matching `s2s.server.path-patterns` (default `/internal/**`) is automatically verified. Access the verified caller identity via `S2sContext`:

```java
@RestController
@RequestMapping("/internal/orders")
public class OrderInternalController {

    @PostMapping("/sync")
    public SyncResult syncOrder(@RequestBody SyncOrderReq req) {
        String callerAppId = S2sContext.getCallerAppId(); // e.g. "service-a"
        // business logic...
    }
}
```

---

## Signing Protocol (Cross-Language Compatible)

Any language (Go, Python, Node.js, etc.) can interoperate by following this protocol:

### HTTP Headers

| Header | Description |
| :--- | :--- |
| `X-S2S-App-Id` | Caller service identifier |
| `X-S2S-Timestamp` | Current UTC epoch timestamp in milliseconds |
| `X-S2S-Nonce` | Unique random string per request (e.g. UUID) |
| `X-S2S-Signature` | Lowercase hex `HMAC-SHA256(secretKey, stringToSign)` |

### Canonical `stringToSign`

```text
HTTP_METHOD + "\n"
+ RAW_PATH + "\n"
+ CANONICAL_QUERY + "\n"
+ SHA256_HEX(BODY_BYTES) + "\n"
+ APP_ID + "\n"
+ TIMESTAMP + "\n"
+ NONCE
```

- `HTTP_METHOD`: Uppercase (`GET`, `POST`, `PUT`, `DELETE`, ...).
- `RAW_PATH`: Raw URI path (e.g. `/internal/orders/sync`).
- `CANONICAL_QUERY`: Non-empty `key=value` pairs split by `&`, sorted lexicographically, joined by `&` (empty string if no query parameters).
- `SHA256_HEX(BODY_BYTES)`: Lowercase hex SHA-256 of the raw request body bytes (for empty body, SHA-256 of `new byte[0]`).

---

## Extension SPIs

### Custom `SecretProvider`

Load secrets dynamically from a database, Nacos, Consul, or Vault:

```java
@Bean
public SecretProvider customSecretProvider(SecretRepository repo) {
    return appId -> repo.findActiveSecrets(appId);
}
```

### Custom `NonceStore`

If `spring-boot-starter-data-redis` and a `StringRedisTemplate` bean are present, `RedisNonceStore` is auto-configured automatically. You can also register your own `NonceStore` bean to override it.

---

## Requirements

- Java 17+
- Spring Boot 3.2+ (tested with Spring Boot 3.4.5)

## License

[Apache License 2.0](LICENSE)
