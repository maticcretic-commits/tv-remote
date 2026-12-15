package com.niteshkumar.tvremote.direct;

/**
 * Gyroscope math (v1.9.0), Android-free so the desktop tests cover it.
 *
 * <p>Two honest uses of the same sensor, kept strictly separate in
 * the UI:</p>
 * <ul>
 *   <li><b>Air-mouse (BT HID):</b> gyroscope angular velocity is
 *   integrated into cursor deltas. This is a real pointer — but
 *   only over Bluetooth HID, never over the Remote v2 protocol,
 *   which has no mouse/pointer message (verified in PROTOCOL.md).
 *   Cursor deltas come from {@link #mouseDelta}.</li>
 *   <li><b>Tilt-to-D-pad (protocol):</b> the same integration is
 *   thresholded into D-pad key presses. This is NOT a mouse — the
 *   UI labels it "Tilt (not a mouse)". Directions come from
 *   {@link #tiltDirection}.</li>
 * </ul>
 *
 * <p>Conventions: the phone is held upright, screen facing the user.
 * Rotating the phone right (yaw around the vertical axis, gyro Z)
 * moves the cursor right; tilting the top of the phone forward/back
 * (pitch, gyro X) moves it up/down. Signs were chosen so the cursor
 * follows the hand. v2.0.1: the 6 Nov 2026 home test proved the
 * tilt signs were inverted on BOTH axes vs the air-mouse convention
 * (top toward the user fired DOWN, top twisting right fired LEFT),
 * so the four tilt returns were swapped to match
 * {@link #mouseDelta} exactly. Do not touch mouseDelta — after
 * the flip, tilt and air-mouse share one convention; if the
 * air-mouse itself feels inverted on its first real use, flip the
 * two minus signs in mouseDelta instead.</p>
 */
public final class GyroPointer {

    private GyroPointer() {
    }

    /** Cursor sensitivity: screen pixels of movement per radian of rotation. */
    public static final float MOUSE_SENSITIVITY = 900.0f;
    /** Mouse deltas smaller than this (per event) are treated as hand tremor. */
    public static final float MOUSE_DEADZONE_RAD_PER_S = 0.03f;
    /** Tilt angle (radians) that fires one D-pad step. ~20 degrees. */
    public static final float TILT_THRESHOLD_RAD = 0.35f;
    /** Minimum time between two tilt-fired D-pad steps, milliseconds. */
    public static final long TILT_COOLDOWN_MS = 350L;

    /** D-pad key codes returned by {@link #tiltDirection}. */
    public static final int KEY_DPAD_UP = 19;
    public static final int KEY_DPAD_DOWN = 20;
    public static final int KEY_DPAD_LEFT = 21;
    public static final int KEY_DPAD_RIGHT = 22;
    /** No direction. */
    public static final int NO_DIRECTION = -1;

    /**
     * Cursor delta for one gyroscope sample. gx/gy/gz are rad/s
     * (Android SensorEvent values for TYPE_GYROSCOPE); dtSeconds is
     * the time since the previous sample. Returns {dx, dy} in HID
     * mouse units (clamped to -127..127 by the caller when packing).
     * A deadzone swallows hand tremor; dt is clamped so a stalled
     * sensor cannot fling the cursor across the screen.
     */
    public static int[] mouseDelta(float gx, float gy, float gz, float dtSeconds) {
        float dt = dtSeconds;
        if (dt <= 0f) {
            return new int[]{0, 0};
        }
        if (dt > 0.1f) {
            dt = 0.1f;
        }
        float yawRate = Math.abs(gz) < MOUSE_DEADZONE_RAD_PER_S ? 0f : gz;
        float pitchRate = Math.abs(gx) < MOUSE_DEADZONE_RAD_PER_S ? 0f : gx;
        int dx = Math.round(-yawRate * dt * MOUSE_SENSITIVITY);
        int dy = Math.round(-pitchRate * dt * MOUSE_SENSITIVITY);
        return new int[]{dx, dy};
    }

    /**
     * Stateful tilt-to-D-pad accumulator. Feed gyroscope samples;
     * when the accumulated tilt on one axis passes
     * {@link #TILT_THRESHOLD_RAD} (and the cooldown has elapsed),
     * returns that direction's D-pad key code and resets that axis.
     * The other axis is left alone, so a diagonal tilt fires one
     * direction, then the other — never a diagonal key (the protocol
     * has no diagonal D-pad key). Returns {@link #NO_DIRECTION} when
     * nothing fires.
     */
    public static final class TiltAccumulator {
        private float tiltX;
        private float tiltY;
        private long lastFireMs = -1;

        /** Feeds one sample. nowMs is SystemClock.uptimeMillis(). */
        public int feed(float gx, float gy, float gz, float dtSeconds, long nowMs) {
            float dt = dtSeconds > 0f && dtSeconds <= 0.1f ? dtSeconds : 0f;
            // Pitch (gx) tilts forward/back -> up/down; yaw (gz) twists -> left/right.
            tiltX += gx * dt;
            tiltY += gz * dt;
            if (lastFireMs >= 0 && nowMs - lastFireMs < TILT_COOLDOWN_MS) {
                return NO_DIRECTION;
            }
            if (tiltX <= -TILT_THRESHOLD_RAD) {
                tiltX = 0f;
                lastFireMs = nowMs;
                return KEY_DPAD_DOWN;
            }
            if (tiltX >= TILT_THRESHOLD_RAD) {
                tiltX = 0f;
                lastFireMs = nowMs;
                return KEY_DPAD_UP;
            }
            if (tiltY <= -TILT_THRESHOLD_RAD) {
                tiltY = 0f;
                lastFireMs = nowMs;
                return KEY_DPAD_RIGHT;
            }
            if (tiltY >= TILT_THRESHOLD_RAD) {
                tiltY = 0f;
                lastFireMs = nowMs;
                return KEY_DPAD_LEFT;
            }
            return NO_DIRECTION;
        }

        /** Accumulated tilt, for tests/diagnostics: {tiltX, tiltY} in radians. */
        public float[] accumulated() {
            return new float[]{tiltX, tiltY};
        }

        public void reset() {
            tiltX = 0f;
            tiltY = 0f;
            lastFireMs = -1;
        }
    }
}
