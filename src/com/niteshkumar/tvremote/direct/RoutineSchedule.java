package com.niteshkumar.tvremote.direct;

import java.util.Calendar;

/**
 * Routine scheduling math (v1.9.0), Android-free so the desktop tests
 * cover it. The Android side (AlarmManager + RoutineReceiver +
 * RemoteCommandService) only calls {@link #nextTriggerMillis}.
 *
 * <p>Honest scope: routines are TIME-based (a daily time the user
 * picks), not location-based. A true "arrive home" geofence needs
 * Google Play Services' GeofencingClient, which is not bundled in
 * this app (framework APIs only, no new libraries) — so "Arrive
 * home" here means "at the time I usually get home". The UI says
 * exactly that. If Nitesh wants a real geofence later, it is a
 * separate decision (Play Services dependency + location permission).</p>
 *
 * <p>Wake works from standby only: a TV that is fully off cannot
 * hear the network, so no routine can wake it. The UI says so next
 * to the wake routine.</p>
 */
public final class RoutineSchedule {

    private RoutineSchedule() {
    }

    /** Routine identifiers, shared with RoutineReceiver / RemoteCommandService. */
    public static final String ROUTINE_ARRIVE_HOME = "arrive_home";
    public static final String ROUTINE_BEDTIME = "bedtime";

    /** Default times: home at 19:00, bedtime at 23:00. */
    public static final int DEFAULT_ARRIVE_HOME_HOUR = 19;
    public static final int DEFAULT_ARRIVE_HOME_MINUTE = 0;
    public static final int DEFAULT_BEDTIME_HOUR = 23;
    public static final int DEFAULT_BEDTIME_MINUTE = 0;

    /** Actions a routine performs once the service is connected. */
    public enum Action {
        /** Wake (power key) then launch TiviMate. */
        WAKE_AND_LAUNCH_TIVIMATE,
        /** Sleep (power key). */
        SLEEP
    }

    /** The action for a routine id. */
    public static Action actionFor(String routineId) {
        if (ROUTINE_BEDTIME.equals(routineId)) {
            return Action.SLEEP;
        }
        return Action.WAKE_AND_LAUNCH_TIVIMATE;
    }

    /**
     * Next trigger (epoch ms) for a daily time, given "now".
     * If today's time has already passed, tomorrow's. Seconds and
     * milliseconds are zeroed, so the alarm fires on the minute.
     * hour 0..23, minute 0..59; out-of-range values are clamped.
     */
    public static long nextTriggerMillis(int hour, int minute, long nowMs) {
        int h = hour < 0 ? 0 : (hour > 23 ? 23 : hour);
        int m = minute < 0 ? 0 : (minute > 59 ? 59 : minute);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.set(Calendar.HOUR_OF_DAY, h);
        cal.set(Calendar.MINUTE, m);
        if (cal.getTimeInMillis() <= nowMs) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        return cal.getTimeInMillis();
    }

    /** Parses "HH:MM" (24-hour) into {hour, minute}, or null when malformed. */
    public static int[] parseTime(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim();
        int colon = t.indexOf(':');
        if (colon <= 0 || colon != t.lastIndexOf(':')) {
            return null;
        }
        try {
            int h = Integer.parseInt(t.substring(0, colon).trim());
            int m = Integer.parseInt(t.substring(colon + 1).trim());
            if (h < 0 || h > 23 || m < 0 || m > 59) {
                return null;
            }
            return new int[]{h, m};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Formats hour/minute as "HH:MM". */
    public static String formatTime(int hour, int minute) {
        return String.format("%02d:%02d", hour, minute);
    }
}
