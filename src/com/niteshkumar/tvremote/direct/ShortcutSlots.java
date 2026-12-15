package com.niteshkumar.tvremote.direct;

import java.util.ArrayList;
import java.util.List;

/**
 * App-shortcut slot definitions (v1.6.0). Pure Java, no Android
 * classes, so the defaults are desktop-tested.
 *
 * <p>The five TILES on the Remote page are icon-only glyphs (no
 * visible text); the names below exist only for Settings editing
 * and for screen-reader descriptions. v2.1.5 changed the tile
 * artwork chain (PackageManager launcher icon first, then a
 * bundled Simple Icons CC0 PNG, then the Material Symbol, then
 * a monogram) — the "no brand fills" rule below described the
 * v1.6.0 tiles and is superseded for the artwork chain; the
 * launch values, tile order, colours and homeVerified flags in
 * this file are unchanged. Tile glyphs are Google
 * Material Symbols (outlined, Apache 2.0) from the icon pack
 * Nitesh supplied (remote-icons-hd, 60 glyphs); only names in
 * {@link #MATERIAL_ICONS} — verified against that pack's
 * inventory — may be used, and the final mapping is recorded in
 * the v1.6.0 build report. Each tile pairs a DISTINCT glyph
 * silhouette with a MUTED accent colour on a dark glass tile:
 * no brand fills, no white triangle inside a red rounded
 * rectangle, no brand-logo reconstruction of any kind. The
 * launcher icon is unchanged.</p>
 *
 * <p>v2.1.7 launch-value update (13 Nov 2026): two defaults
 * changed — OwnTV's candidate went from the market:// form
 * (which the stick routes to Aptoide, which opens with a retry
 * screen because OwnTV is not on the Play Store) to the
 * intent: form that launches the package's launcher activity
 * directly with no store involved; Netflix's link went from
 * https://www.netflix.com/title (no title ID — not a real
 * page) to the root https://www.netflix.com/, and its slot
 * gained the package com.netflix.ninja (the documented
 * Android TV Netflix package, already in the manifest
 * &lt;queries&gt;). Both new values are UNPROVEN on Nitesh's
 * stick until a home test — the home test decides. YouTube,
 * SmartTube Beta, Prime Video, Hotstar and CocoFlix are
 * unchanged. A one-time migration in CertStore moves stored
 * values that still equal the OLD defaults to the new ones;
 * a value the user typed themselves is never overwritten.</p>
 *
 * <p>Launch values are UNCHANGED from v1.5.1 (S5) except for
 * the v2.1.7 changes above: the exact working values for
 * YouTube and SmartTube Beta are preserved from code; no
 * other value was changed, guessed, or given a fallback.
 * {@code homeVerified} marks only the two tiles with home
 * evidence that they open on Nitesh's stick; every other
 * tile is labelled "not verified on this TV" in Details and in
 * its launch log line. A successful socket send is not launch
 * confirmation.</p>
 *
 * <p>Package names are the VERIFIED identifiers from the design
 * research (RESEARCH-DESIGN-2026-10-30.md). A bare package name
 * is NOT a reliable launch value — Home Assistant's current docs
 * say launching by application ID "currently doesn't work
 * reliably for many apps due to a Google Play Store change".
 * Package values stay editable per slot so a wrong value is a
 * settings fix, not a rebuild.</p>
 *
 * <p>CocoFlix: UNVERIFIED. Its slot ships EMPTY (no package, no
 * link); the promo-site claim com.cocoflix.tv.android is
 * deliberately NOT in this file or in the app. The user reads
 * the exact package on the stick (Settings &rarr; Apps &rarr;
 * CocoFlix) and types it in.</p>
 *
 * <p>Netflix and Hotstar are NOT tiles in v1.6.0, but they stay
 * reachable as editable slots 6 and 7 in Settings — Netflix
 * with its v2.1.7 root link and the com.netflix.ninja package,
 * Hotstar with its v1.2.0 link value and no package; they are
 * not silently dropped.</p>
 */
public final class ShortcutSlots {

    private ShortcutSlots() {
    }

    /** The 60 Material Symbol names in the supplied icon pack
     * (remote-icons-hd/remote-only/icons-svg). Verified against
     * the pack inventory on 31 Oct 2026; a tile icon outside
     * this set is a build error (checked by a desktop test). */
    public static final String[] MATERIAL_ICONS = {
        "add", "apps", "arrow_back", "bluetooth", "cast",
        "cast_connected", "check", "chevron_left", "chevron_right",
        "close", "closed_caption", "connected_tv", "devices",
        "expand_less", "expand_more", "fast_forward", "fast_rewind",
        "favorite", "help", "home", "info", "input", "keyboard",
        "keyboard_arrow_down", "keyboard_arrow_left",
        "keyboard_arrow_right", "keyboard_arrow_up", "keyboard_voice",
        "language", "live_tv", "lock", "menu", "mic", "more_horiz",
        "notifications", "pause", "play_arrow", "playlist_play",
        "power_settings_new", "refresh", "remove", "repeat",
        "screen_share", "search", "settings", "settings_remote",
        "share", "shuffle", "signal_wifi_4_bar", "skip_next",
        "skip_previous", "star", "subtitles", "touch_app", "tv",
        "volume_down", "volume_mute", "volume_off", "volume_up",
        "wifi"
    };

