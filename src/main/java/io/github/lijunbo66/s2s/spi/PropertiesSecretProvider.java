package io.github.lijunbo66.s2s.spi;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import io.github.lijunbo66.s2s.config.S2sProperties;

/**
 * Default {@link SecretProvider} backed by {@code s2s.server.trusted-apps}.
 */
public class PropertiesSecretProvider implements SecretProvider {

    private final S2sProperties properties;

    public PropertiesSecretProvider(S2sProperties properties) {
        this.properties = properties;
    }

    @Override
    public List<String> getSecrets(String appId) {
        if (appId == null || appId.isBlank()) {
            return Collections.emptyList();
        }
        Map<String, List<String>> trustedApps = properties.getServer().getTrustedApps();
        if (trustedApps == null) {
            return Collections.emptyList();
        }
        List<String> secrets = trustedApps.get(appId);
        return secrets == null ? Collections.emptyList() : secrets;
    }
}
