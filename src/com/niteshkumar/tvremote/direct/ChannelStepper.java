package com.niteshkumar.tvremote.direct;

/**
 * Sequential channel slider state (v1.6.0, S3). Pure Java, no
 * Android classes, so it is desktop-tested.
 *
 * <p>The LEFT edge slider steps through the CURRENT list in order
 * (position 1 to N, clamped). While the finger drags, only the
 * thumb position updates. On release (or after ~200 ms idle) the
 * latest target is sent ONCE. One active channel transaction and
 * one coalesced pending target: an in-flight digit sequence is
 * finished intact, superseded pending targets are discarded, and
 * sequences are never interleaved or replayed after a reconnect
 * (invalidate() discards pending work when the session drops or
 * the profile/list changes). List scrolling never enters this
 * path — the slider is the only caller.</p>
 *
 * <p>Position is 1-based into the loaded channel list. The mapping
 * from position to the player's channel number lives in the UI
 * (effectiveNumber), not here: this class only owns ordering,
 * clamping and coalescing.</p>
 */
public final class ChannelStepper {

    /** Idle time after the last drag move before a settle commit. */
    public static final long SETTLE_MS = 200L;

    private int size;
    private int position;
    private Integer pending;
    private boolean inFlight;
    private long generation;

    public ChannelStepper() {
        this.size = 0;
        this.position = 0;
    }

    /** Binds a new list. Pending work is cancelled; the position is
     * clamped into the new range. An in-flight sequence is left to
     * the caller to finish or invalidate explicitly. */
    public void setList(int size, int startPosition) {
        this.size = Math.max(0, size);
        this.pending = null;
        if (this.size == 0) {
            this.position = 0;
        } else {
            this.position = clamp(startPosition);
        }
    }

    public void setPosition(int position) {
        if (size > 0) {
            this.position = clamp(position);
            this.pending = null;
        }
    }

    /** Position for a slider fraction: 0.0 (bottom) is position 1,
     * 1.0 (top) is position N. Dragging up raises the fraction, so
     * dragging up walks the list forward, matching the v1.5.0
     * channel-up direction. */
    public int positionForFraction(float fraction) {
        if (size <= 0) {
            return 0;
        }
        float f = Math.max(0f, Math.min(1f, fraction));
        return Math.round(f * (size - 1)) + 1;
    }

    /** Fraction for a position, for thumb rendering. */
    public float fractionForPosition(int pos) {
        if (size <= 1) {
            return 0.5f;
        }
        return (float) (clamp(pos) - 1) / (float) (size - 1);
    }

    /** Offers a drag target. Returns false when there is no list or
     * the target equals the current position (nothing to do);
     * otherwise the latest target replaces any pending one. */
    public boolean offer(int target) {
        if (size <= 0) {
            return false;
        }
        int clamped = clamp(target);
        if (clamped == position && !inFlight) {
            pending = null;
            return false;
        }
        pending = clamped;
        return true;
    }

    /** Commits the pending target once the finger has been idle for
     * SETTLE_MS. Returns the target position, or null. Marks the
     * transaction in-flight and advances the position. */
    public Integer settle(long nowMs, long lastMoveMs) {
        if (pending == null || inFlight) {
            return null;
        }
        if (nowMs - lastMoveMs < SETTLE_MS) {
            return null;
        }
        return beginPending();
    }

    /** Commits the pending target immediately (finger lifted).
     * Returns the target position, or null. */
    public Integer release() {
        if (pending == null || inFlight) {
            return null;
        }
        return beginPending();
    }

    private Integer beginPending() {
        Integer target = pending;
        pending = null;
        position = target;
        inFlight = true;
        return target;
    }

    /** The in-flight digit sequence finished (or was aborted by the
     * client, which reports it); the next pending target may run. */
    public void finish() {
        inFlight = false;
    }

    /** Discards a pending target without sending it. */
    public void cancelPending() {
        pending = null;
    }

    /** Session dropped / profile switched / reconnect: pending and
     * in-flight work is stale and must never be replayed. */
    public void invalidate() {
        generation++;
        pending = null;
        inFlight = false;
    }

    private int clamp(int pos) {
        if (pos < 1) {
            return 1;
        }
        if (pos > size) {
            return size;
        }
        return pos;
    }

    public int size() {
        return size;
    }

    public int position() {
        return position;
    }

    public Integer pending() {
        return pending;
    }

    public boolean inFlight() {
        return inFlight;
    }

    public long generation() {
        return generation;
    }
}
