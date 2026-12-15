package com.niteshkumar.tvremote.direct;

/** Channels grid geometry (v2.2.0; v2.0.8: two columns).
 * Pure Java, desktop-tested.
 * Two tiles per row (v2.0.8 — the 7 Nov 2026 home test: at three
 * columns the channel names were unreadable, so the grid trades a
 * column for bigger cards). The tile height is sized from the
 * content it must hold (v2.0.9): v2.0.8's 148dp was 8dp short of
 * the stack — 48dp top row + 52dp logo + 4dp margin + two lines
 * of 16sp name text + 12dp padding = 156dp — so two-line names
 * clipped at the bottom of the tile (8 Nov 2026 home test:
 * "channel icons name and options are hidden not able to see").
 * The height now grows with the system font scale, so enlarged
 * text never clips inside a tile. The grid recycles its tiles
 * (GridView), so — unlike the list fallback — it has no render
 * cap: every channel in the filtered set is reachable. */
public final class ChannelGrid {
    private ChannelGrid() {
    }

    /** Tiles per row, on every phone width. */
    public static final int COLUMNS = 2;
    /** Default tile height at font scale 1.0 — the full content
     * stack (see below) plus slack. */
    public static final int TILE_HEIGHT_DP = 160;
    /** Fixed part of the tile stack, dp: 6dp top + 6dp bottom
     * padding, the 48dp top row (number chip + star), the 52dp
     * logo, and the 4dp margin under the logo. */
    public static final int TILE_CONTENT_DP = 116;
    /** One line of the 16sp channel name, dp at font scale 1.0.
     * Two lines are budgeted (nameView maxLines is 2). */
    public static final int TILE_NAME_LINE_DP = 20;
    /** Name lines budgeted in the tile height. */
    public static final int TILE_NAME_LINES = 2;
    /** Slack so a name's descenders never touch the tile edge. */
    public static final int TILE_SLACK_DP = 4;

    /** Tile height in dp for the given font scale: the fixed
     * stack plus two name lines at the scaled line height, plus
     * slack. Never shrinks below the font-scale-1.0 height (a
     * small font scale must not cramp the tiles); grows with the
     * scale so two lines of 16sp text + the logo + the number
     * chip still fit. */
    public static int tileHeightDp(float fontScale) {
        float scale = Math.max(1.0f, fontScale);
        return TILE_CONTENT_DP
                + TILE_NAME_LINES * Math.round(TILE_NAME_LINE_DP * scale)
                + TILE_SLACK_DP;
    }

    /** Tile width in dp for a page of {@code screenWidthDp}: the
     * page's 16dp side padding on each side, minus one 8dp gap
     * between the two columns, split two ways. */
    public static int tileWidthDp(int screenWidthDp) {
        return (screenWidthDp - 32 - 8) / COLUMNS;
    }

    /** Count line: "<total> channels · <shown> shown". Shown is
     * the filtered count, so a search or a filter group reports
     * honestly instead of hiding behind the list's render cap. */
    public static String countText(int total, int shown) {
        return total + " channels \u00b7 " + shown + " shown";
    }
}
