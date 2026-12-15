package com.niteshkumar.tvremote.direct;

/**
 * Live tilt readout text (v2.0.9). Pure Java, desktop-tested.
 *
 * <p>The 8 Nov 2026 home test (v2.0.8, Tilt tab present, Wi-Fi
 * session live on the stick) reported tilt firing nothing in any
 * direction — and nothing on screen said why. The readout on the
 * Tilt tab shows the live pitch/roll in degrees, the key that
 * would fire at the current angle, and — when keys cannot fire —
 * the exact gate that is holding them back. That separates
 * "the sensor is not being read" from "the keys are not reaching
 * the TV" without guessing again: if the angles move when the
 * phone moves, the sensor path is alive and the gate line names
 * the blocker; if the angles stay at zero, the sensor is dead.</p>
 *
 * <p>Gate order: calibration first (hold still), then the input
 * mode (tilt only fires in Tilt mode — D-pad mode pauses it),
 * then the Wi-Fi link (keys have nowhere to go when it is down),
 * then the neutral (calibration must have finished). All clear
 * means tilt is live and the readout shows the would-send key.</p>
 */
public final class TiltReadout {

    private TiltReadout() {
    }

    /** The gate holding tilt back, or null when tilt is live.
     * {@code modeLabel} is the active input mode's display label
     * ("D-pad", "Tilt", "Air-mouse", "Gamepad"). */
    public static String gateReason(boolean calibrating, boolean hasNeutral,
                                    boolean tiltAllowed, boolean wifiConnected,
                                    String modeLabel) {
        if (calibrating) {
            return "Calibrating — hold the phone still a moment.";
        }
        if (!tiltAllowed) {
            return "Paused — " + modeLabel + " mode is active. Tap Tilt to use tilt.";
        }
        if (!wifiConnected) {
            return "Wi-Fi not connected — keys have nowhere to go.";
        }
        if (!hasNeutral) {
            return "Waiting for calibration — hold the phone still.";
        }
        return null;
    }

    /** One readout line: live angles, the key that would fire at
     * them ("—" below the 12° threshold), and the gate when one
     * is holding keys back. */
    public static String line(float pitchDeg, float rollDeg, int wouldSendKey, String gate) {
        String text = "Pitch " + signed(pitchDeg) + "° · Roll " + signed(rollDeg) + "°"
                + " — Would send: " + TiltControl.keyLabel(wouldSendKey) + ".";
        if (gate != null) {
            text += " " + gate;
        }
        return text;
    }

    /** The calibrated neutral, for the Tilt tab: the hold the
     * gates measure from. A roll neutral far from 0° is the
     * visible signature of the 8 Nov 2026 home-test asymmetry
     * (LEFT easy, RIGHT hard) — a neutral taken while the phone
     * was twisted. {@code forced} is true when the neutral was
     * accepted after 3 moving windows. */
    public static String neutralLine(float pitchDeg, float rollDeg,
                                     float spreadDeg, boolean forced) {
        String text = "Neutral: Pitch " + signed(pitchDeg) + "° · Roll "
                + signed(rollDeg) + "° (spread " + Math.round(spreadDeg) + "°).";
        if (forced) {
            text += " Taken while the phone was moving — hold it still and tap Recenter.";
        }
        return text;
    }

    private static String signed(float deg) {
        int rounded = Math.round(deg);
        return (rounded > 0 ? "+" : "") + rounded;
    }
}
