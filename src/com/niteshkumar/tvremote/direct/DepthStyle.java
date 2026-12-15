package com.niteshkumar.tvremote.direct;

/** Shared 3D depth system (v2.2.0, HD pass v2.1.6). Pure Java,
 * desktop-tested. One elevation scale for the whole app: resting
 * 2dp, pressed 0dp (the shadow disappears and the face darkens,
 * so the surface reads as dipped), selected 4dp, important 5dp.
 * The drawable (DepthDrawable) turns these numbers into shadow
 * layers + a top sheen; this class is only the math, so it can
 * be unit-tested without an Android runtime. Colours are never
 * baked in here — the caller passes the fill in.
 *
 * <p>v2.1.6 (Round 2 synthesis): the v2.1.5 depth read flat on
 * the phone because the shadows were black at tiny alpha
 * (12/28) and the face gradient was a 10% lighten. The HD
 * recipe replaces them: deep-blue shadows (#26365A) with a
 * contact layer + an ambient layer + a soft layer, alphas
 * growing with elevation (contact = min(80, 40 + 3&times;e),
 * ambient = 4/5 of contact, soft = 1/3 of contact — e.g.
 * 64/51/21 at 8dp, 52/41/17 at 4dp), a three-stop face
 * gradient (white -&gt; fill -&gt; darker blue-grey), a 45%-alpha
 * gloss over the top quarter, a white upper rim and a darker
 * lower bevel. The old shadowAlphas/shadowOffsetDp methods
 * stay for compatibility; DepthDrawable now uses the HD
 * methods.</p> */
public final class DepthStyle {
    private DepthStyle() {
    }

    /** Resting elevation: every button, chip, card and pill sits
     * 2dp above the surface it floats on. */
    public static final int RESTING_DP = 2;
    /** Pressed elevation: the shadow is gone while the finger is
     * down — the surface dips under the press. */
    public static final int PRESSED_DP = 0;
    /** Selected elevation: a selected chip / nav button / tile
     * lifts to 4dp, so "on" reads as raised, not just recoloured. */
    public static final int SELECTED_DP = 4;
    /** Important elevation: the one primary action on a card
     * (Pair, Connect, Confirm code) lifts to 5dp. */
    public static final int IMPORTANT_DP = 5;

    /** Top-sheen alpha (0-255) of the bevel highlight: a white
     * wash over the top of the face, fading to transparent. */
    public static final int SHEEN_ALPHA = 36;

    /** HD gloss alpha (0-255): the upper-quarter white gloss
     * (45% white, Perplexity's recipe). */
    public static final int GLOSS_ALPHA = 115;
    /** HD gloss extent: the gloss covers the top quarter of
     * the face. */
    public static final float GLOSS_FRACTION = 0.25f;
    /** HD upper-rim alpha: the 1dp white highlight along the
     * top edge (80% white). */
    public static final int RIM_ALPHA = 204;
    /** HD lower-rim colour: 1dp blue-grey line along the
     * bottom edge (#839BC0 at 40%). */
    public static final int RIM_LOWER_ARGB = 0x66839BC0;
    /** HD shadow colour (RGB, no alpha): deep blue, never black. */
    public static final int HD_SHADOW_RGB = 0x26365A;
    /** HD face-gradient bottom stop (blue-grey). */
    public static final int FACE_BOTTOM_ARGB = 0xFFBCCDE9;
    /** HD face-gradient middle stop. */
    public static final int FACE_MID_ARGB = 0xFFEAF2FF;

    /** Shadow layers, strongest first. Each entry is the alpha
     * (0-255) of one offset rounded-rect layer. Three layers at
     * low alpha read as a soft shadow without a blur pass, which
     * keeps the draw cheap on a low-end phone. */
    public static int[] shadowAlphas(int elevationDp) {
        if (elevationDp <= 0) {
            return new int[]{0, 0, 0};
        }
        int base = Math.min(28, 6 + elevationDp * 3);
        return new int[]{base, base * 2 / 3, base / 3};
    }

    /** Vertical offset (dp) of shadow layer {@code layer} (0 is
     * the strongest) for the given elevation. Deeper layers sit
     * further down, so the shadow softens away from the surface. */
    public static float shadowOffsetDp(int elevationDp, int layer) {
        if (elevationDp <= 0) {
            return 0f;
        }
        return elevationDp * (0.35f + 0.25f * layer);
    }

    /** Darkens an ARGB colour by {@code factor} (0 = unchanged,
     * 1 = black). Alpha is preserved. */
    public static int darken(int argb, float factor) {
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        float keep = Math.max(0f, Math.min(1f, 1f - factor));
        return (a << 24)
                | (Math.round(r * keep) << 16)
                | (Math.round(g * keep) << 8)
                | Math.round(b * keep);
    }

