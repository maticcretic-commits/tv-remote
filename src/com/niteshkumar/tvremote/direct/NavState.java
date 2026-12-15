package com.niteshkumar.tvremote.direct;

/**
 * Bottom-navigation page state (v1.4.2; v2.1.0: the Channels tab
 * is gone — channels live on a dedicated full-screen list opened
 * from the Remote tab's "Channels" button, so the pill is Remote
 * / Mirror / Tilt / Settings). Pure Java, desktop-tested.
 * Page switches only change which page view is visible; the
 * connection, pairing, and channel state live outside this class
 * and are never touched by a switch, so moving between tabs can
 * never drop the session or restart a channel change.
 */
public final class NavState {

    public static final int PAGE_REMOTE = 0;
    public static final int PAGE_SETTINGS = 2;
    /** v2.1.0: Mirror tab — second page (Remote / Mirror /
     * Tilt / Settings). Its value (3) is only an identity; the
     * visual order comes from buildBottomNav. */
    public static final int PAGE_MIRROR = 3;
    /** v2.0.8: Tilt tab — third page (Remote / Mirror / Tilt /
     * Settings). Holds the tilt, air-mouse and input-mode
     * controls that used to crowd the Remote tab and Settings. */
    public static final int PAGE_TILT = 4;

    private int current = PAGE_REMOTE;

    public int current() {
        return current;
    }

    public boolean isRemote() {
        return current == PAGE_REMOTE;
    }

    public boolean isSettings() {
        return current == PAGE_SETTINGS;
    }

    public boolean isMirror() {
        return current == PAGE_MIRROR;
    }

    public boolean isTilt() {
        return current == PAGE_TILT;
    }

    /** Switches page; an unknown page value is ignored (stays put). */
    public void show(int page) {
        if (page == PAGE_REMOTE || page == PAGE_SETTINGS
                || page == PAGE_MIRROR || page == PAGE_TILT) {
            current = page;
        }
    }

    public void showRemote() {
        current = PAGE_REMOTE;
    }

    public void showSettings() {
        current = PAGE_SETTINGS;
    }

    public void showMirror() {
        current = PAGE_MIRROR;
    }

    public void showTilt() {
        current = PAGE_TILT;
    }
}
