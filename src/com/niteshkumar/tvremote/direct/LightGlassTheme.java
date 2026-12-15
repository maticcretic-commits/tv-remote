package com.niteshkumar.tvremote.direct;

/**
 * Light-glass theme tokens + Remote geometry (v2.1.6).
 * Pure Java, no Android classes, so every value is covered by
 * the desktop test suite. The tokens are the synthesis midpoint
 * of the 11 Nov 2026 four-partner Round 2 (ChatGPT / DeepSeek /
 * Grok / Perplexity): the v2.1.5 light glass stays, but the
 * washed-out mid-greys are gone — near-white glass, deep-navy
 * text, vivid blue-violet concentrated on active controls only,
 * deep-blue shadows (never black). No blur anywhere — frost is
 * opacity, so the theme stays fast on a low-end phone.
 *
 * <p>Geometry is the reconciled 360x640dp budget (Perplexity's
 * table — the only partner arithmetic that adds up): status
 * inset 24 + pill 56 + mode 48 + centre 224 + playback 48 +
 * nav 56 + shortcuts 64 + bottom nav 56 + spacing 40 + nav
 * inset 24 = 640dp. The playback row's always-visible labels
 * add 16dp over the table in v2.1.6 — the responsive centre
 * absorbs it (centre 208dp at the 640 baseline, dish 200dp;
 * on taller phones the dish grows to its width cap). The
 * shortcuts row is always shown in v2.1.6 (it is part of the
 * 640 budget); the 680dp drop rule is retired.</p>
 *
 * <p>Dark navy tokens are kept here UNUSED, for a later
 * Settings "Dark room" switch (round verdict: light only this
 * pass, no theme toggle in this build). Do not delete them.</p>
 */
public final class LightGlassTheme {
    private LightGlassTheme() {
    }

    // ---- Light tokens (the live theme) ----

    /** Background top: pale ice-blue (v2.1.6: cooler + lighter
     * than v2.1.5's #EAF1F7). */
    public static final int BG_TOP = 0xFFEAF2FA;
    /** Background bottom: soft cool blue-grey. */
    public static final int BG_BOTTOM = 0xFFE6EEF8;
    /** Card fill: near-white at 96% opacity (v2.1.6: was white
     * at 88% — the grey read came from the fill, not the
     * palette). */
    public static final int CARD_FILL = 0xF5F9FBFF;
    /** Soft card fill (centre panel): white at 80%. */
    public static final int CARD_FILL_SOFT = 0xCCFFFFFF;
    /** Card border: 1dp, light blue-grey at 22% (Grok). */
    public static final int CARD_BORDER = 0x388AA0C8;
    /** Card corner radius. */
    public static final int CARD_RADIUS_DP = 24;
    /** Small card / field corner radius. */
    public static final int SMALL_RADIUS_DP = 20;
    /** Bottom-nav pill corner radius. */
    public static final int NAV_RADIUS_DP = 28;

    /** Active gradient, left to right: vivid blue -&gt; violet
     * (v2.1.6: deeper than v2.1.5's #2F6BFF/#5B4DFF/#7A3CFF,
     * Perplexity's stops 0/.55/1 through #5145FF). */
    public static final int GRADIENT_START = 0xFF385CFF;
    public static final int GRADIENT_MID = 0xFF5145FF;
    public static final int GRADIENT_END = 0xFF643BFF;

    /** Primary text: deep navy (v2.1.6: was #1B2433). */
    public static final int TEXT = 0xFF18243B;
    /** Secondary text: slate blue-grey. */
    public static final int SECONDARY = 0xFF485B75;
    /** Idle icon colour. */
    public static final int IDLE_ICON = 0xFF2A3A52;
    /** Sound captions (CH / VOL) and label text: deep navy. */
    public static final int LABEL_NAVY = 0xFF1A2A4A;
    /** Mute-on rose (the only red on the Remote page). */
    public static final int MUTE_ROSE = 0xFFE11D48;
    /** Not-connected / offline grey. */
    public static final int OFFLINE_GREY = 0xFF94A3B8;
    /** Connecting amber. */
    public static final int CONNECTING_AMBER = 0xFFF59E0B;
    /** Selected channel row. */
    public static final int SELECTED_ROW = 0xFFE8EEFF;

