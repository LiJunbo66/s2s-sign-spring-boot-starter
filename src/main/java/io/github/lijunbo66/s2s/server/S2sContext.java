package io.github.lijunbo66.s2s.server;

/**
 * Thread-local holder exposing the verified caller {@code appId} to downstream controllers and services.
 */
public final class S2sContext {

    private static final ThreadLocal<String> CALLER_APP_ID = new ThreadLocal<>();

    private S2sContext() {
    }

    public static void setCallerAppId(String appId) {
        CALLER_APP_ID.set(appId);
    }

    /**
     * Returns the verified caller {@code appId} for the current request, or {@code null} if not in an S2S request.
     */
    public static String getCallerAppId() {
        return CALLER_APP_ID.get();
    }

    public static void clear() {
        CALLER_APP_ID.remove();
    }
}
