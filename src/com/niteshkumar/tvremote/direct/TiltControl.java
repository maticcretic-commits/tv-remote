package com.niteshkumar.tvremote.direct;

/**
 * Tilt-to-D-pad from fused orientation, not from a gyro integral
 * (v2.0.7). Android-free so the desktop tests cover it.
 *
 * <p>Why this replaces the gyro integrator ({@link GyroPointer.TiltAccumulator})
 * as the primary tilt path: the integrator accumulates every gyro
 * sample, including the sensor's own bias. A small constant bias
 * (e.g. +0.02 rad/s on the pitch axis) integrates to the 0.35 rad
 * threshold in ~17 s and fires a phantom UP with the phone held
 * still — and a real DOWN tilt must first unwind whatever positive
 * drift has accumulated. That is exactly the 6 Nov 2026 home-test
 * report ("going up is fine but going down is a bit tricky"): UP
 * was easy, DOWN had to fight the drift. The gyro path is kept
 * only as a fallback for phones with no gravity sensor.</p>
 *
 * <p>How it works: the phone's gravity vector (TYPE_GRAVITY, a
 * fused sensor — no magnetometer, no compass dependence) gives a
 * pitch and a roll. On entering tilt mode the controller calibrates
 * a neutral from the user's actual hold (900 ms of samples, median
 * — the resting pitch is typically 10–20° back toward the user, so
 * a fixed zero would make DOWN travel further than UP by exactly
 * that offset). All gesture logic then runs on delta-from-neutral,
 * so UP and DOWN need equal travel from the hold. No continuous
 * recentering while a direction is held.</p>
 *
 * <p>Angles: pitch = rotation of the phone's top toward/away from
 * the user (positive = top toward the user), roll = twist of the
 * top left/right (positive = top to the left). The mapping matches
 * the v2.0.1 gyro convention exactly — top toward the user is UP,
 * top away is DOWN, top twisting left is LEFT, right is RIGHT
 * (see {@link #anglesFromGravity} and the tests).</p>
 *
 * <p>Tuning (partner round 6 Nov 2026, synthesis position):
 * symmetric 12° activation / 6° rearm, 60 ms dwell above
 * threshold, 900 ms held-repeat (v2.1.4: 10 Nov 2026 home test
 * — a held tilt at 350 ms fired ~3 keys/sec, too fast to think
 * between steps; one step per second while held).
 * On a sign reversal the old directional state is discarded and
 * the opposite direction needs a return to neutral first — an
 * asymmetric DOWN threshold (~0.27–0.28 rad) is the fallback
 * ONLY if a calibrated home test still shows limited downward
 * wrist travel; it must not hide a sign/accumulator bug.</p>
 *
 * <p>Stillness gate (v2.1.2): the 900 ms window starts the
 * moment Tilt is tapped, and the user is usually already moving
 * the phone by then — a neutral taken mid-motion is biased
 * toward the motion, which makes one direction fire too easily
 * and the opposite one hard (8 Nov 2026 home test: LEFT fired
 * freely, RIGHT/UP/DOWN struggled). So the window is accepted
 * only when the phone was actually still: the spread (max-min)
 * of pitch and roll over the window must be under 4°. A moving
 * window restarts (up to 3 times); after that the median is
 * accepted anyway and flagged forced, so the readout can say
 * the neutral was taken while moving and Recenter is the fix.
 * Samples are kept in a ring buffer, so the median always
 * covers the steadiest tail of the window, never just the
 * first (most motion-contaminated) samples.</p>
 */
public final class TiltControl {

    /** D-pad key codes (same values as GyroPointer). */
    public static final int KEY_DPAD_UP = 19;
    public static final int KEY_DPAD_DOWN = 20;
    public static final int KEY_DPAD_LEFT = 21;
    public static final int KEY_DPAD_RIGHT = 22;
    /** No direction. */
    public static final int NO_DIRECTION = -1;

