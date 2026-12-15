package com.niteshkumar.tvremote.direct;

/** Remote page layout math (v2.1.7). Pure Java, desktop-tested.
 * The centre height is FIXED at 216dp (LightGlassTheme:
 * the 192dp D-pad dish plus 12dp padding, and the numbers
 * keypad — 4 rows x 48dp circles + 3 x 8dp gaps — fits exactly the
 * same height), so switching modes never moves the rows below
 * and the Remote page fits one screen with no scrolling.
 * The keypad is 4 columns wide (rows 1–3: three digits + an
 * action key — Clear, keyboard, Enter; row 4: 0 centred between
 * two invisible placeholders) — 4 x 48 + 3 x 8 = 216dp, exactly
 * the D-pad dish width, so it still fits the centre.
 * The old 47%-of-usable-height rule (padHeightDp, 240-360dp)
 * was removed with the edge sliders in v2.1.5. */
public final class RemoteLayout {
    private RemoteLayout() {
    }

    /** Centre height in dp: the fixed 216dp from LightGlassTheme. */
    public static int centreHeightDp() {
        return LightGlassTheme.centreHeightDp();
    }
}
