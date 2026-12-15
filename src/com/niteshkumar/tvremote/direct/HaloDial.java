package com.niteshkumar.tvremote.direct;

/** Halo-Dial logo geometry (v2.2.0). Pure Java, desktop-tested.
 * The approved logo: a ring with four directional notches, a
 * raised central OK disc, and a small green light at the centre
 * — the remote's D-pad, drawn as a mark. All sizes are fractions
 * of the view's half-size, so the same geometry draws the 32dp
 * header logo and the launcher icon. The Canvas drawing lives in
 * HaloDialView; this class is only the fractions, so the
 * proportions are covered by the desktop test suite. */
public final class HaloDial {
    private HaloDial() {
    }

    /** Outer ring radius, as a fraction of the half-size. */
    public static final float RING_RADIUS = 0.46f;
    /** Ring stroke width, as a fraction of the half-size. */
    public static final float RING_STROKE = 0.055f;
    /** Directional notch: width and length, as fractions of the
     * half-size. Four notches, at up / right / down / left. */
    public static final float NOTCH_WIDTH = 0.10f;
    public static final float NOTCH_LENGTH = 0.13f;
    /** Raised central OK disc radius, as a fraction of the
     * half-size. */
    public static final float OK_RADIUS = 0.30f;
    /** Green centre light radius, as a fraction of the half-size. */
    public static final float DOT_RADIUS = 0.085f;

    /** Notch angles in degrees: up, right, down, left. */
    public static float[] notchAngles() {
        return new float[]{-90f, 0f, 90f, 180f};
    }

    /** Sanity: the parts nest — dot inside the OK disc, OK disc
     * inside the ring, ring inside the view. The ring stroke is
     * centred on the ring radius, so only HALF of it extends
     * past the radius (RING_RADIUS + RING_STROKE / 2). */
    public static boolean proportionsNest() {
        return DOT_RADIUS > 0
                && DOT_RADIUS < OK_RADIUS
                && OK_RADIUS + RING_STROKE < RING_RADIUS
                && RING_RADIUS + RING_STROKE / 2f < 0.5f
                && NOTCH_LENGTH > 0
                && NOTCH_LENGTH < RING_RADIUS;
    }
}
