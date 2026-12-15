package com.niteshkumar.tvremote.direct;

import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/**
 * Plain-words mirror (ADB) failure diagnosis (v2.1.0).
 * Pure Java, desktop-tested.
 *
 * <p>8 Nov 2026: mirror still failed on 2.0.9, whose fix was
 * resolve-by-name — so the address was not the cause. The
 * session reported only "Can't reach the TV", which hides
 * whether the TV refused the connection (nothing listening
 * on port 5555 — network ADB never enabled), timed out, or
 * is unreachable (wrong network). This class classifies the
 * real failure from the exception chain and words it with
 * what was tried (TV name, address, port) and what to check
 * on the TV.</p>
 */
public final class MirrorDiagnosis {
    private MirrorDiagnosis() {
    }

    public enum FailureKind {
        /** Nothing listens on the port (connection refused). */
        REFUSED,
        /** The TV took too long to answer. */
        TIMEOUT,
        /** No route to the address (wrong network / VPN). */
        UNREACHABLE,
        /** The address itself could not be resolved. */
        UNKNOWN_HOST,
        /** The TV has not allowed this phone (ADB auth). */
        AUTH,
        /** Anything else. */
        UNKNOWN
    }

    /** Classifies a connect failure by walking the cause
     * chain (AdbClient wraps the raw socket failure, so the
     * telling exception is the cause, not the top message).
     *
     * <p>v2.1.3: a socket close/reset during the ADB
     * handshake is an AUTH failure, not UNKNOWN. The port
     * check proves the TV is listening, so the TV closed
     * the connection mid-handshake — that is what adbd does
     * when this phone's key was never allowed (or was
     * denied and never asked again). The AUTH text already
     * carries the fix (tap Allow; else Revoke USB debugging
     * authorisations, then Retry). A bare socket close with
     * no handshake marker is still UNKNOWN.</p> */
    public static FailureKind classify(Throwable e) {
        if (isHandshakeSocketClose(e)) {
            return FailureKind.AUTH;
        }
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof AdbClient.NotAuthorisedException) {
                return FailureKind.AUTH;
            }
            if (t instanceof SocketTimeoutException) {
                return FailureKind.TIMEOUT;
            }
            if (t instanceof NoRouteToHostException) {
                return FailureKind.UNREACHABLE;
            }
            if (t instanceof UnknownHostException) {
                return FailureKind.UNKNOWN_HOST;
            }
            if (t instanceof ConnectException) {
                String m = t.getMessage() == null ? "" : t.getMessage().toLowerCase();
                if (m.contains("refused")) {
                    return FailureKind.REFUSED;
                }
                if (m.contains("timed out") || m.contains("timeout")) {
                    return FailureKind.TIMEOUT;
                }
                if (m.contains("unreachable") || m.contains("no route")) {
                    return FailureKind.UNREACHABLE;
                }
                return FailureKind.UNKNOWN;
            }
        }
        String m = e == null || e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        if (m.contains("refused")) {
            return FailureKind.REFUSED;
        }
        if (m.contains("timed out") || m.contains("timeout")) {
            return FailureKind.TIMEOUT;
        }
        if (m.contains("unreachable") || m.contains("no route")) {
            return FailureKind.UNREACHABLE;
        }
        return FailureKind.UNKNOWN;
    }

    /** True when the whole cause chain says the ADB
     * handshake itself died on a socket close/reset:
     * the chain carries the "adb handshake failed" marker
     * AdbClient.handshake() wraps failures in, together
     * with "socket closed" or "connection reset". */
    private static boolean isHandshakeSocketClose(Throwable e) {
        StringBuilder all = new StringBuilder();
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t.getMessage() != null) {
                all.append(t.getMessage().toLowerCase()).append(' ');
            }
        }
        String m = all.toString();
        return m.contains("adb handshake failed")
                && (m.contains("socket closed") || m.contains("connection reset"));
    }

    /** What the mirror is trying right now, in plain words. */
    public static String tryingText(String tvName, String ip, int port) {
        return "Mirror: trying " + displayName(tvName, ip) + " at " + ip
                + ", port " + port + "\u2026";
    }

    /** The connect failure, in plain words: what was tried
     * (TV name, address, port) and what to check. The port
     * matters: a refusal means nothing on the TV listens for
     * mirror connections, which is a TV setting, not Wi-Fi.
     * {@code remoteSessionLive} is true when the Remote v2
     * session is live to the same TV — then a timeout cannot
     * be "check the TV is on and on the same Wi-Fi": the
     * remote proves both. It means the TV is not answering
     * on port 5555, i.e. its ADB debugging is off. */
    public static String connectFailureText(String tvName, String ip, int port,
                                            FailureKind kind) {
        return connectFailureText(tvName, ip, port, kind, false);
    }

    public static String connectFailureText(String tvName, String ip, int port,
                                            FailureKind kind, boolean remoteSessionLive) {
        String tried = "Tried " + displayName(tvName, ip) + " at " + ip
                + ", port " + port + " \u2014 ";
        switch (kind) {
            case REFUSED:
                return tried + "the TV refused the connection: nothing on the TV "
                        + "is listening for mirror connections. On the TV, turn on "
                        + "USB debugging (Settings \u2192 Device Preferences \u2192 "
                        + "About \u2192 tap Build 7 times, then Developer options "
                        + "\u2192 USB debugging). If it still refuses, the TV needs "
                        + "one-time setup from a computer: connect it by USB and "
                        + "run \u2018adb tcpip 5555\u2019. Then tap Retry.";
            case TIMEOUT:
                if (remoteSessionLive) {
                    return tried + "the TV took too long to answer on port 5555 — "
                            + "but the TV is on and on the same Wi-Fi: the remote "
                            + "is live to it right now. So the TV is simply not "
                            + "answering on port 5555, which means its ADB debugging "
                            + "is off. On the TV: Settings \u2192 Device Preferences "
                            + "\u2192 About \u2192 tap Build 7 times, then back \u2192 "
                            + "Developer options \u2192 USB debugging ON. Then tap Retry.";
                }
                return tried + "the TV took too long to answer. Check the TV is on "
                        + "and on the same Wi-Fi as the phone, then tap Retry.";
            case UNREACHABLE:
                return tried + "the phone cannot reach that address. Check the phone "
                        + "is on the home Wi-Fi (not mobile data, and VPN off) and "
                        + "the TV is on, then tap Retry.";
            case UNKNOWN_HOST:
                return tried + "that address could not be found. The TV's address "
                        + "may have changed \u2014 tap Retry to find it again by name.";
            case AUTH:
                return tried + "the TV did not allow this phone yet. Tap Allow on "
                        + "the \u2018Allow USB debugging?\u2019 prompt on the TV, "
                        + "then tap Retry. If the TV never asked, on the TV go to "
                        + "Developer options \u2192 Revoke USB debugging "
                        + "authorisations, then tap Retry \u2014 the TV will ask again.";
            case UNKNOWN:
            default:
                return tried + "the TV did not answer. Check the TV is on and on "
                        + "the same Wi-Fi, then tap Retry.";
        }
    }

    /** The name lookup itself failed: the action runs with the
     * saved address instead, and the user is told so. */
    public static String resolutionFallbackText(String tvName, String savedIp) {
        return "Could not find " + displayName(tvName, savedIp) + " on the Wi-Fi "
                + "\u2014 trying the last address " + savedIp + " instead\u2026";
    }

    private static String displayName(String tvName, String fallback) {
        return tvName == null || tvName.isEmpty() ? fallback : tvName;
    }

    /** Builds the IOException text AdbClient.connect wraps a
     * raw socket failure in, so tests can feed realistic
     * failures to {@link #classify(Throwable)} without a
     * socket. */
    static IOException wrappedConnectFailure(Throwable cause) {
        return new IOException("Can't reach the TV — check the TV is on.", cause);
    }
}