    /** 3D shadow colour: deep blue, NEVER black (v2.1.6 —
     * black shadows are what made v2.1.5 read muddy grey). */
    public static final int SHADOW_RGB = 0x26365A;
    /** 3D face gradient bottom stop (blue-grey, Perplexity). */
    public static final int FACE_BOTTOM = 0xFFBCCDE9;
    /** 3D face gradient middle stop. */
    public static final int FACE_MID = 0xFFEAF2FF;

    /** Decorative gradient circle, top-right (blue, ~28%). */
    public static final int ORB_TOP_RIGHT = 0x477EC8FF;
    /** Decorative gradient circle, bottom-left (violet, ~22%). */
    public static final int ORB_BOTTOM_LEFT = 0x38A78BFA;

    /** White glyph on a gradient disc. */
    public static final int ON_GRADIENT_TEXT = 0xFFFFFFFF;

    // ---- Dark tokens (UNUSED this pass — kept for a later
    // "Dark room" switch; the round verdict was light only) ----
    public static final int DARK_BG_TOP = 0xFF111C36;
    public static final int DARK_BG_BOTTOM = 0xFF070B16;
    public static final int DARK_CARD = 0xFF1A2438;
    public static final int DARK_TEXT = 0xFFF2F4F8;
    public static final int DARK_SECONDARY = 0xFF9AA4B2;
    public static final int DARK_GREEN = 0xFF2ECC71;

    // ---- 3D elevations (dp, v2.1.6 synthesis) ----
    /** D-pad dish elevation. */
    public static final int DISH_ELEVATION_DP = 8;
    /** OK disc elevation. */
    public static final int OK_ELEVATION_DP = 10;
    /** Ordinary circular buttons (sound / playback / nav row /
     * mode / shortcuts / numbers). */
    public static final int BUTTON_ELEVATION_DP = 5;
    /** Bottom-nav pill elevation. */
    public static final int NAV_ELEVATION_DP = 12;
    /** Top connection pill elevation. */
    public static final int TOP_PILL_ELEVATION_DP = 4;

    // ---- Remote geometry (dp) ----

    /** Top connection pill height. */
    public static final int TOP_PILL_DP = 56;
    /** Mode circles (D-pad / Numbers / Type) diameter. */
    public static final int MODE_DP = 48;
    /** Mode row height (the 48dp circles; labels live in
     * Recognition mode only). */
    public static final int MODE_ROW_DP = 48;
    /** D-pad dish diameter at the 640dp baseline. */
    public static final int DISH_DP = 216;
    /** Smallest dish on a short screen (ChatGPT's floor). */
    public static final int DISH_MIN_DP = 184;
    /** D-pad directional button diameter. */
    public static final int ARROW_DP = 56;
    /** D-pad OK disc diameter. */
    public static final int OK_DP = 64;
    /** Gap between the OK disc edge and an arrow's inner edge. */
    public static final int DPAD_GAP_DP = 6;
    /** Circular sound buttons (channel / volume) diameter. */
    public static final int SOUND_DP = 48;
    /** Playback row buttons diameter. */
    public static final int PLAYBACK_DP = 48;
    /** Playback row height (48dp buttons). The always-visible
     * labels below the buttons add PLAYBACK_LABEL_DP — counted
     * in fixedRowsDp, absorbed by the centre (see the class
     * note). */
    public static final int PLAYBACK_ROW_DP = 48;
    /** Playback label line height (12sp labels, Mute 11sp):
     * the always-visible labels under the playback circles. */
    public static final int PLAYBACK_LABEL_DP = 16;
    /** Nav row (Back / Home / Menu) buttons diameter. */
    public static final int NAV_ROW_DP = 52;
    /** Nav row height (52dp buttons + 4dp). Nav labels show
     * only in Recognition mode, so they are NOT counted in
     * the fixed rows — on a 640dp screen Recognition mode
     * scrolls ~15dp; on taller phones it fits. */
    public static final int NAV_ROW_HEIGHT_DP = 56;
    /** Shortcut tiles diameter (v2.1.6: 48dp — the row is
     * 64dp tall with the 11sp label below the tile). */
    public static final int SHORTCUT_DP = 48;
    /** Shortcuts row height (52dp tiles + labels below). */
    public static final int SHORTCUT_ROW_DP = 64;
    /** Shortcut label wrap width: 60dp holds "SmartTube" at
     * 11sp without clipping (v2.1.5 clipped it to "Smar"). */
    public static final int SHORTCUT_LABEL_WIDTH_DP = 60;
    /** Bottom-nav pill height (52dp targets + 2dp padding). */
    public static final int NAV_PILL_DP = 56;
    /** Bottom-nav selected gradient disc diameter. */
    public static final int NAV_DISC_DP = 44;
    /** Numbers keypad circles diameter (4 rows must fit the
     * 224dp centre: 4 x 48 + 3 x 8 gaps = 216). */
    public static final int NUMBER_DP = 48;
    /** Numbers keypad gap. */
    public static final int NUMBER_GAP_DP = 8;
    /** Centre panel padding (dish 216 + 2 x 4 = 224). */
    public static final int CENTRE_PADDING_DP = 4;
    /** Vertical gap between Remote stack rows (baseline). */
    public static final int STACK_GAP_DP = 8;
    /** Largest row gap on a tall screen (surplus goes to the
     * gaps after the dish hits its width cap). */
    public static final int STACK_GAP_MAX_DP = 20;
    /** Minimum touch target (never shrink below this). */
    public static final int MIN_TARGET_DP = 48;
    /** Remote page side padding (buildRemotePage root). */
    public static final int ROOT_PAD_DP = 16;
    /** Gap between a sound column and the pad. */
    public static final int SOUND_COLUMN_GAP_DP = 8;
    /** System status inset in the 640dp budget. */
    public static final int STATUS_INSET_DP = 24;
    /** System navigation inset in the 640dp budget. */
    public static final int NAV_INSET_DP = 24;

