package com.niteshkumar.tvremote.direct;

/**
 * Back-first gating (v1.6.0, S1). Pure Java, no Android classes,
 * so it is desktop-tested.
 *
 * <p>One Back key is sent before the digit keys ONLY when the TV
 * has just reported a text field open in TiviMate (a fresh
 * field-20/22 report in the current connection/session), and only
 * once per report: repeated copies of the same editor report must
 * never trigger repeated Back presses, and Back is never repeated
 * because a channel did not change. The report is invalidated on
 * reconnect, player launch, profile switch, or consumption. The
 * user toggle (default ON) lives in CertStore; this class only
 * owns the consume-once state.</p>
 *
 * <p>Whether Back actually leaves All Channels, closes only the
 * editor, or navigates away is UNPROVEN — the home test decides.
 * This gate makes the experiment conditional, abortable and
 * logged; it does not claim Back is safe.</p>
 */
public final class ImeBackGate {

    /** TiviMate's package, as reported in field-20 app info. Must
     * stay equal to CertStore.TIVIMATE_LINK (checked by a test). */
    public static final String TIVIMATE_PACKAGE = "ar.tvplayer.tv";

    private boolean enabled = true;
    private long sessionGeneration;
    private long reportGeneration = -1;
    private long consumedReportGeneration = -1;
    private String appPackage = "";
    private boolean hasReport;

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** A fresh field-20/22 report arrived in the current session. */
    public void onReport(String appPackage, long sessionGeneration, long reportGeneration) {
        this.sessionGeneration = sessionGeneration;
        this.reportGeneration = reportGeneration;
        this.appPackage = appPackage == null ? "" : appPackage;
        this.hasReport = true;
    }

    /** A new command session started: old reports are stale. */
    public void newSession(long sessionGeneration) {
        this.sessionGeneration = sessionGeneration;
        this.hasReport = false;
        this.consumedReportGeneration = -1;
    }

    /** Player launch / profile switch: the report no longer
     * describes the screen the digits will land on. */
    public void invalidate() {
        hasReport = false;
        consumedReportGeneration = -1;
    }

    /** True when one Back may be sent for the current report. */
    public boolean shouldSendBack() {
        return enabled && hasReport
                && TIVIMATE_PACKAGE.equals(appPackage)
                && reportGeneration != consumedReportGeneration;
    }

    /** Marks the current report consumed so it can never trigger
     * another Back, whatever happens to the channel sequence. */
    public void consume() {
        if (hasReport) {
            consumedReportGeneration = reportGeneration;
        }
    }

    public boolean hasFreshReport() {
        return hasReport && reportGeneration != consumedReportGeneration;
    }

    public long sessionGeneration() {
        return sessionGeneration;
    }

    public long reportGeneration() {
        return reportGeneration;
    }

    public String appPackage() {
        return appPackage;
    }
}
