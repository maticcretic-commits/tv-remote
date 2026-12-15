package com.niteshkumar.tvremote.direct;

/**
 * Edge-slider drag → key mapping (v1.5.0). Pure Java, no Android
 * classes, so it is desktop-tested.
 *
 * Dragging up sends "up" keys (volume up / channel up), dragging
 * down sends "down" keys. One key per THRESHOLD_DP of travel; the
 * leftover travel is kept, so slow drags still send every key
 * they earned and fast drags send several. A direction change
 * keeps the leftover — it is travel, not a position — so
 * wiggling the finger does not manufacture keys.
 */
public final class EdgeDragMapper {

    /** Travel in dp that earns one key press. */
    public static final float THRESHOLD_DP = 24f;

    private float pendingDp;

    /** Adds drag travel (negative = finger moved up) and returns
     * the number of keys earned: positive = up keys, negative =
     * down keys, zero = none yet. */
    public int addDelta(float dyDp) {
        pendingDp += dyDp;
        int keys = 0;
        while (pendingDp <= -THRESHOLD_DP) {
            keys++;
            pendingDp += THRESHOLD_DP;
        }
        while (pendingDp >= THRESHOLD_DP) {
            keys--;
            pendingDp -= THRESHOLD_DP;
        }
        return keys;
    }

    /** Finger lifted: forget leftover travel. */
    public void reset() {
        pendingDp = 0f;
    }

    public float pendingDp() {
        return pendingDp;
    }
}
