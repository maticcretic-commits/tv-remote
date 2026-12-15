package com.niteshkumar.tvremote.direct;

/**
 * Volume display state (v1.5.0). Pure Java, no Android classes, so
 * it is desktop-tested.
 *
 * Honesty rule (REMOTE-DESIGN-RESEARCH.md §3, carried from
 * v1.4.2): the TV's field-50 report (RemoteSetVolumeLevel) is the
 * only CONFIRMED volume. Until a report arrives, the display is
 * an ESTIMATE built from the keys this app sent, and it is always
 * labelled as one — never presented as a TV-confirmed exact
 * value. The estimate resets whenever a session starts, because
 * the physical remote (or anyone else) may have changed the TV's
 * volume in between.
 */
public final class VolumeState {

    private static final int ESTIMATE_START = 50;
    private static final int ESTIMATE_STEP = 5;

    private boolean hasReport;
    private int reportedMax;
    private int reportedLevel;
    private boolean muted;
    private int estimate;

    public VolumeState() {
        resetSession();
    }

    /** A new command session: forget the old report and estimate. */
    public void resetSession() {
        hasReport = false;
        reportedMax = 0;
        reportedLevel = 0;
        muted = false;
        estimate = ESTIMATE_START;
    }

    /** A field-50 report arrived from the TV: this is confirmed. */
    public void onReported(int volumeMax, int volumeLevel, boolean isMuted) {
        hasReport = true;
        reportedMax = Math.max(1, volumeMax);
        reportedLevel = Math.max(0, Math.min(reportedMax, volumeLevel));
        muted = isMuted;
    }

    /** A volume-up key was sent: move the display one step. */
    public void stepUp() {
        if (hasReport) {
            reportedLevel = Math.min(reportedMax, reportedLevel + 1);
        } else {
            estimate = Math.min(100, estimate + ESTIMATE_STEP);
        }
    }

    /** A volume-down key was sent: move the display one step. */
    public void stepDown() {
        if (hasReport) {
            reportedLevel = Math.max(0, reportedLevel - 1);
        } else {
            estimate = Math.max(0, estimate - ESTIMATE_STEP);
        }
    }

    /** A mute key was sent: flip the muted flag (the next TV
     * report corrects it if the TV disagrees). */
    public void toggleMute() {
        muted = !muted;
    }

    public boolean hasReport() {
        return hasReport;
    }

    public boolean isMuted() {
        return muted;
    }

    /** Display label. Estimates always carry "~" and "(estimate)". */
    public String label() {
        if (hasReport) {
            return "Vol " + reportedLevel + "/" + reportedMax
                    + (muted ? " · muted" : "");
        }
        return "Vol ~" + estimate + "% (estimate)"
                + (muted ? " · muted" : "");
    }

    /** 0..1 fill fraction for the slider's rest position. */
    public float fraction() {
        if (hasReport && reportedMax > 0) {
            return (float) reportedLevel / (float) reportedMax;
        }
        return estimate / 100f;
    }
}
