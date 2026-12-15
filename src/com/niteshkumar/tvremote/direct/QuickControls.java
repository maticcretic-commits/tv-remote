package com.niteshkumar.tvremote.direct;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** v2.0.0 main-screen quick-control labels. Pure Java (no Android
 * imports) so the exact strings the Remote page shows are covered
 * by the desktop test suite. The Settings card keeps its own
 * longer labels; these are the short chip labels. */
public final class QuickControls {
    private QuickControls() {
    }

    public static String micLabel(boolean running) {
        return running ? "\uD83C\uDFA4 Mic: ON" : "\uD83C\uDFA4 Mic";
    }

    public static String mouseLabel(boolean on) {
        return mouseLabel(on, false);
    }

    /** v2.0.2: three-state HID labels. The chip must be HIGHLIGHTED
     * when the BT link is up (Nitesh, 6 Nov 2026) — so the label
     * names the connected state too, not just ON/OFF. */
    public static String mouseLabel(boolean on, boolean connected) {
        if (on) {
            return "\uD83D\uDDB1 Air-mouse: ON";
        }
        if (connected) {
            return "\uD83D\uDDB1 Air-mouse \u2022 Connected";
        }
        return "\uD83D\uDDB1 Air-mouse";
    }

    public static String gamepadLabel(boolean on) {
        return gamepadLabel(on, false);
    }

    public static String gamepadLabel(boolean on, boolean connected) {
        if (on) {
            return "\uD83C\uDFAE Gamepad: ON";
        }
        if (connected) {
            return "\uD83C\uDFAE Gamepad \u2022 Connected";
        }
        return "\uD83C\uDFAE Gamepad";
    }

    /** Settings-button labels: the same three states, without the icon. */
    public static String mouseButtonLabel(boolean on, boolean connected) {
        if (on) {
            return "Air-mouse: ON";
        }
        if (connected) {
            return "Air-mouse: Connected";
        }
        return "Air-mouse: OFF";
    }

    public static String gamepadButtonLabel(boolean on, boolean connected) {
        if (on) {
            return "Gamepad: ON";
        }
        if (connected) {
            return "Gamepad: Connected";
        }
        return "Gamepad: OFF";
    }

    /** v2.0.2: the HID chip/button visual state, from the link and
     * the mode. ON wins over CONNECTED (a running mode implies the
     * link is up — startMouse/startGamepad refuse without one). */
    public enum HidState {
        OFF, CONNECTED, ON
    }

    public static HidState hidState(boolean connected, boolean on) {
        if (on) {
            return HidState.ON;
        }
        if (connected) {
            return HidState.CONNECTED;
        }
        return HidState.OFF;
    }

    public static String tiltLabel(boolean on) {
        return on ? "\u2194 Tilt: ON" : "\u2194 Tilt";
    }

    /** Two-line chip label: name on line one, time + state on
     * line two, so a half-width chip never ellipsises. */
    public static String routineLabel(String name, String timeText, boolean on) {
        return name + "\n" + timeText + " \u00b7 " + (on ? "ON" : "OFF");
    }

    /** v2.2.0: single-line routine indicator for the collapsed
     * Extras row — "Arrive-home 19:00 · ON". One line so the
     * 48dp header row never grows. */
    public static String routineIndicator(String name, String timeText, boolean on) {
        return name + " " + timeText + " \u00b7 " + (on ? "ON" : "OFF");
    }

    public static String routineLine(String name, String timeText, boolean on) {
        return name + " " + (on ? "ON at " + timeText + " daily." : "off.");
    }

    /** v2.0.1: formats a discoverable-window deadline as HH:MM in
     * the phone's local time, for the Bluetooth status line
     * ("Discoverable until 21:04 — pair the TV now"). Pure Java so
     * the desktop tests cover the format. */
    public static String discoverableUntilText(long untilMs) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(untilMs));
    }
}
