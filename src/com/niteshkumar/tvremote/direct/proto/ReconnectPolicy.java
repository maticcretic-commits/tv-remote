package com.niteshkumar.tvremote.direct.proto;

/**
 * Auto-reconnect policy for an established command connection that
 * drops unexpectedly (v1.4.0, "paired forever"): retry with backoff,
 * using the stored pinned identity, WITHOUT any re-pairing. Pure
 * policy, no Android classes, so the desktop tests can check it.
 * RemoteClient and MainActivity both go through this class.
 */
public final class ReconnectPolicy {

    private ReconnectPolicy() {
    }

    public static final int MAX_ATTEMPTS = 3;

    private static final long[] DELAYS_MS = {2000L, 5000L, 10000L};

    /** Backoff before reconnect attempt {@code attempt} (0-based). */
    public static long delayFor(int attempt) {
        if (attempt < 0) {
            return DELAYS_MS[0];
        }
        if (attempt >= DELAYS_MS.length) {
            return DELAYS_MS[DELAYS_MS.length - 1];
        }
        return DELAYS_MS[attempt];
    }
}
