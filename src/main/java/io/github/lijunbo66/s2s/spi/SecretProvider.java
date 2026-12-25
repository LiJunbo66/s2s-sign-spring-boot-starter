package io.github.lijunbo66.s2s.spi;

import java.util.List;

/**
 * SPI for resolving valid secret keys for an incoming caller appId.
 * Returning multiple keys enables zero-downtime key rotation.
 */
@FunctionalInterface
public interface SecretProvider {

    /**
     * Returns all currently valid secrets for the given caller appId,
     * or an empty list if the appId is unknown or untrusted.
     */
    List<String> getSecrets(String appId);
}