    /** Calibration window: hold the phone still this long on entering tilt mode. */
    public static final long CALIBRATION_WINDOW_MS = 900L;
    /** Symmetric activation: degrees of delta from neutral that fire one step. */
    public static final float ACTIVATION_RAD = 0.20944f; // 12 degrees
    /** Rearm band: delta must return inside this before the opposite direction can fire. */
    public static final float REARM_RAD = 0.10472f; // 6 degrees
    /** Dwell: the delta must stay above threshold this long before a step fires. */
    public static final long DWELL_MS = 60L;
    /** Held-repeat interval: while a direction is held past threshold, steps repeat at this rate.
     * 900 ms (v2.1.4): the 10 Nov 2026 home test showed 350 ms (~3 keys/sec) floods keys while
     * held — the user gets no moment to think between steps. */
    public static final long REPEAT_MS = 900L;
    /** Gravity on the device Y axis below this means the phone is
     * too close to flat for pitch/roll to mean anything — hold the
     * last state and fire nothing. */
    public static final float MIN_UPRIGHT_GRAVITY = 2.0f;

    private static final int MAX_CALIBRATION_SAMPLES = 64;
    /** Stillness gate (v2.1.2): the pitch/roll spread over the
     * calibration window must be under this, or the phone was
     * moving and the window restarts. 4 degrees. */
    public static final float STILLNESS_SPREAD_RAD = 0.06981f;
    /** How many times a moving window restarts before the
     * median is accepted anyway (flagged forced). */
    public static final int MAX_CALIBRATION_RESTARTS = 3;

    private boolean calibrating;
    private long calibrationStartMs = -1;
    private final float[] calibPitch = new float[MAX_CALIBRATION_SAMPLES];
    private final float[] calibRoll = new float[MAX_CALIBRATION_SAMPLES];
    private int calibCount;
    private int calibrationRestarts;
    private boolean calibrationForced;
    /** Spread (max-min, radians) of the accepted window, the
     * larger of the pitch/roll spreads. */
    private float calibrationSpreadRad;
    private float neutralPitch;
    private float neutralRoll;
    private boolean hasNeutral;

    // Per-axis state (0 = pitch, 1 = roll).
    private final long[] dwellStartMs = new long[]{-1, -1};
    private final int[] dwellDir = new int[]{0, 0};
    private final long[] lastFireMs = new long[]{-1, -1};
    private final int[] lastFiredSign = new int[]{0, 0};
    private final boolean[] rearmed = new boolean[]{true, true};

    /** Starts (or restarts) calibration: the next {@link #CALIBRATION_WINDOW_MS}
     * of samples define the neutral hold. Call on entering tilt mode and from the
     * explicit "Recenter" action. */
    public void beginCalibration(long nowMs) {
        calibrating = true;
        calibrationStartMs = nowMs;
        calibCount = 0;
        calibrationRestarts = 0;
        calibrationForced = false;
        calibrationSpreadRad = 0f;
        hasNeutral = false;
    }

    public boolean isCalibrating() {
        return calibrating;
    }

    public boolean hasNeutral() {
        return hasNeutral;
    }

    /** True when the accepted neutral was taken while the phone
     * was still moving (3 restarts used up) — Recenter while
     * holding still is the fix. */
    public boolean calibrationForced() {
        return calibrationForced;
    }

    /** How many times the window restarted for motion. */
    public int calibrationRestarts() {
        return calibrationRestarts;
    }

    /** Spread of the accepted calibration window, degrees. */
    public float calibrationSpreadDeg() {
        return (float) Math.toDegrees(calibrationSpreadRad);
    }

    /** Calibrated neutral, for diagnostics: {pitch, roll} radians. */
    public float[] neutral() {
        return new float[]{neutralPitch, neutralRoll};
    }

