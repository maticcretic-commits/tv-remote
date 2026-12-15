package com.niteshkumar.tvremote.direct;

/**
 * Bluetooth-host mismatch warning (v2.0.4). Pure Java, no Android
 * classes, so it is desktop-tested.
 *
 * <p>Why a warning at all: a profile conflates the Wi-Fi host
 * (the TV the remote talks to over the network — the Mi TV Stick)
 * with the Bluetooth host (whatever address was typed in
 * Settings). The 6 Nov 2026 home test showed the saved address
 * was the Sony Bravia's, not the stick's — so the Bluetooth mouse
 * would have moved a cursor on the Bravia's own screen while the
 * Wi-Fi remote drives the stick on the HDMI input. Two different
 * screens, no warning anywhere. On HID CONNECTED the app now
 * compares the connected device's name with the active profile's
 * name and warns in one line when they are clearly different
 * devices. Warning only — it never blocks the connection.</p>
 *
 * <p>Names are compared loosely on purpose: the Bluetooth name
 * ("BRAVIA 2 II") and the profile name ("Mi TV Stick", "TV 1")
 * come from different places and are never spelled the same way.
 * Two names count as the same TV when one contains the other
 * after lower-casing and stripping non-alphanumerics — so
 * "BRAVIA 2 II" matches "bravia2ii" but not "Mi TV Stick". A
 * missing name never warns: no name, no claim.</p>
 */
public final class BtHostMismatch {

    private BtHostMismatch() {
    }

    /** Normalizes a device name for comparison: lower-case,
     * alphanumerics only. Null, blank, and the literal string
     * "null" (String.valueOf of a null Bluetooth name) all
     * normalize to "" — no name, no claim. */
    public static String normalizeName(String name) {
        if (name == null) {
            return "";
        }
        String value = name.trim().toLowerCase();
        if (value.isEmpty() || value.equals("null")) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** True when the two names are clearly different TVs: both
     * known, and neither contains the other. False when either
     * name is missing or they match loosely. */
    public static boolean namesClearlyDifferent(String connectedName, String wifiName) {
        String a = normalizeName(connectedName);
        String b = normalizeName(wifiName);
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        return !a.contains(b) && !b.contains(a);
    }

    /** The one-line mismatch warning, or "" when there is nothing
     * to warn about. The text names both devices and says plainly
     * which screen the mouse will move on, plus what to do. */
    public static String warning(String connectedName, String wifiName) {
        if (!namesClearlyDifferent(connectedName, wifiName)) {
            return "";
        }
        String connected = connectedName.trim();
        String wifi = wifiName.trim();
        return "Bluetooth is connected to " + connected
                + ", but the Wi-Fi remote talks to " + wifi
                + " — the mouse will move on the " + connected
                + " screen, not the " + wifi + " screen. Save the "
                + "Bluetooth address of the TV you watch in Settings "
                + "to move the cursor there.";
    }
}
