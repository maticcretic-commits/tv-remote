package com.niteshkumar.tvremote.direct;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Routine settings (v1.9.0): daily times + on/off for the two
 * time-based routines, in the same private SharedPreferences file
 * the rest of the app uses ("tv_remote_direct"). The scheduling
 * math lives in RoutineSchedule (desktop-tested); this class only
 * stores and reads the user's choices.
 */
public final class RoutineStore {

    private static final String PREFS = "tv_remote_direct";
    private static final String KEY_ARRIVE_ENABLED = "routine_arrive_enabled";
    private static final String KEY_ARRIVE_HOUR = "routine_arrive_hour";
    private static final String KEY_ARRIVE_MINUTE = "routine_arrive_minute";
    private static final String KEY_BEDTIME_ENABLED = "routine_bedtime_enabled";
    private static final String KEY_BEDTIME_HOUR = "routine_bedtime_hour";
    private static final String KEY_BEDTIME_MINUTE = "routine_bedtime_minute";

    private final SharedPreferences prefs;

    public RoutineStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isArriveHomeEnabled() {
        return prefs.getBoolean(KEY_ARRIVE_ENABLED, false);
    }

    public void setArriveHomeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ARRIVE_ENABLED, enabled).apply();
    }

    public int arriveHomeHour() {
        return prefs.getInt(KEY_ARRIVE_HOUR, RoutineSchedule.DEFAULT_ARRIVE_HOME_HOUR);
    }

    public int arriveHomeMinute() {
        return prefs.getInt(KEY_ARRIVE_MINUTE, RoutineSchedule.DEFAULT_ARRIVE_HOME_MINUTE);
    }

    public void setArriveHomeTime(int hour, int minute) {
        prefs.edit().putInt(KEY_ARRIVE_HOUR, hour).putInt(KEY_ARRIVE_MINUTE, minute).apply();
    }

    public boolean isBedtimeEnabled() {
        return prefs.getBoolean(KEY_BEDTIME_ENABLED, false);
    }

    public void setBedtimeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BEDTIME_ENABLED, enabled).apply();
    }

    public int bedtimeHour() {
        return prefs.getInt(KEY_BEDTIME_HOUR, RoutineSchedule.DEFAULT_BEDTIME_HOUR);
    }

    public int bedtimeMinute() {
        return prefs.getInt(KEY_BEDTIME_MINUTE, RoutineSchedule.DEFAULT_BEDTIME_MINUTE);
    }

    public void setBedtimeTime(int hour, int minute) {
        prefs.edit().putInt(KEY_BEDTIME_HOUR, hour).putInt(KEY_BEDTIME_MINUTE, minute).apply();
    }

    /** "HH:MM" for the arrive-home routine. */
    public String arriveHomeTimeText() {
        return RoutineSchedule.formatTime(arriveHomeHour(), arriveHomeMinute());
    }

    /** "HH:MM" for the bedtime routine. */
    public String bedtimeTimeText() {
        return RoutineSchedule.formatTime(bedtimeHour(), bedtimeMinute());
    }
}