    /** Centre panel height at the 640dp baseline: the D-pad
     * dish plus padding. The numbers keypad fits exactly the
     * same height (4 x 48dp circles + 3 x 8dp gaps = 216dp),
     * so switching modes never moves the rows below it (stable
     * geometry). */
    public static int centreHeightDp() {
        return DISH_DP + 2 * CENTRE_PADDING_DP;
    }

    /** Distance from the D-pad centre to an arrow button's
     * centre: OK radius + gap + arrow radius. */
    public static int arrowCentreOffsetDp() {
        return OK_DP / 2 + DPAD_GAP_DP + ARROW_DP / 2;
    }

    /** Numbers keypad total height: 4 rows of circles plus gaps. */
    public static int numbersHeightDp() {
        return 4 * NUMBER_DP + 3 * NUMBER_GAP_DP;
    }

    /** Numbers keypad total width (v2.1.7): 4 columns of circles
     * plus gaps — 4 x 48 + 3 x 8 = 216dp, exactly the D-pad dish
     * width, so the 4-column keypad still fits the centre. */
    public static int numbersWidthDp() {
        return 4 * NUMBER_DP + 3 * NUMBER_GAP_DP;
    }

    /** Fixed Remote rows (everything except the centre):
     * top pill + mode row + playback row (buttons + its
     * always-visible labels) + nav row + the shortcuts row
     * when shown. */
    public static int fixedRowsDp(boolean showShortcuts) {
        int rows = TOP_PILL_DP + MODE_ROW_DP + PLAYBACK_ROW_DP + PLAYBACK_LABEL_DP
                + NAV_ROW_HEIGHT_DP;
        if (showShortcuts) {
            rows += SHORTCUT_ROW_DP;
        }
        return rows;
    }

    /** Number of gaps between the Remote stack rows. */
    public static int rowGaps(boolean showShortcuts) {
        return showShortcuts ? 5 : 4;
    }

    /** Widest D-pad dish that fits this screen width: the row
     * is root padding (16dp each side) + sound column (48dp)
     * + gap (8dp) + dish + gap (8dp) + sound column (48dp)
     * + root padding — the centre panel has no horizontal
     * padding in v2.1.6, so the columns sit flush to its
     * edges. On a 360dp phone this is exactly 216dp (the
     * baseline dish); on a 411dp phone, 267dp. */
    public static int dishMaxForWidth(int screenWidthDp) {
        return screenWidthDp - 2 * ROOT_PAD_DP
                - 2 * SOUND_DP - 2 * SOUND_COLUMN_GAP_DP;
    }

    /** D-pad dish diameter for a centre of this height on a
     * screen this wide: as large as the centre and the width
     * allow, never below the 184dp floor (or the width cap on
     * a very narrow phone). */
    public static int dishFor(int centreDp, int screenWidthDp) {
        int widthCap = dishMaxForWidth(screenWidthDp);
        int dish = Math.min(centreDp - 2 * CENTRE_PADDING_DP, widthCap);
        int floor = Math.min(DISH_MIN_DP, widthCap);
        return Math.max(floor, dish);
    }