    /** Lightens an ARGB colour by {@code factor} (0 = unchanged,
     * 1 = white). Alpha is preserved. */
    public static int lighten(int argb, float factor) {
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        float f = Math.max(0f, Math.min(1f, factor));
        return (a << 24)
                | (Math.round(r + (255 - r) * f) << 16)
                | (Math.round(g + (255 - g) * f) << 8)
                | Math.round(b + (255 - b) * f);
    }

    /** Top of the face gradient: the fill lightened so the surface
     * reads as lit from above. */
    public static int gradientTop(int argb) {
        return lighten(argb, 0.10f);
    }

    /** Mixes two ARGB colours: {@code t} = 0 returns {@code a},
     * 1 returns {@code b}. Alpha is mixed too. */
    public static int mix(int a, int b, float t) {
        float f = Math.max(0f, Math.min(1f, t));
        int aa = (a >> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >> 24) & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * f) << 24)
                | (Math.round(ar + (br - ar) * f) << 16)
                | (Math.round(ag + (bg - ag) * f) << 8)
                | Math.round(ab + (bb - ab) * f);
    }

    /** Darkens an ARGB colour and shifts it toward blue-grey,
     * so the bottom of a face reads as a shaded blue surface
     * instead of a neutral grey. */
    public static int blueDarken(int argb) {
        return mix(darken(argb, 0.14f), FACE_BOTTOM_ARGB, 0.30f);
    }

    /** HD face gradient stops for a single-fill surface:
     * white-ish top, the fill in the middle, a darker
     * blue-grey bottom (stops 0 / .45 / 1). The top is the
     * fill lightened hard so the surface reads as lit from
     * above; the bottom is the fill darkened toward
     * blue-grey so the edge reads. */
    public static int[] faceStops(int argb) {
        return new int[]{lighten(argb, 0.45f), argb, blueDarken(argb)};
    }

    /** HD shadow layers (v2.1.6), strongest first: contact,
     * ambient, soft. Alphas grow with elevation so the 8-12dp
     * surfaces (dish, OK, bottom nav) cast visibly more than
     * the 2dp resting surfaces — the v2.1.5 alphas (max 28)
     * were too faint to read on the phone. contact =
     * min(80, 40 + 3&times;elevation); ambient = 4/5 of
     * contact; soft = 1/3 of contact (64/51/21 at 8dp,
     * 52/41/17 at 4dp, 46/36/15 at 2dp). */
    public static int[] shadowAlphasHd(int elevationDp) {
        if (elevationDp <= 0) {
            return new int[]{0, 0, 0};
        }
        int contact = Math.min(80, 40 + elevationDp * 3);
        return new int[]{contact, contact * 4 / 5, contact / 3};
    }

    /** HD vertical offset (dp) of shadow layer {@code layer}
     * (0 = contact, 1 = ambient, 2 = soft): 2dp / 6dp / 10dp.
     * The shadow sits below and slightly right of the face —
     * the light source is top-left, fixed across the screen. */
    public static float shadowOffsetDpHd(int elevationDp, int layer) {
        if (elevationDp <= 0) {
            return 0f;
        }
        return 2f + 4f * layer;
    }

    /** HD horizontal offset (dp) of shadow layer {@code layer}:
     * 1dp / 2dp / 3dp to the right, so the shadow reads as
     * cast down-right from a top-left light. */
    public static float shadowDxDpHd(int elevationDp, int layer) {
        if (elevationDp <= 0) {
            return 0f;
        }
        return 1f + layer;
    }

    /** Pressed face: the fill darkened, so the dip reads even
     * where the shadow is gone. */
    public static int pressedFill(int argb) {
        return darken(argb, 0.12f);
    }

    /** Pressed gradient face: every stop darkened by the same
     * pressed factor, so the gradient keeps its hue while it dips. */
    public static int[] pressedStops(int[] stops) {
        int[] out = new int[stops.length];
        for (int i = 0; i < stops.length; i++) {
            out[i] = pressedFill(stops[i]);
        }
        return out;
    }

    /** Disabled gradient face: every stop darkened hard, so a
     * greyed control never reads as tappable. */
    public static int[] disabledStops(int[] stops) {
        int[] out = new int[stops.length];
        for (int i = 0; i < stops.length; i++) {
            out[i] = disabledFill(stops[i]);
        }
        return out;
    }

    /** Disabled face: the fill darkened hard, so a greyed control
     * never reads as tappable. */
    public static int disabledFill(int argb) {
        return darken(argb, 0.40f);
    }
}
