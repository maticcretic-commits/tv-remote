package com.niteshkumar.tvremote.direct;

import java.util.ArrayList;
import java.util.List;

/**
 * Saved TV profiles (v1.6.0, S4). Pure Java, no Android classes,
 * so it is desktop-tested. Persistence (SharedPreferences) lives
 * in CertStore; this class owns the data, the encoding, and the
 * migration from the v1.5.1 single-TV storage.
 *
 * <p>One SHARED client identity (the PKCS#12 file in CertStore,
 * never regenerated on upgrade) plus a SEPARATE pinned TV
 * certificate fingerprint per profile. A profile's fingerprint is
 * never silently replaced: a TV certificate change needs explicit
 * identity review / re-pairing. The on-screen pairing code is
 * never stored as a reusable per-TV password. One TV is active at
 * a time; there is no discovery and no simultaneous control.</p>
 *
 * <p>Migration: the v1.5.1 identity is preserved untouched. The
 * existing TV becomes the first profile ("TV 1", active). Its
 * fingerprint is carried over as pairing-bound evidence from the
 * original pairing; it is marked migrated and NOT re-verified in
 * this session, and must never be presented as a freshly verified
 * pin.</p>
 */
public final class TvProfiles {

    /** One saved TV. */
    public static final class Profile {
        public final String id;
        public final String name;
        public final String ip;
        public final int pairingPort;
        public final int commandPort;
        public final String fingerprint;
        public final boolean paired;
        /** Fingerprint captured in a v1.6.0 pairing session. */
        public final boolean pinVerified;
        /** Carried over from the v1.5.1 single-TV storage. */
        public final boolean migrated;
        /** v1.8.0: the mDNS instance name this TV announces
         * (e.g. "Living room TV") under service type
         * _androidtvremote2._tcp. Empty for TVs paired before
         * v1.8.0 — they are linked to a discovered name on the
         * first "Find TVs" tap, never guessed. The pairing is
         * tied to the TV, not the address: re-resolving by this
         * name after an IP change needs no re-pairing. */
        public final String serviceName;
        /** v2.0.3: the TV's Bluetooth address (e.g.
         * "AA:BB:CC:DD:EE:FF"), typed in by the owner in
         * Settings. Empty by default — never guessed, never
         * hardcoded. With it set, "Start Bluetooth HID"
         * connects to this TV directly instead of waiting for
         * the TV's scanning to find the phone. */
        public final String bluetoothAddress;

        public Profile(String id, String name, String ip, int pairingPort, int commandPort,
                       String fingerprint, boolean paired, boolean pinVerified, boolean migrated) {
            this(id, name, ip, pairingPort, commandPort,
                    fingerprint, paired, pinVerified, migrated, "");
        }

        public Profile(String id, String name, String ip, int pairingPort, int commandPort,
                       String fingerprint, boolean paired, boolean pinVerified, boolean migrated,
                       String serviceName) {
            this(id, name, ip, pairingPort, commandPort,
                    fingerprint, paired, pinVerified, migrated, serviceName, "");
        }

        public Profile(String id, String name, String ip, int pairingPort, int commandPort,
                       String fingerprint, boolean paired, boolean pinVerified, boolean migrated,
                       String serviceName, String bluetoothAddress) {
            this.id = id == null ? "" : id;
            this.name = name == null ? "" : name;
            this.ip = ip == null ? "" : ip;
            this.pairingPort = pairingPort;
            this.commandPort = commandPort;
            this.fingerprint = fingerprint == null ? "" : fingerprint;
            this.paired = paired;
            this.pinVerified = pinVerified;
            this.migrated = migrated;
            this.serviceName = serviceName == null ? "" : serviceName;
            this.bluetoothAddress = bluetoothAddress == null ? "" : bluetoothAddress;
        }

        public Profile withFingerprint(String fingerprint, boolean pinVerified) {
            return new Profile(id, name, ip, pairingPort, commandPort,
                    fingerprint, true, pinVerified, migrated, serviceName, bluetoothAddress);
        }

        public Profile withAddress(String ip, int pairingPort, int commandPort) {
            return new Profile(id, name, ip, pairingPort, commandPort,
                    fingerprint, paired, pinVerified, migrated, serviceName, bluetoothAddress);
        }

        public Profile withName(String name) {
            return new Profile(id, name, ip, pairingPort, commandPort,
                    fingerprint, paired, pinVerified, migrated, serviceName, bluetoothAddress);
        }