    /**
     * Pitch and roll (radians) from a gravity vector in device
     * coordinates (TYPE_GRAVITY values, m/s^2). Pitch is the top
     * of the phone toward (+) / away (-) from the user; roll is
     * the top twisting left (+) / right (-). Returns null when the
     * phone is too close to flat for the angles to be meaningful.
     */
    public static float[] anglesFromGravity(float gx, float gy, float gz) {
        if (Math.abs(gy) < MIN_UPRIGHT_GRAVITY) {
            return null;
        }
        float pitch = (float) Math.atan2(gz, -gy);
        float roll = (float) Math.atan2(-gx, -gy);
        return new float[]{pitch, roll};
    }

    /**
     * Feeds one pitch/roll sample. Returns a D-pad key code when a
     * step fires, {@link #NO_DIRECTION} otherwise. During
     * calibration samples are collected and nothing fires.
     */
    public int feed(float pitch, float roll, long nowMs) {
        if (calibrating) {
            // Ring buffer: the median always covers the
            // steadiest tail of the window, never just the
            // first (most motion-contaminated) samples.
            calibPitch[calibCount % MAX_CALIBRATION_SAMPLES] = pitch;
            calibRoll[calibCount % MAX_CALIBRATION_SAMPLES] = roll;
            calibCount++;
            if (calibrationStartMs >= 0 && nowMs - calibrationStartMs >= CALIBRATION_WINDOW_MS) {
                int stored = Math.min(calibCount, MAX_CALIBRATION_SAMPLES);
                float spread = calibrationSpread(calibPitch, calibRoll, stored);
                if (spread > STILLNESS_SPREAD_RAD
                        && calibrationRestarts < MAX_CALIBRATION_RESTARTS) {
                    // The phone was moving — discard this window
                    // and try again from the current hold.
                    calibrationRestarts++;
                    calibrationStartMs = nowMs;
                    calibCount = 0;
                    return NO_DIRECTION;
                }
                calibrationSpreadRad = spread;
                calibrationForced = spread > STILLNESS_SPREAD_RAD;
                neutralPitch = median(calibPitch, stored);
                neutralRoll = median(calibRoll, stored);
                hasNeutral = true;
                calibrating = false;
                for (int i = 0; i < 2; i++) {
                    dwellStartMs[i] = -1;
                    dwellDir[i] = 0;
                    lastFireMs[i] = -1;
                    lastFiredSign[i] = 0;
                    rearmed[i] = true;
                }
            }
            return NO_DIRECTION;
        }
        if (!hasNeutral) {
            return NO_DIRECTION;
        }
        float deltaPitch = pitch - neutralPitch;
        float deltaRoll = roll - neutralRoll;
        int fired = feedAxis(0, deltaPitch, nowMs);
        if (fired != NO_DIRECTION) {
            return fired;
        }
        return feedAxis(1, deltaRoll, nowMs);
    }

    /**
     * The D-pad key the given deltas would fire right now, or
     * {@link #NO_DIRECTION}. Pure — no state, no dwell, no
     * repeat: pitch first, then roll, matching feed(). For the
     * live tilt readout only (v2.0.9); feed() stays the sender,
     * so the readout can never fire a key by itself.
     */
    public static int directionAboveThreshold(float deltaPitch, float deltaRoll) {
        if (deltaPitch >= ACTIVATION_RAD) {
            return KEY_DPAD_UP;
        }
        if (deltaPitch <= -ACTIVATION_RAD) {
            return KEY_DPAD_DOWN;
        }
        if (deltaRoll >= ACTIVATION_RAD) {
            return KEY_DPAD_LEFT;
        }
        if (deltaRoll <= -ACTIVATION_RAD) {
            return KEY_DPAD_RIGHT;
        }
        return NO_DIRECTION;
    }

    /** Plain key name for the readout ("Up" / "Down" / "Left" /
     * "Right"); "—" when no direction would fire. */
    public static String keyLabel(int key) {
        if (key == KEY_DPAD_UP) {
            return "Up";
        }
        if (key == KEY_DPAD_DOWN) {
            return "Down";
        }
        if (key == KEY_DPAD_LEFT) {
            return "Left";
        }
        if (key == KEY_DPAD_RIGHT) {
            return "Right";
        }
        return "—";
    }

