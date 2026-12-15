package com.niteshkumar.tvremote.direct;

/** Guarded tab swipe (v2.2.0; v2.0.8: Tilt tab added; v2.1.0:
 * Channels tab removed — channels open as a full-screen list
 * from the Remote tab, so the pill is Remote / Mirror / Tilt /
 * Settings). Pure Java, desktop-tested.
 * The bottom pill is Remote / Mirror / Tilt / Settings, and
 * a horizontal drag across the page content moves one tab in
 * that order — but never from the D-pad area or the channel
 * search box (those own their own gestures). The guard itself
 * lives in MainActivity (it checks the touch against those
 * views' screen rects); this class is only the decision math
 * and the page order. */
public final class SwipeTabs {
    private SwipeTabs() {
    }

    /** Visual page order in the bottom pill. NOT the NavState
     * numeric order: PAGE_SETTINGS is 2 and PAGE_MIRROR is 3,
     * but the pill shows Mirror second and Settings last. */
    public static final int[] ORDER = {
            NavState.PAGE_REMOTE,
            NavState.PAGE_MIRROR,
            NavState.PAGE_TILT,
            NavState.PAGE_SETTINGS
    };

    /** A swipe is a horizontal drag of at least {@code minDistancePx}
     * that is clearly more horizontal than vertical (1.5x), so a
     * diagonal scroll or a slider nudge never switches tabs. */
    public static boolean shouldSwipe(float dx, float dy, float minDistancePx) {
        return Math.abs(dx) >= minDistancePx
                && Math.abs(dx) > Math.abs(dy) * 1.5f;
    }

    /** Swipe direction: +1 for a leftward drag (next tab),
     * -1 for a rightward drag (previous tab). */
    public static int direction(float dx) {
        return dx < 0 ? 1 : -1;
    }

    /** The page one step in {@code direction} from {@code current}
     * (+1 = next, -1 = previous). Stops at the ends — no wrap, so
     * a swipe off the last tab does nothing instead of jumping
     * back to Remote. An unknown current page stays put. */
    public static int nextPage(int current, int direction) {
        int at = -1;
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i] == current) {
                at = i;
                break;
            }
        }
        if (at < 0) {
            return current;
        }
        int next = at + direction;
        if (next < 0 || next >= ORDER.length) {
            return current;
        }
        return ORDER[next];
    }
}