        /** v1.8.0: records the discovered mDNS instance name for
         * this TV. Fingerprint, pairing flag and address are
         * untouched — linking a name is not a re-pair. */
        public Profile withServiceName(String serviceName) {
            return new Profile(id, name, ip, pairingPort, commandPort,
                    fingerprint, paired, pinVerified, migrated,
                    serviceName == null ? "" : serviceName, bluetoothAddress);
        }

        /** v2.0.3: records the TV's Bluetooth address typed in
         * by the owner. The value is normalized (upper-case) by
         * BluetoothAddress; an invalid or blank value is stored
         * as "" (no address) — an invalid address is never
         * saved, and the old value is kept by the caller. */
        public Profile withBluetoothAddress(String bluetoothAddress) {
            return new Profile(id, name, ip, pairingPort, commandPort,
                    fingerprint, paired, pinVerified, migrated, serviceName,
                    BluetoothAddress.normalize(bluetoothAddress));
        }

        public Profile unpaired() {
            return new Profile(id, name, ip, pairingPort, commandPort,
                    "", false, false, migrated, serviceName, bluetoothAddress);
        }

        /** Short fingerprint for display (first 16 hex chars). Never
         * the full fingerprint in a one-line label. */
        public String fingerprintShort() {
            if (fingerprint.length() <= 16) {
                return fingerprint;
            }
            return fingerprint.substring(0, 16) + "…";
        }
    }

    private final List<Profile> profiles = new ArrayList<Profile>();
    private String activeId = "";

    public TvProfiles() {
    }

    /** Migration from v1.5.1: one profile from the legacy stored
     * IP + pinned fingerprint + paired flag. Returns an empty set
     * when nothing was ever paired (no IP and no fingerprint). */
    public static TvProfiles migrateLegacy(String ip, int pairingPort, int commandPort,
                                           String fingerprint, boolean paired) {
        TvProfiles out = new TvProfiles();
        String safeIp = ip == null ? "" : ip;
        String safePin = fingerprint == null ? "" : fingerprint;
        if (safeIp.isEmpty() && safePin.isEmpty() && !paired) {
            return out;
        }
        Profile first = new Profile("tv-1", "TV 1", safeIp, pairingPort, commandPort,
                safePin, paired, false, true);
        out.profiles.add(first);
        out.activeId = first.id;
        return out;
    }

    public List<Profile> all() {
        return new ArrayList<Profile>(profiles);
    }

    public int count() {
        return profiles.size();
    }

    public Profile active() {
        for (Profile p : profiles) {
            if (p.id.equals(activeId)) {
                return p;
            }
        }
        return profiles.isEmpty() ? null : profiles.get(0);
    }

    public String activeId() {
        return activeId;
    }

