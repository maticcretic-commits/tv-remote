package com.niteshkumar.tvremote.direct;

/**
 * Input mode selector (v2.0.8). Pure Java, desktop-tested.
 *
 * <p>Exactly one input mode is active at a time: D-pad (on-screen
 * buttons), Tilt (phone motion sends D-pad keys), Air-mouse
 * (phone motion moves the Bluetooth cursor), or Gamepad. The 7 Nov
 * 2026 home test showed tilt and air-mouse BOTH on: moving the
 * phone for the mouse also fired tilt D-pad keys, and the rear
 * double-tap detector fired phantom OKs. Selecting a mode stops the
 * others, so the modes can never interfere with each other.</p>
 *
 * <p>One-at-a-time is ON by default and is the mode the selector
 * enforces: {@link #select} replaces the current mode. Turning it
 * off (the toggle on the Tilt tab) restores the v2.0.7 behaviour
 * where tilt and the mouse can run together — the guards then fall
 * back to the individual on/off flags, so nothing is silently
 * disabled.</p>
 */
public final class InputMode {

    /** On-screen D-pad buttons. */
    public static final int DPAD = 0;
    /** Phone motion sends D-pad keys over Wi-Fi. */
    public static final int TILT = 1;
    /** Phone motion moves the Bluetooth cursor. */
    public static final int MOUSE = 2;
    /** Bluetooth gamepad buttons + hat. */
    public static final int GAMEPAD = 3;

    private int current = DPAD;
    private boolean exclusive = true;

    public int current() {
        return current;
    }

    /** One-at-a-time enforcement. Default true. */
    public boolean isExclusive() {
        return exclusive;
    }

    public void setExclusive(boolean exclusive) {
        this.exclusive = exclusive;
    }

    /** Selects a mode, stopping the previous one. An unknown mode
     * is ignored (the current mode stays). Returns the previous
     * mode. */
    public int select(int mode) {
        if (mode != DPAD && mode != TILT && mode != MOUSE && mode != GAMEPAD) {
            return current;
        }
        int previous = current;
        current = mode;
        return previous;
    }

    public boolean isDpad() {
        return current == DPAD;
    }

    public boolean isTilt() {
        return current == TILT;
    }

    public boolean isMouse() {
        return current == MOUSE;
    }

    public boolean isGamepad() {
        return current == GAMEPAD;
    }

    /** Display label for a mode ("D-pad", "Tilt", "Air-mouse",
     * "Gamepad"); unknown modes read as "D-pad". */
    public static String label(int mode) {
        if (mode == TILT) {
            return "Tilt";
        }
        if (mode == MOUSE) {
            return "Air-mouse";
        }
        if (mode == GAMEPAD) {
            return "Gamepad";
        }
        return "D-pad";
    }

    /** Display label for the current mode. */
    public String label() {
        return label(current);
    }

    /** May the tilt sensor feed fire D-pad keys? Exclusive: only
     * in Tilt mode. Non-exclusive: whenever tilt is enabled. */
    public boolean allowsTilt(boolean tiltEnabled) {
        return exclusive ? isTilt() : tiltEnabled;
    }

    /** May the air-mouse gyro move the cursor? Exclusive: only in
     * Air-mouse mode. Non-exclusive: whenever the mouse is on. */
    public boolean allowsMouse(boolean mouseOn) {
        return exclusive ? isMouse() : mouseOn;
    }

    /** May the gamepad send reports? Exclusive: only in Gamepad
     * mode. Non-exclusive: whenever the gamepad is on. */
    public boolean allowsGamepad(boolean gamepadOn) {
        return exclusive ? isGamepad() : gamepadOn;
    }

    /** May the on-screen D-pad direction zones send keys?
     * Exclusive: only in D-pad mode (in Tilt mode the whole pad is
     * the OK button, as before; in Air-mouse/Gamepad mode the pad
     * is off so a tap cannot fight the motion input).
     * Non-exclusive: always. */
    public boolean allowsPadDirections() {
        return !exclusive || isDpad();
    }
}