    /** Responsive Remote layout for one usable height and
     * screen width. The centre takes the surplus after the
     * fixed rows and the baseline gaps; once the dish hits
     * its width cap the gaps grow (to 20dp each) and any
     * remaining surplus stays inside the centre card with
     * the D-pad centred — never as blank space below the
     * stack. */
    public static final class Layout {
        /** Centre panel height in dp. */
        public final int centreDp;
        /** Gap between stack rows in dp. */
        public final int gapDp;
        /** D-pad dish diameter in dp. */
        public final int dishDp;

        Layout(int centreDp, int gapDp, int dishDp) {
            this.centreDp = centreDp;
            this.gapDp = gapDp;
            this.dishDp = dishDp;
        }
    }

    public static Layout layoutForUsable(int usableHeightDp,
                                         boolean showShortcuts, int screenWidthDp) {
        int rows = fixedRowsDp(showShortcuts);
        int gaps = rowGaps(showShortcuts);
        int gap = STACK_GAP_DP;
        int centre = usableHeightDp - rows - gaps * gap;
        int dishMax = dishMaxForWidth(screenWidthDp);
        int centreMax = dishMax + 2 * CENTRE_PADDING_DP;
        if (centre > centreMax) {
            int extra = centre - centreMax;
            int grow = Math.min(extra, gaps * (STACK_GAP_MAX_DP - STACK_GAP_DP));
            gap += grow / gaps;
            centre = usableHeightDp - rows - gaps * gap;
        }
        // Floor: the dish never shrinks below 184dp (or the
        // width cap on a very narrow phone). The old clamp to
        // centreHeightDp (224dp) is gone — it forced a 16dp
        // overflow at the 640 baseline once the playback
        // labels were counted. The numbers keypad shrinks its
        // buttons to fit a short centre instead (see
        // MainActivity.numberButtonDpFor).
        int centreFloor = Math.min(DISH_MIN_DP, dishMaxForWidth(screenWidthDp))
                + 2 * CENTRE_PADDING_DP;
        if (centre < centreFloor) {
            centre = centreFloor;
        }
        return new Layout(centre, gap, dishFor(centre, screenWidthDp));
    }

    /**
     * The reconciled 640dp budget (Perplexity's table): status
     * inset + pill + mode + centre + playback + nav +
     * shortcuts + bottom nav + spacing + nav inset. The
     * playback row's always-visible labels add 16dp over
     * this in v2.1.6 — the responsive centre absorbs it.
     */
    public static int budget640Dp() {
        return STATUS_INSET_DP + TOP_PILL_DP + MODE_ROW_DP + centreHeightDp()
                + PLAYBACK_ROW_DP + NAV_ROW_HEIGHT_DP + SHORTCUT_ROW_DP
                + NAV_PILL_DP + rowGaps(true) * STACK_GAP_DP + NAV_INSET_DP;
    }

    /** Fixed Remote first-screen stack height in dp (top pill,
     * mode row, centre, playback row, nav row, shortcuts row,
     * gaps) at the 640dp baseline. The Now Playing card is gone
     * in v2.1.6 (its transport actions live in the playback
     * row), so there is no 44dp header in this sum any more.
     * The playback labels' 16dp are NOT in this baseline sum —
     * the responsive centre absorbs them (see
     * layoutForUsable), so the baseline total stays 536dp
     * and budget640Dp stays 640dp. */
    public static int remoteStackHeightDp() {
        int rows = TOP_PILL_DP
                + MODE_ROW_DP
                + centreHeightDp()
                + PLAYBACK_ROW_DP
                + NAV_ROW_HEIGHT_DP
                + SHORTCUT_ROW_DP;
        return rows + rowGaps(true) * STACK_GAP_DP;
    }

    /** Does the fixed Remote stack fit this usable height with
     * no scrolling? The shortcuts row is always shown in
     * v2.1.6 (it is part of the 640dp budget); the old 680dp
     * drop rule is retired. */
    public static boolean fitsOneScreen(int usableHeightDp) {
        return remoteStackHeightDp() <= usableHeightDp;
    }

    /** The three active-gradient stops, in order. */
    public static int[] gradientStops() {
        return new int[]{GRADIENT_START, GRADIENT_MID, GRADIENT_END};
    }

    /** Connection bead colour for a link state: 0 = offline,
     * 1 = connecting, 2 = connected, 3 = identity rejected. */
    public static int beadColour(int linkState) {
        if (linkState == 2) {
            return GRADIENT_START;
        }
        if (linkState == 1) {
            return CONNECTING_AMBER;
        }
        if (linkState == 3) {
            return MUTE_ROSE;
        }
        return OFFLINE_GREY;
    }