    public Profile find(String id) {
        for (Profile p : profiles) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    /** Name for the next profile: "TV 2" after "TV 1", and so on,
     * skipping names already taken. */
    public String nextName() {
        int n = 1;
        for (Profile p : profiles) {
            if (p.name.startsWith("TV ")) {
                try {
                    int v = Integer.parseInt(p.name.substring(3).trim());
                    if (v >= n) {
                        n = v + 1;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return "TV " + n;
    }

    /** Adds an unpaired profile and makes it active. The caller
     * fills in the address before pairing. */
    public Profile add(String name, String ip, int pairingPort, int commandPort) {
        return addWithServiceName(name, "", ip, pairingPort, commandPort);
    }

    /** v1.8.0: adds an unpaired profile found by mDNS discovery,
     * with its advertised instance name recorded so later
     * launches can find it by name again. The profile's display
     * name is the TV's own announced name. */
    public Profile addWithServiceName(String name, String serviceName, String ip,
                                      int pairingPort, int commandPort) {
        int n = 1;
        for (Profile p : profiles) {
            if (p.id.startsWith("tv-")) {
                try {
                    int v = Integer.parseInt(p.id.substring(3));
                    if (v >= n) {
                        n = v + 1;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        Profile p = new Profile("tv-" + n, name, ip, pairingPort, commandPort,
                "", false, false, false, serviceName == null ? "" : serviceName);
        profiles.add(p);
        activeId = p.id;
        return p;
    }

    /** v1.8.0: finds the saved TV whose stored mDNS instance
     * name matches, or null. Matching is exact (after trim) —
     * a name is never guessed from a similar one. */
    public Profile findByServiceName(String serviceName) {
        if (serviceName == null) {
            return null;
        }
        String want = serviceName.trim();
        if (want.isEmpty()) {
            return null;
        }
        for (Profile p : profiles) {
            if (want.equals(p.serviceName)) {
                return p;
            }
        }
        return null;
    }

    /** v2.0.3: finds the saved TV whose stored Bluetooth
     * address matches, or null. Matching is by the normalized
     * (upper-case) address, so "aa:bb:…" finds "AA:BB:…".
     * Used by the auto-switch: when a Bluetooth HID link comes
     * up, the TV it belongs to becomes the current profile.
     * An empty or invalid address never matches anything. */
    public Profile findByBluetoothAddress(String bluetoothAddress) {
        String want = BluetoothAddress.normalize(bluetoothAddress);
        if (want.isEmpty()) {
            return null;
        }
        for (Profile p : profiles) {
            if (want.equals(BluetoothAddress.normalize(p.bluetoothAddress))) {
                return p;
            }
        }
        return null;
    }

    public boolean setActive(String id) {
        if (find(id) == null) {
            return false;
        }
        activeId = id;
        return true;
    }

    public void replace(Profile updated) {
        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i).id.equals(updated.id)) {
                profiles.set(i, updated);
                return;
            }
        }
        profiles.add(updated);
        if (activeId.isEmpty()) {
            activeId = updated.id;
        }
    }

    public boolean remove(String id) {
        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i).id.equals(id)) {
                profiles.remove(i);
                if (activeId.equals(id)) {
                    activeId = profiles.isEmpty() ? "" : profiles.get(0).id;
                }
                return true;
            }
        }
        return false;
    }

    // ---- Encoding: profiles joined by \u001e, fields by \u001f,
    // with backslash escaping, so names may contain any text. ----

    private static String escape(String value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '\u001f') {
                sb.append("\\f");
            } else if (c == '\u001e') {
                sb.append("\\e");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String unescape(String value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(i + 1);
                if (next == '\\') {
                    sb.append('\\');
                    i++;
                } else if (next == 'f') {
                    sb.append('\u001f');
                    i++;
                } else if (next == 'e') {
                    sb.append('\u001e');
                    i++;
                } else {
                    sb.append(c);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Encodes as: activeId \u001e profile \u001e profile… A
     * profile is 11 \u001f-separated fields (v1.8.0 adds the
     * serviceName as field 10; v2.0.3 adds the bluetoothAddress
     * as field 11). Empty string encodes an empty set. */
    public String encode() {
        StringBuilder sb = new StringBuilder();
        sb.append(escape(activeId));
        for (Profile p : profiles) {
            sb.append('\u001e');
            sb.append(escape(p.id)).append('\u001f');
            sb.append(escape(p.name)).append('\u001f');
            sb.append(escape(p.ip)).append('\u001f');
            sb.append(p.pairingPort).append('\u001f');
            sb.append(p.commandPort).append('\u001f');
            sb.append(escape(p.fingerprint)).append('\u001f');
            sb.append(p.paired ? "1" : "0").append('\u001f');
            sb.append(p.pinVerified ? "1" : "0").append('\u001f');
            sb.append(p.migrated ? "1" : "0").append('\u001f');
            sb.append(escape(p.serviceName)).append('\u001f');
            sb.append(escape(p.bluetoothAddress));
        }
        return sb.toString();
    }

    /** Decodes encode() output. Malformed profile records are
     * skipped, never fatal: a corrupt profiles string degrades to
     * the readable profiles, not to a crash. v1.7.0 records have
     * 9 fields (no serviceName) and decode with serviceName "";
     * v1.8.0 records have 10; v2.0.3 records have 11 — older
     * records decode with bluetoothAddress "". */
    public static TvProfiles decode(String encoded) {
        TvProfiles out = new TvProfiles();
        if (encoded == null || encoded.isEmpty()) {
            return out;
        }
        String[] parts = encoded.split("\u001e", -1);
        if (parts.length == 0) {
            return out;
        }
        out.activeId = unescape(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            String[] f = parts[i].split("\u001f", -1);
            if (f.length != 9 && f.length != 10 && f.length != 11) {
                continue;
            }
            try {
                Profile p = new Profile(unescape(f[0]), unescape(f[1]), unescape(f[2]),
                        Integer.parseInt(f[3]), Integer.parseInt(f[4]), unescape(f[5]),
                        "1".equals(f[6]), "1".equals(f[7]), "1".equals(f[8]),
                        f.length >= 10 ? unescape(f[9]) : "",
                        f.length == 11 ? unescape(f[10]) : "");
                if (!p.id.isEmpty()) {
                    out.profiles.add(p);
                }
            } catch (NumberFormatException ignored) {
                // Skip the malformed record; keep the rest.
            }
        }
        if (out.find(out.activeId) == null) {
            out.activeId = out.profiles.isEmpty() ? "" : out.profiles.get(0).id;
        }
        return out;
    }
}