    public static boolean isKnownMaterialIcon(String name) {
        if (name == null) {
            return false;
        }
        for (String known : MATERIAL_ICONS) {
            if (known.equals(name)) {
                return true;
            }
        }
        return false;
    }

    public static final class Slot {
        public final String id;
        public final String name;
        public final String packageName;
        public final String defaultLink;
        /** Material Symbol name from {@link #MATERIAL_ICONS}. */
        public final String materialIcon;
        /** Drawable resource name holding the white PNG of the icon. */
        public final String iconDrawable;
        /** Muted accent colour for the glyph on a dark glass tile. */
        public final int tileColor;
        public final boolean tile;
        /** Home evidence that this tile opens on Nitesh's stick. */
        public final boolean homeVerified;

        Slot(String id, String name, String packageName, String defaultLink,
             String materialIcon, String iconDrawable, int tileColor,
             boolean tile, boolean homeVerified) {
            this.id = id;
            this.name = name;
            this.packageName = packageName;
            this.defaultLink = defaultLink;
            this.materialIcon = materialIcon;
            this.iconDrawable = iconDrawable;
            this.tileColor = tileColor;
            this.tile = tile;
            this.homeVerified = homeVerified;
        }
    }

    /** Editable alternative package for the SmartTube slot. */
    public static final String SMARTTUBE_STABLE_PACKAGE = "org.smarttube.stable";

    public static final String YOUTUBE = "youtube";
    public static final String PRIME = "prime";
    public static final String SMARTTUBE_BETA = "smarttube_beta";
    public static final String OWNTV = "owntv";
    public static final String COCOFLIX = "cocoflix";
    public static final String NETFLIX = "netflix";
    public static final String HOTSTAR = "hotstar";

    /**
     * Candidate launch value for OwnTV when the user turns its
     * launch on in Settings. NOT established to work: the bare
     * package value tv.own.owntv was REJECTED on Nitesh's stick
     * (30 Oct 2026: connection reset, TV back at Home, nothing
     * open), and the market:// form that replaced it (v1.6.0)
     * is routed by the stick to Aptoide, which opens with a
     * retry screen because OwnTV is not on the Play Store
     * (13 Nov 2026). This intent: form (v2.1.7) is the
     * standard Android intent URI to launch a package's
     * launcher activity directly, with no store involved —
     * but whether the TV's remote service resolves intent:
     * URIs is UNPROVEN: a home-test candidate only, never
     * presented as working. If it errors, the existing
     * logging names the value. OwnTV launch stays OFF by
     * default (see CertStore.owntvLaunchEnabled()).
     */
    public static final String OWNTV_LAUNCH_CANDIDATE =
            "intent:#Intent;action=android.intent.action.MAIN;"
                    + "category=android.intent.category.LAUNCHER;"
                    + "package=tv.own.owntv;end";

    /** All slots, in order. The first five are the Remote-page tiles.
     * Launch values and package names are byte-identical to
     * v1.5.1; only the glyph mapping and accent colours changed. */
    public static List<Slot> all() {
        List<Slot> slots = new ArrayList<Slot>();
        slots.add(new Slot(YOUTUBE, "YouTube", "com.google.android.youtube.tv",
                "https://www.youtube.com", "play_arrow", "tile_play_arrow",
                0xFFE89B93, true, true));
        slots.add(new Slot(PRIME, "Prime Video", "com.amazon.avod.thirdpartyclient",
                "https://www.primevideo.com/", "playlist_play", "tile_playlist_play",
                0xFF8FB8D8, true, false));
        slots.add(new Slot(SMARTTUBE_BETA, "SmartTube Beta", "org.smarttube.beta",
                "https://www.youtube.com", "live_tv", "tile_live_tv",
                0xFFB39DDB, true, true));
        slots.add(new Slot(OWNTV, "OwnTV", "tv.own.owntv",
                "", "tv", "tile_tv",
                0xFFE0B96A, true, false));
        slots.add(new Slot(COCOFLIX, "CocoFlix", "",
                "", "subtitles", "tile_subtitles",
                0xFF93C49A, true, false));
        // Netflix / Hotstar: link values only, except Netflix
        // carries the documented Android TV package
        // com.netflix.ninja (v2.1.7; already in the manifest
        // <queries>). Hotstar's package was never verified for
        // this build, so no package string is shipped for it —
        // the slot is editable in Settings. Launch still goes
        // via the link, not the package. Netflix's link is the
        // root (v2.1.7): the old /title path with no title ID
        // is not a real page.
        slots.add(new Slot(NETFLIX, "Netflix", "com.netflix.ninja",
                "https://www.netflix.com/", "fast_forward", "tile_fast_forward",
                0xFFD98CA6, false, false));
        slots.add(new Slot(HOTSTAR, "Hotstar", "",
                "https://www.hotstar.com/", "star", "tile_star",
                0xFFC9A86A, false, false));
        return slots;
    }

    /** The five Remote-page tiles, in order. */
    public static List<Slot> tiles() {
        List<Slot> tiles = new ArrayList<Slot>();
        for (Slot slot : all()) {
            if (slot.tile) {
                tiles.add(slot);
            }
        }
        return tiles;
    }

    public static Slot find(String id) {
        for (Slot slot : all()) {
            if (slot.id.equals(id)) {
                return slot;
            }
        }
        return null;
    }
}
