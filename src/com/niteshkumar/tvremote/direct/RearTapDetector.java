package com.niteshkumar.tvremote.direct;

/**
 * Back-of-phone double/triple-tap detection (v2.0.7). Android-free
 * so the desktop tests cover it.
 *
 * <p>One gesture arbiter (partner round 6 Nov 2026, synthesis
 * position): a tap is a short, sharp impulse — high jerk, short
 * duration — while waving is continuous, lower-jerk motion. The
 * detector gates on the shape of the impulse, not just that the
 * phone moved, and deliberately prefers missed taps over false
 * ones: a false OK or BACK while waving is worse than a missed tap.</p>
 *
 * <p>Detection gates (v2.0.8 tightened — the 7 Nov 2026 home test
 * fired phantom OKs while the phone was being moved for the
 * air-mouse, so the bar is higher now): a candidate rear-normal
 * impulse needs BOTH |az| &ge; 12 m/s&sup2; with |az| &ge;
 * 1.8&times; the tangential magnitude, 5–40 ms wide, AND a jerk
 * spike &ge; 200 m/s&sup3; over a 20 ms window (v2.0.7 took either
 * gate alone at 150 m/s&sup3; — one gate alone is what a wave or a
 * grip shift trips). Candidates are rejected during sustained
 * motion (pre-impact 120 ms gyro RMS &gt; 0.6 rad/s or
 * residual-acceleration RMS &gt; 2 m/s&sup2;, tightened from 0.8 /
 * 3.0). Gravity is removed with a slow exponential low-pass, so
 * the detector works on raw accelerometer input and on
 * TYPE_LINEAR_ACCELERATION alike — and the estimate is frozen
 * while an impulse is active, so a sustained push stays visible
 * and the &gt;40 ms rejection can fire instead of the estimate
 * chasing the push and disguising it as a short tap.</p>
 *
 * <p>Arbitration: the first and second impacts emit NOTHING. A
 * second impact 90–280 ms after the first arms a double-tap; the
 * double fires only after a further 300 ms with no third impact.
 * A qualifying third impact inside that window cancels OK and
 * fires only BACK. A single tap fires nothing (there is no
 * single-tap action). Impacts under 90 ms apart are one bounce.
 * After an action fires, a 300 ms cooldown ignores new impacts.
 * Mouse/tilt output is suppressed for 80 ms after a candidate
 * impact, and that interval's movement is discarded, not replayed
 * (the caller checks {@link #isOutputSuppressed}).</p>
 */
public final class RearTapDetector {

    /** Actions the arbiter emits. */
    public static final int ACTION_NONE = 0;
    public static final int ACTION_DOUBLE_TAP = 1;
    public static final int ACTION_TRIPLE_TAP = 2;

    /** Candidate: rear-normal acceleration at least this (m/s^2). */
    public static final float MIN_REAR_ACCEL = 12.0f;
    /** Candidate: rear-normal must dominate the tangential component by this factor. */
    public static final float REAR_TANGENTIAL_RATIO = 1.8f;
    /** Candidate (second gate, required together with the accel
     * gate since v2.0.8): jerk over a 20 ms window, m/s^3. */
    public static final float JERK_THRESHOLD = 200.0f;
    /** Valid impulse width, milliseconds. */
    public static final long MIN_IMPULSE_MS = 5L;
    public static final long MAX_IMPULSE_MS = 40L;
    /** Inter-impact interval for a double/triple, milliseconds. */
    public static final long MIN_INTER_IMPACT_MS = 90L;
    public static final long MAX_INTER_IMPACT_MS = 280L;
    /** After the second impact, wait this long for a possible third before committing double. */
    public static final long TRIPLE_WINDOW_MS = 300L;
    /** Cooldown after an action fires, milliseconds. */
    public static final long COOLDOWN_MS = 300L;
    /** Motion-rejection window, milliseconds. */
    public static final long MOTION_WINDOW_MS = 120L;
    /** Reject candidates when pre-impact gyro RMS exceeds this (rad/s). */
    public static final float MAX_GYRO_RMS = 0.6f;
    /** Reject candidates when pre-impact residual-acceleration RMS exceeds this (m/s^2). */
    public static final float MAX_RESIDUAL_RMS = 2.0f;
    /** Suppress mouse/tilt output this long after a candidate impact, milliseconds. */
    public static final long OUTPUT_SUPPRESS_MS = 80L;

