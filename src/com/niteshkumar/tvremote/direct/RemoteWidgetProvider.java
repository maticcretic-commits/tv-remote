package com.niteshkumar.tvremote.direct;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.RemoteViews;

import com.niteshkumar.tvremote.direct.proto.RemoteMessages;

/**
 * Home-screen widget (v1.9.0): D-pad + OK + power + volume, without
 * opening the app. Each button fires RemoteCommandService, which
 * connects with the saved pairing and sends the one key — the same
 * RemoteClient and the same pairing the app uses, just in a
 * background service instead of the activity.
 *
 * <p>If the TV cannot be reached, nothing happens on screen (a widget
 * has no log view) — the app's Details log is the place to check.
 * The widget uses the stored IP when the TV's name cannot be
 * resolved in time; see RemoteCommandService.</p>
 */
public final class RemoteWidgetProvider extends AppWidgetProvider {

    private static final int REQUEST_CODE_BASE = 1000;

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_remote);
            bind(views, context, R.id.widget_up, RemoteMessages.KEY_DPAD_UP, "Up");
            bind(views, context, R.id.widget_down, RemoteMessages.KEY_DPAD_DOWN, "Down");
            bind(views, context, R.id.widget_left, RemoteMessages.KEY_DPAD_LEFT, "Left");
            bind(views, context, R.id.widget_right, RemoteMessages.KEY_DPAD_RIGHT, "Right");
            bind(views, context, R.id.widget_ok, RemoteMessages.KEY_DPAD_CENTER, "OK");
            bind(views, context, R.id.widget_power, RemoteMessages.KEY_POWER, "Power");
            bind(views, context, R.id.widget_vol_up, RemoteMessages.KEY_VOLUME_UP, "Volume up");
            bind(views, context, R.id.widget_vol_down, RemoteMessages.KEY_VOLUME_DOWN, "Volume down");
            bind(views, context, R.id.widget_home, RemoteMessages.KEY_HOME, "Home");
            bind(views, context, R.id.widget_back, RemoteMessages.KEY_BACK, "Back");
            appWidgetManager.updateAppWidget(appWidgetId, views);
        }
    }

    private void bind(RemoteViews views, Context context, int viewId, int keyCode, String label) {
        Intent intent = new Intent(context, RemoteCommandService.class);
        intent.setAction(RemoteCommandService.ACTION_SEND_KEY);
        intent.putExtra(RemoteCommandService.EXTRA_KEY_CODE, keyCode);
        intent.putExtra(RemoteCommandService.EXTRA_KEY_LABEL, label);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pending;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            pending = PendingIntent.getForegroundService(context,
                    REQUEST_CODE_BASE + keyCode, intent, flags);
        } else {
            pending = PendingIntent.getService(context,
                    REQUEST_CODE_BASE + keyCode, intent, flags);
        }
        views.setOnClickPendingIntent(viewId, pending);
    }
}