    /** One axis: 0 = pitch (up/down), 1 = roll (left/right). */
    private int feedAxis(int axis, float delta, long nowMs) {
        int dir = delta >= ACTIVATION_RAD ? 1 : (delta <= -ACTIVATION_RAD ? -1 : 0);
        if (dir == 0) {
            dwellStartMs[axis] = -1;
            dwellDir[axis] = 0;
            // Returning inside the rearm band re-arms the opposite
            // direction after a sign reversal — and clears the
            // repeat clock, so a fresh direction after a neutral
            // return is not paced by the previous direction's
            // held-repeat interval. (Without this, alternating
            // UP/DOWN rapidly drops every other step: the DOWN
            // 250 ms after an UP would hit the 900 ms repeat guard
            // even though it is a new press, not a held repeat.)
            if (Math.abs(delta) <= REARM_RAD) {
                rearmed[axis] = true;
                lastFireMs[axis] = -1;
            }
            return NO_DIRECTION;
        }
        // Sign reversal without a neutral return: discard the old
        // directional state, do not fire the opposite direction.
        if (lastFiredSign[axis] != 0 && dir != lastFiredSign[axis] && !rearmed[axis]) {
            dwellStartMs[axis] = -1;
            dwellDir[axis] = 0;
            return NO_DIRECTION;
        }
        if (dwellStartMs[axis] < 0 || dwellDir[axis] != dir) {
            dwellStartMs[axis] = nowMs;
            dwellDir[axis] = dir;
            return NO_DIRECTION;
        }
        if (nowMs - dwellStartMs[axis] < DWELL_MS) {
            return NO_DIRECTION;
        }
        if (lastFireMs[axis] >= 0 && nowMs - lastFireMs[axis] < REPEAT_MS) {
            return NO_DIRECTION;
        }
        lastFireMs[axis] = nowMs;
        lastFiredSign[axis] = dir;
        rearmed[axis] = false;
        dwellStartMs[axis] = -1;
        dwellDir[axis] = 0;
        if (axis == 0) {
            return dir > 0 ? KEY_DPAD_UP : KEY_DPAD_DOWN;
        }
        return dir > 0 ? KEY_DPAD_LEFT : KEY_DPAD_RIGHT;
    }

    public void reset() {
        calibrating = false;
        calibrationStartMs = -1;
        calibCount = 0;
        calibrationRestarts = 0;
        calibrationForced = false;
        calibrationSpreadRad = 0f;
        hasNeutral = false;
        for (int i = 0; i < 2; i++) {
            dwellStartMs[i] = -1;
            dwellDir[i] = 0;
            lastFireMs[i] = -1;
            lastFiredSign[i] = 0;
            rearmed[i] = true;
        }
    }

    /** Largest (max-min) spread over the stored samples, the
     * larger of the pitch/roll spreads, radians. */
    private static float calibrationSpread(float[] pitch, float[] roll, int count) {
        if (count <= 0) {
            return 0f;
        }
        float pMin = pitch[0];
        float pMax = pitch[0];
        float rMin = roll[0];
        float rMax = roll[0];
        for (int i = 1; i < count; i++) {
            if (pitch[i] < pMin) {
                pMin = pitch[i];
            }
            if (pitch[i] > pMax) {
                pMax = pitch[i];
            }
            if (roll[i] < rMin) {
                rMin = roll[i];
            }
            if (roll[i] > rMax) {
                rMax = roll[i];
            }
        }
        return Math.max(pMax - pMin, rMax - rMin);
    }

    private static float median(float[] values, int count) {
        if (count <= 0) {
            return 0f;
        }
        float[] copy = new float[count];
        System.arraycopy(values, 0, copy, 0, count);
        java.util.Arrays.sort(copy);
        if (count % 2 == 1) {
            return copy[count / 2];
        }
        return (copy[count / 2 - 1] + copy[count / 2]) / 2f;
    }
}
