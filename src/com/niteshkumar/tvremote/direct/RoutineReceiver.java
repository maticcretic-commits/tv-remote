package com.niteshkumar.tvremote.direct;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Routine alarms (v1.9.0): fires a daily routine at its stored time
 * and hands it to RemoteCommandService, which connects and sends the
 * keys. Also re-schedules all enabled routines after a reboot
 * (alarms do not survive one).
 *
 * <p>Routines are time-based, not location-based (see RoutineSchedule):
 * "arrive home" means "at the time I usually get home". No geofence
 * — that needs Google Play Services, which this app does not bundle.</p>
 */
public final class RoutineReceiver extends BroadcastReceiver {

    public static final String ACTION_ROUTINE_ALARM =
            "com.niteshkumar.tvremote.direct.ROUTINE_ALARM";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            scheduleAll(context);
            return;
        }
        if (intent == null || !ACTION_ROUTINE_ALARM.equals(intent.getAction())) {
            return;
        }
        String routineId = intent.getStringExtra(RemoteCommandService.EXTRA_ROUTINE_ID);
        if (routineId == null) {
            return;
        }
        // Re-schedule tomorrow's alarm first, so a slow command run
        // can never lose the next day.
        schedule(context, routineId);
        Intent service = new Intent(context, RemoteCommandService.class);
        service.setAction(RemoteCommandService.ACTION_ROUTINE);
        service.putExtra(RemoteCommandService.EXTRA_ROUTINE_ID, routineId);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(service);
        } else {
            context.startService(service);
        }
    }

    /** Schedules (or cancels) one routine's daily alarm from its stored settings. */
    public static void schedule(Context context, String routineId) {
        RoutineStore store = new RoutineStore(context);
        boolean enabled;
        int hour;
        int minute;
        if (RoutineSchedule.ROUTINE_BEDTIME.equals(routineId)) {
            enabled = store.isBedtimeEnabled();
            hour = store.bedtimeHour();
            minute = store.bedtimeMinute();
        } else {
            routineId = RoutineSchedule.ROUTINE_ARRIVE_HOME;
            enabled = store.isArriveHomeEnabled();
            hour = store.arriveHomeHour();
            minute = store.arriveHomeMinute();
        }
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pending = alarmIntent(context, routineId);
        if (alarms == null) {
            return;
        }
        alarms.cancel(pending);
        if (!enabled) {
            return;
        }
        long triggerAt = RoutineSchedule.nextTriggerMillis(hour, minute, System.currentTimeMillis());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && !alarms.canScheduleExactAlarms()) {
            // Exact alarms not allowed (user revoked them in Settings):
            // fall back to an inexact alarm rather than crashing or
            // silently dropping the routine.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending);
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending);
        } else {
            alarms.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pending);
        }
    }

    /** Schedules every enabled routine (used after boot and from Settings). */
    public static void scheduleAll(Context context) {
        schedule(context, RoutineSchedule.ROUTINE_ARRIVE_HOME);
        schedule(context, RoutineSchedule.ROUTINE_BEDTIME);
    }

    /** Cancels both routine alarms. */
    public static void cancelAll(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) {
            return;
        }
        alarms.cancel(alarmIntent(context, RoutineSchedule.ROUTINE_ARRIVE_HOME));
        alarms.cancel(alarmIntent(context, RoutineSchedule.ROUTINE_BEDTIME));
    }

    private static PendingIntent alarmIntent(Context context, String routineId) {
        Intent intent = new Intent(context, RoutineReceiver.class);
        intent.setAction(ACTION_ROUTINE_ALARM);
        intent.putExtra(RemoteCommandService.EXTRA_ROUTINE_ID, routineId);
        int requestCode = RoutineSchedule.ROUTINE_BEDTIME.equals(routineId) ? 2 : 1;
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(context, requestCode, intent, flags);
    }
}