    // ---- Shortcut brand artwork ----

    /**
     * Bundled brand PNG resource name for a shortcut slot, or
     * null when the slot has no bundled mark (stylised tile or
     * monogram fallback). The PNGs live in res/drawable-nodpi
     * as brand_&lt;name&gt;.png and come ONLY from Simple Icons
     * (CC0 1.0 Universal). The phone's own launcher icons
     * (PackageManager) are tried first at runtime; the bundled
     * PNG is the fallback. Prime Video, SmartTube, OwnTV and
     * CocoFlix have NO Simple Icons mark — they use the
     * code-drawn brand tile (see brandTileColor), never a
     * verbatim lift from the web and never a generic symbol.
     * Sources are recorded in assets/brand-sources.txt.
     */
    public static String brandDrawableName(String slotId) {
        if (slotId == null) {
            return null;
        }
        if (slotId.equals("youtube")) {
            return "brand_youtube";
        }
        if (slotId.equals("netflix")) {
            return "brand_netflix";
        }
        return null;
    }

    /**
     * Brand colour for a slot's code-drawn stylised tile
     * (v2.1.6): the app's own colour with a white glyph
     * drawn in code (DeepSeek's sketches, adopted by the
     * round). Returns 0 when the slot has no stylised tile.
     * These are colour approximations for a personal-use
     * tile, not lifted artwork.
     */
    public static int brandTileColor(String slotId) {
        if (slotId == null) {
            return 0;
        }
        if (slotId.equals("prime")) {
            return 0xFF00A8E1; // Prime Video blue
        }
        if (slotId.equals("smarttube_beta")) {
            return 0xFFE62117; // SmartTube red
        }
        if (slotId.equals("owntv")) {
            return 0xFFFF6D00; // OwnTV orange
        }
        if (slotId.equals("cocoflix")) {
            return 0xFF1DB954; // CocoFlix green
        }
        return 0;
    }

    /** True when the slot has a code-drawn stylised brand tile. */
    public static boolean hasBrandTile(String slotId) {
        return brandTileColor(slotId) != 0;
    }

    /**
     * Phone-side package whose installed launcher icon may
     * stand in for a slot's TV package (the TV package itself
     * is almost never installed on the phone). Null means no
     * phone alias — try the slot's own package only. The
     * PackageManager lookup is tried first at runtime; the
     * bundled brand PNG / stylised tile is the fallback.
     */
    public static String phonePackageFor(String slotId) {
        if (slotId == null) {
            return null;
        }
        if (slotId.equals("youtube")) {
            return "com.google.android.youtube";
        }
        if (slotId.equals("prime")) {
            // Phone Prime Video shares the TV package name.
            return "com.amazon.avod.thirdpartyclient";
        }
        return null;
    }

    /**
     * Ordered PackageManager candidates for a slot's real
     * launcher icon: the slot's own (TV) package first, then
     * its phone alias, then any known sibling package. The
     * caller tries the launcher-activity icon first for each,
     * then getApplicationIcon(). An empty array means the
     * package is unknown (CocoFlix — read it off the stick
     * in Settings) and the tile falls straight to the
     * stylised brand tile. The manifest's &lt;queries&gt;
     * entries must list every package here (see the test).
     */
    public static String[] iconCandidatePackages(String slotId) {
        if (slotId == null) {
            return new String[0];
        }
        if (slotId.equals("youtube")) {
            return new String[]{
                "com.google.android.youtube.tv",
                "com.google.android.youtube"};
        }
        if (slotId.equals("prime")) {
            return new String[]{"com.amazon.avod.thirdpartyclient"};
        }
        if (slotId.equals("smarttube_beta")) {
            return new String[]{"org.smarttube.beta", "org.smarttube.stable"};
        }
        if (slotId.equals("owntv")) {
            return new String[]{"tv.own.owntv"};
        }
        if (slotId.equals("netflix")) {
            return new String[]{"com.netflix.mediaclient", "com.netflix.ninja"};
        }
        return new String[0];
    }

    /** First-run coach marks: the three marks shown once
     * (OK disc, volume circles, mode circles). */
    public static final String[] COACH_MARKS = {
        "OK — the centre disc confirms",
        "Volume — the right-hand circles",
        "Modes — the three circles above the pad switch D-pad, Numbers and Type"
    };
}