    /** Gravity low-pass weight per sample (slow: a 5–40 ms tap barely moves the estimate). */
    private static final float GRAVITY_ALPHA = 0.05f;
    private static final int HISTORY_SIZE = 64;

    public interface Listener {
        void onDoubleTap();

        void onTripleTap();

        /** Mouse/tilt output must be suppressed until this time (uptime ms). */
        void onOutputSuppressed(long untilMs);
    }

    private final Listener listener;

    // Gravity estimate (exponential low-pass of the raw accelerometer).
    private float gravX;
    private float gravY;
    private float gravZ;
    private boolean hasGravity;

    // Recent samples for the motion RMS and the jerk window.
    private final long[] histTime = new long[HISTORY_SIZE];
    private final float[] histGyro = new float[HISTORY_SIZE];
    private final float[] histResid = new float[HISTORY_SIZE];
    private final float[] histRx = new float[HISTORY_SIZE];
    private final float[] histRy = new float[HISTORY_SIZE];
    private final float[] histRz = new float[HISTORY_SIZE];
    private int histCount;

    // Impulse tracking.
    private boolean impulseActive;
    private boolean impulseRejected;
    private long impulseStartMs;
    private float impulsePeak;

    // Arbiter state.
    private static final int STATE_IDLE = 0;
    private static final int STATE_PENDING_1 = 1;
    private static final int STATE_PENDING_2 = 2;
    private static final int STATE_COOLDOWN = 3;
    private int state = STATE_IDLE;
    private long firstImpactMs = -1;
    private long secondImpactMs = -1;
    private long cooldownUntilMs = -1;
    private long outputSuppressedUntilMs = -1;
    private long lastDoubleTapMs = -1;

    public RearTapDetector(Listener listener) {
        this.listener = listener;
    }

    /** True while mouse/tilt output must be suppressed (candidate impact within the last 80 ms). */
    public boolean isOutputSuppressed(long nowMs) {
        return nowMs < outputSuppressedUntilMs;
    }

    public long outputSuppressedUntilMs() {
        return outputSuppressedUntilMs;
    }

    /** Uptime ms of the last fired double-tap, or -1. The activity
     * suppresses tap-anywhere-on-D-pad OK for 400 ms after this. */
    public long lastDoubleTapMs() {
        return lastDoubleTapMs;
    }

    /**
     * Feeds one accelerometer sample (m/s^2, raw — gravity
     * included) plus the gyroscope magnitude (rad/s) at the same
     * moment. Returns the action fired by this sample, if any.
     * Timeouts are evaluated on every sample, so no separate
     * timer is needed while the sensor streams.
     */
    public int feed(float ax, float ay, float az, float gyroMag, long nowMs) {
        if (!hasGravity) {
            gravX = ax;
            gravY = ay;
            gravZ = az;
            hasGravity = true;
        }
        float rx = ax - gravX;
        float ry = ay - gravY;
        float rz = az - gravZ;
        float residMag = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        pushHistory(nowMs, gyroMag, residMag, rx, ry, rz);

        boolean candidate = isCandidate(rx, ry, rz, residMag, nowMs);
        if (!impulseActive && !candidate) {
            // Adapt the gravity estimate only outside an impulse.
            // Freezing it mid-impulse keeps a sustained push
            // visible (its residual stays high) so the >40 ms
            // rejection can fire — otherwise the estimate chases
            // the push, the residual decays below the gate in
            // ~25 ms, and a sustained press disguises itself as a
            // short tap. A real tap is 5–40 ms, so freezing it for
            // that long changes nothing about tap detection.
            gravX += (ax - gravX) * GRAVITY_ALPHA;
            gravY += (ay - gravY) * GRAVITY_ALPHA;
            gravZ += (az - gravZ) * GRAVITY_ALPHA;
        }

        if (candidate && !impulseActive) {
            // Motion gate, evaluated at the impulse start: reject
            // the whole impulse when the phone was already moving.
            if (gyroRms(nowMs) > MAX_GYRO_RMS || residualRms(nowMs) > MAX_RESIDUAL_RMS) {
                impulseActive = true;
                impulseRejected = true;
                impulseStartMs = nowMs;
                impulsePeak = 0f;
            } else {
                impulseActive = true;
                impulseRejected = false;
                impulseStartMs = nowMs;
                impulsePeak = Math.abs(rz);
            }
        } else if (candidate && impulseActive) {
            impulsePeak = Math.max(impulsePeak, Math.abs(rz));
            if (nowMs - impulseStartMs > MAX_IMPULSE_MS) {
                // Sustained push, not a tap — reject; ignore until it clears.
                impulseRejected = true;
            }
        } else if (!candidate && impulseActive) {
            long duration = nowMs - impulseStartMs;
            boolean valid = !impulseRejected && duration >= MIN_IMPULSE_MS
                    && duration <= MAX_IMPULSE_MS;
            impulseActive = false;
            impulseRejected = false;
            if (valid) {
                outputSuppressedUntilMs = nowMs + OUTPUT_SUPPRESS_MS;
                if (listener != null) {
                    listener.onOutputSuppressed(outputSuppressedUntilMs);
                }
                onImpact(impulseStartMs, nowMs);
            }
        }
        return tick(nowMs);
    }

