package com.niteshkumar.tvremote.direct;

import java.util.ArrayList;
import java.util.List;

/**
 * Route-aware network diagnosis (v1.6.0, S10). Pure Java, no
 * Android classes, so it is desktop-tested. The Android layer
 * supplies the phone's addresses (LinkProperties, with real
 * prefix lengths) and an optional bounded TCP test result; this
 * class only owns the comparison and the plain-words verdict.
 *
 * <p>Comparison uses each address's ACTUAL prefix length, never an
 * assumed /24. A prefix difference alone is a diagnosis, never a
 * hard block: different subnets can still route, so the verdict
 * says "different address range" / "no direct local route found",
 * not "cannot connect", unless the connection test also failed.
 * "::" is an IPv6 unspecified address, not a phone LAN address:
 * it is ignored and reported as "no local address found", never
 * shown as if it were the phone's address. The missing suffix of
 * a partial address (e.g. "10.8…") is never invented.</p>
 *
 * <p>Permissions: INTERNET + ACCESS_NETWORK_STATE only. No SSID /
 * BSSID reads, no location permission.</p>
 */
public final class NetworkDiagnosis {

    /** One phone-side IPv4 address with its real prefix length. */
    public static final class PhoneAddress {
        public final String address;
        public final int prefixLength;
        public final String transport;

        public PhoneAddress(String address, int prefixLength, String transport) {
            this.address = address == null ? "" : address;
            this.prefixLength = prefixLength;
            this.transport = transport == null ? "" : transport;
        }
    }

    public enum Verdict {
        SAME_NETWORK,
        DIFFERENT_RANGE,
        NO_DIRECT_ROUTE,
        NO_ADDRESS
    }

    public static final class Result {
        public final Verdict verdict;
        /** Phone address(es) to show, or "" when none is usable. */
        public final String phoneShown;
        public final String tvShown;
        public final Boolean tcpReachable;
        public final String plainText;

        Result(Verdict verdict, String phoneShown, String tvShown,
               Boolean tcpReachable, String plainText) {
            this.verdict = verdict;
            this.phoneShown = phoneShown;
            this.tvShown = tvShown;
            this.tcpReachable = tcpReachable;
            this.plainText = plainText;
        }
    }

    private NetworkDiagnosis() {
    }

    /** Parses a dotted IPv4 address to 4 octets, or null. */
    static int[] parseIpv4(String address) {
        if (address == null) {
            return null;
        }
        String[] parts = address.trim().split("\\.", -1);
        if (parts.length != 4) {
            return null;
        }
        int[] out = new int[4];
        for (int i = 0; i < 4; i++) {
            if (parts[i].isEmpty()) {
                return null;
            }
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                return null;
            }
            if (out[i] < 0 || out[i] > 255) {
                return null;
            }
        }
        return out;
    }

    private static long toLong(int[] octets) {
        return ((long) octets[0] << 24) | ((long) octets[1] << 16)
                | ((long) octets[2] << 8) | (long) octets[3];
    }

    /** True when the phone address and TV address share a network
     * under the phone address's own prefix length. Public for the
     * desktop tests; the diagnosis entry point is {@link #diagnose}. */
    public static boolean sameNetwork(String phoneIp, int prefixLength, String tvIp) {
        int[] phone = parseIpv4(phoneIp);
        int[] tv = parseIpv4(tvIp);
        if (phone == null || tv == null || prefixLength <= 0 || prefixLength > 32) {
            return false;
        }
        long mask = prefixLength == 32 ? 0xFFFFFFFFL : (~0L << (32 - prefixLength)) & 0xFFFFFFFFL;
        return (toLong(phone) & mask) == (toLong(tv) & mask);
    }

    public static Result diagnose(List<PhoneAddress> phoneAddresses, String tvIp, int tvPort,
                                  Boolean tcpReachable) {
        String tvShown = (tvIp == null ? "" : tvIp) + ":" + tvPort;
        List<PhoneAddress> usable = new ArrayList<PhoneAddress>();
        if (phoneAddresses != null) {
            for (PhoneAddress a : phoneAddresses) {
                if (a == null) {
                    continue;
                }
                int[] parsed = parseIpv4(a.address);
                if (parsed == null) {
                    continue; // "::", IPv6, empty, malformed: not a LAN address.
                }
                if (parsed[0] == 127) {
                    continue; // Loopback is not a route to the TV.
                }
                usable.add(a);
            }
        }
        if (usable.isEmpty()) {
            return new Result(Verdict.NO_ADDRESS, "", tvShown, tcpReachable,
                    "No local network address found on this phone (shown as ::). "
                            + "The phone may have no Wi-Fi connection, or a VPN may be "
                            + "hiding it. TV: " + tvShown + ". Connect the phone to "
                            + "the TV's home Wi-Fi, turn the VPN off, and try again.");
        }
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < usable.size(); i++) {
            if (i > 0) {
                shown.append(", ");
            }
            PhoneAddress a = usable.get(i);
            shown.append(a.address);
            if (!a.transport.isEmpty()) {
                shown.append(" (").append(a.transport).append(")");
            }
        }
        int[] tvParsed = parseIpv4(tvIp);
        if (tvParsed == null) {
            return new Result(Verdict.NO_DIRECT_ROUTE, shown.toString(), tvShown, tcpReachable,
                    "The TV address is not a plain IPv4 address: " + tvShown + ". "
                            + "Check the TV IP in Settings. Phone: " + shown + ".");
        }
        boolean anySame = false;
        for (PhoneAddress a : usable) {
            if (sameNetwork(a.address, a.prefixLength, tvIp)) {
                anySame = true;
                break;
            }
        }
        if (anySame) {
            return new Result(Verdict.SAME_NETWORK, shown.toString(), tvShown, tcpReachable,
                    "Phone and TV are in the same address range. Phone: " + shown
                            + ". TV: " + tvShown + ".");
        }
        if (Boolean.FALSE.equals(tcpReachable)) {
            return new Result(Verdict.NO_DIRECT_ROUTE, shown.toString(), tvShown, tcpReachable,
                    "Different network — no direct local route found. Phone: " + shown
                            + ". TV: " + tvShown + ". The connection test to the TV also "
                            + "failed. Connect both to the same home Wi-Fi (turn off the "
                            + "VPN or allow local-network access in it), check the TV IP, "
                            + "and avoid guest Wi-Fi.");
        }
        return new Result(Verdict.DIFFERENT_RANGE, shown.toString(), tvShown, tcpReachable,
                "Different address range. Phone: " + shown + ". TV: " + tvShown + ". "
                        + "They may still reach each other through routing"
                        + (Boolean.TRUE.equals(tcpReachable)
                                ? " — the connection test reached the TV, so try connecting."
                                : " — the connection test has not run yet.")
                        + " If it fails, connect both to the same home Wi-Fi "
                        + "(turn off the VPN or allow local-network access in it), "
                        + "check the TV IP, and avoid guest Wi-Fi.");
    }
}
