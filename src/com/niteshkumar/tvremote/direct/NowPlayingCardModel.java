package com.niteshkumar.tvremote.direct;

/**
 * Now Playing Level 1 card — text/state logic only, Android-free
 * so the desktop tests cover it (v2.0.7).
 *
 * <p>The Remote v2 protocol reports the foreground app (only while
 * a TV text field is focused, via the IME report) and media keys —
 * it does NOT report the content title, artwork, playback state,
 * position or duration (partner round 6 Nov 2026, all four
 * partners agree). So this card is honestly a "Playback controls"
 * card, never a "Now Playing" progress card: it shows the selected
 * device and the app the TV last reported, the transport keys,
 * and the plain statement that title and progress are unavailable
 * over Remote v2. There is deliberately NO progress value in this
 * class at all — no percentage, no elapsed time, no locally
 * running timer — because any of those would be fabricated. A
 * genuine progress card needs the separate, opt-in TV-side
 * companion app (Level 2), not this build.</p>
 */
public final class NowPlayingCardModel {

    private NowPlayingCardModel() {
    }

    /** The honest disclaimer line, always shown on the card. */
    public static final String DISCLAIMER = "Title and progress unavailable over Remote v2.";

    /** Title line: device + app when the TV has reported one in this session. */
    public static String titleLine(String deviceName, String appName) {
        String device = deviceName == null || deviceName.isEmpty() ? "TV" : deviceName;
        if (appName != null && !appName.isEmpty()) {
            return "Playback controls — " + device + " · app reported: " + appName;
        }
        return "Playback controls — " + device;
    }

    /** Status line: the reported app, or the honest unavailable state. */
    public static String statusLine(String appName) {
        if (appName != null && !appName.isEmpty()) {
            return "App reported by the TV: " + appName
                    + ". This is the foreground app when a text field was last open — "
                    + "it does not prove media is playing.";
        }
        return "Playback status unavailable — the TV has not reported an app in this session.";
    }

    /** Whether the card has an app to show (a report arrived in this session). */
    public static boolean hasApp(String appName) {
        return appName != null && !appName.isEmpty();
    }
}
