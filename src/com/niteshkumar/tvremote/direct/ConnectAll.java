package com.niteshkumar.tvremote.direct;

/**
 * One-click connect (v2.0.3): one tap links EVERYTHING — the
 * Wi-Fi remote (Remote v2 to the current TV profile) AND
 * Bluetooth HID (register + connect to that profile's saved
 * Bluetooth address, or the discoverable flow when none is
 * saved). Pure Java, no Android classes, so the plan and the
 * status narration are desktop-tested; the activity only maps
 * real connection events onto this state machine.
 *
 * <p>The two sides run in parallel and are independent: if one
 * fails, the other still connects, and the status line names
 * the failed side plainly. A tap is idempotent — sides already
 * up are skipped, and a tap with both up is a no-op.</p>
 */
public final class ConnectAll {

    private ConnectAll() {
    }

    /** Which sides a tap should start. */
    public enum Plan {
        /** Both sides already up — do nothing. */
        NOTHING,
        /** Wi-Fi up, Bluetooth down: start Bluetooth only. */
        BLUETOOTH_ONLY,
        /** Bluetooth up, Wi-Fi down: start Wi-Fi only. */
        WIFI_ONLY,
        /** Neither up: start both in parallel. */
        BOTH
    }

    /** Which sides to start, from the current up/down state.
     * Sides already up are skipped — a second tap with
     * everything up plans NOTHING. */
    public static Plan plan(boolean wifiConnected, boolean btConnected) {
        if (wifiConnected && btConnected) {
            return Plan.NOTHING;
        }
        if (wifiConnected) {
            return Plan.BLUETOOTH_ONLY;
        }
        if (btConnected) {
            return Plan.WIFI_ONLY;
        }
        return Plan.BOTH;
    }

    /** The one-click status line for the current state.
     * "Pending" means that side was started by this tap and has
     * not answered yet — it narrates as "Connecting…". A side
     * that is neither up nor pending has failed (or was never
     * started because the other side was already up) and is
     * named plainly with what to do. */
    public static String status(boolean wifiUp, boolean btUp,
                                boolean wifiPending, boolean btPending) {
        if (wifiUp && btUp) {
            return "Connected — Wi-Fi remote and Bluetooth are both up.";
        }
        if (wifiPending && btPending) {
            return "Connecting Wi-Fi and Bluetooth…";
        }
        if (wifiPending) {
            return btUp
                    ? "Bluetooth connected. Connecting Wi-Fi…"
                    : "Connecting Wi-Fi…";
        }
        if (btPending) {
            return wifiUp
                    ? "Wi-Fi connected. Connecting Bluetooth…"
                    : "Connecting Bluetooth…";
        }
        if (wifiUp) {
            return "Wi-Fi connected. Bluetooth didn't connect — check the TV's "
                    + "Bluetooth settings.";
        }
        if (btUp) {
            return "Bluetooth connected. Wi-Fi didn't connect — check the TV is on "
                    + "and on the same Wi-Fi.";
        }
        return "Not connected — tap Connect to try again.";
    }
}