    /** Evaluates arbiter timeouts. Returns the action fired, if any. */
    public int tick(long nowMs) {
        if (state == STATE_COOLDOWN) {
            if (nowMs >= cooldownUntilMs) {
                state = STATE_IDLE;
            }
            return ACTION_NONE;
        }
        if (state == STATE_PENDING_1) {
            if (nowMs - firstImpactMs > MAX_INTER_IMPACT_MS) {
                // A lone tap: no action exists for it.
                state = STATE_IDLE;
            }
            return ACTION_NONE;
        }
        if (state == STATE_PENDING_2) {
            if (nowMs - secondImpactMs >= TRIPLE_WINDOW_MS) {
                fireDouble(nowMs);
                return ACTION_DOUBLE_TAP;
            }
        }
        return ACTION_NONE;
    }

    private void fireDouble(long nowMs) {
        state = STATE_COOLDOWN;
        cooldownUntilMs = nowMs + COOLDOWN_MS;
        lastDoubleTapMs = nowMs;
        if (listener != null) {
            listener.onDoubleTap();
        }
    }

    private void onImpact(long impactMs, long nowMs) {
        // A pending double whose window already expired fires
        // BEFORE this impact is processed — otherwise a late
        // third tap would swallow the double it follows.
        if (state == STATE_PENDING_2 && nowMs - secondImpactMs >= TRIPLE_WINDOW_MS) {
            fireDouble(nowMs);
        } else if (state == STATE_PENDING_1 && nowMs - firstImpactMs > MAX_INTER_IMPACT_MS) {
            state = STATE_IDLE;
        } else if (state == STATE_COOLDOWN && nowMs >= cooldownUntilMs) {
            state = STATE_IDLE;
        }
        if (state == STATE_COOLDOWN) {
            if (nowMs < cooldownUntilMs) {
                return;
            }
            state = STATE_IDLE;
        }
        if (state == STATE_IDLE) {
            state = STATE_PENDING_1;
            firstImpactMs = impactMs;
            return;
        }
        if (state == STATE_PENDING_1) {
            if (impactMs - firstImpactMs < MIN_INTER_IMPACT_MS) {
                return; // One bounce, not a second tap.
            }
            if (impactMs - firstImpactMs > MAX_INTER_IMPACT_MS) {
                // Too slow to be a double — restart as a first tap.
                firstImpactMs = impactMs;
                return;
            }
            state = STATE_PENDING_2;
            secondImpactMs = impactMs;
            return;
        }
        if (state == STATE_PENDING_2) {
            // Third impact inside the window: cancel OK, fire only BACK.
            state = STATE_COOLDOWN;
            cooldownUntilMs = nowMs + COOLDOWN_MS;
            if (listener != null) {
                listener.onTripleTap();
            }
        }
    }

