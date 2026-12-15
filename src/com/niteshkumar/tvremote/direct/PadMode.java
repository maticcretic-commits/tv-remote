package com.niteshkumar.tvremote.direct;

/**
 * Remote-page centre mode (v1.5.0): the big D-pad or the number
 * pad — never both on screen. Pure Java, desktop-tested. An
 * unknown mode value is ignored (stays put), matching NavState.
 */
public final class PadMode {

    public static final int DPAD = 0;
    public static final int NUMPAD = 1;

    private int current = DPAD;

    public int current() {
        return current;
    }

    public boolean isDpad() {
        return current == DPAD;
    }

    public boolean isNumpad() {
        return current == NUMPAD;
    }

    public void show(int mode) {
        if (mode == DPAD || mode == NUMPAD) {
            current = mode;
        }
    }

    public void showDpad() {
        current = DPAD;
    }

    public void showNumpad() {
        current = NUMPAD;
    }

    public void toggle() {
        current = (current == DPAD) ? NUMPAD : DPAD;
    }
}