    private boolean isCandidate(float rx, float ry, float rz, float residMag, long nowMs) {
        float tangential = (float) Math.sqrt(rx * rx + ry * ry);
        // v2.0.8: BOTH gates must pass. Either gate alone is what a
        // wave or a grip shift trips (7 Nov 2026 home test: phantom
        // OKs while moving the phone for the air-mouse).
        boolean accelGate = Math.abs(rz) >= MIN_REAR_ACCEL
                && Math.abs(rz) >= REAR_TANGENTIAL_RATIO * tangential;
        boolean jerkGate = jerk20ms(nowMs) >= JERK_THRESHOLD;
        return accelGate && jerkGate;
    }

    /** |residual now − residual ~20 ms ago| / elapsed seconds. */
    private float jerk20ms(long nowMs) {
        if (histCount < 2) {
            return 0f;
        }
        int latest = (histCount - 1) % HISTORY_SIZE;
        // Find the oldest sample within 25 ms that is at least 10 ms old.
        int best = -1;
        for (int i = 0; i < histCount && i < HISTORY_SIZE; i++) {
            int idx = (histCount - 1 - i + HISTORY_SIZE * 2) % HISTORY_SIZE;
            long dt = nowMs - histTime[idx];
            if (dt >= 10 && dt <= 25) {
                best = idx;
            } else if (dt > 25) {
                break;
            }
        }
        if (best < 0) {
            return 0f;
        }
        float dx = histRx[latest] - histRx[best];
        float dy = histRy[latest] - histRy[best];
        float dz = histRz[latest] - histRz[best];
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float dtSec = (nowMs - histTime[best]) / 1000f;
        if (dtSec <= 0f) {
            return 0f;
        }
        return dist / dtSec;
    }

    private void pushHistory(long nowMs, float gyroMag, float residMag,
                             float rx, float ry, float rz) {
        int idx = histCount % HISTORY_SIZE;
        histTime[idx] = nowMs;
        histGyro[idx] = gyroMag;
        histResid[idx] = residMag;
        histRx[idx] = rx;
        histRy[idx] = ry;
        histRz[idx] = rz;
        histCount++;
    }

    /** Pre-impact gyro RMS over the last 120 ms, EXCLUDING the
     * current sample: the newest sample is the impulse itself, and
     * counting it would let one spike push its own RMS over the
     * gate (a single 15 m/s^2 spike in a 21-sample window reads
     * 3.27 > 3.0). The gate measures the motion BEFORE the impact. */
    private float gyroRms(long nowMs) {
        float sumSq = 0f;
        int n = 0;
        for (int i = 1; i < histCount && i < HISTORY_SIZE; i++) {
            int idx = (histCount - 1 - i + HISTORY_SIZE * 2) % HISTORY_SIZE;
            if (nowMs - histTime[idx] > MOTION_WINDOW_MS) {
                break;
            }
            sumSq += histGyro[idx] * histGyro[idx];
            n++;
        }
        return n == 0 ? 0f : (float) Math.sqrt(sumSq / n);
    }

    /** Pre-impact residual-acceleration RMS, same exclusion as
     * {@link #gyroRms}: the impulse's own spike is not motion. */
    private float residualRms(long nowMs) {
        float sumSq = 0f;
        int n = 0;
        for (int i = 1; i < histCount && i < HISTORY_SIZE; i++) {
            int idx = (histCount - 1 - i + HISTORY_SIZE * 2) % HISTORY_SIZE;
            if (nowMs - histTime[idx] > MOTION_WINDOW_MS) {
                break;
            }
            sumSq += histResid[idx] * histResid[idx];
            n++;
        }
        return n == 0 ? 0f : (float) Math.sqrt(sumSq / n);
    }

    public void reset() {
        hasGravity = false;
        histCount = 0;
        impulseActive = false;
        impulseRejected = false;
        state = STATE_IDLE;
        firstImpactMs = -1;
        secondImpactMs = -1;
        cooldownUntilMs = -1;
        outputSuppressedUntilMs = -1;
        lastDoubleTapMs = -1;
    }
}
