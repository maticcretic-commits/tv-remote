package com.niteshkumar.tvremote.direct;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import com.niteshkumar.tvremote.direct.proto.RemoteMessages;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Background command service (v1.9.0): the shared worker for the
 * home-screen widget and the daily routines. It owns its own
 * RemoteClient (the app's MainActivity client lives only while the
 * app is open — a widget tap cannot reach it), connects with the
 * SAME saved pairing (same client certificate, same pinned server
 * fingerprint from CertStore), sends one command, disconnects, and
 * stops itself.
 *
 * <p>Connection order mirrors the app (v1.8.0): resolve the saved TV
 * by its announced mDNS name first (an IP change since last launch
 * is found), fall back to the stored IP after an 8-second search.
 * The service runs in the foreground with a low-priority
 * notification while it works, so Android cannot kill it mid-send;
 * it stops itself (and the notification) as soon as the command is
 * sent or the attempt times out.</p>
 *
 * <p>Actions: {@link #ACTION_SEND_KEY} (extras {@link #EXTRA_KEY_CODE},
 * {@link #EXTRA_KEY_LABEL}) and {@link #ACTION_ROUTINE} (extra
 * {@link #EXTRA_ROUTINE_ID}). Routine actions come from
 * RoutineSchedule: arrive-home wakes (power key) then launches
 * TiviMate; bedtime sends the power key (sleep). Wake works from
 * standby only — a fully-off TV cannot hear the network, and the
 * UI says so.</p>
 */
public final class RemoteCommandService extends Service {

    private static final String TAG = "RemoteCommandService";
    public static final String ACTION_SEND_KEY = "com.niteshkumar.tvremote.direct.SEND_KEY";
    public static final String ACTION_ROUTINE = "com.niteshkumar.tvremote.direct.RUN_ROUTINE";
    public static final String EXTRA_KEY_CODE = "key_code";
    public static final String EXTRA_KEY_LABEL = "key_label";
    public static final String EXTRA_ROUTINE_ID = "routine_id";

    private static final String CHANNEL_ID = "remote-command";
    private static final int NOTIFICATION_ID = 1;
    private static final long NAME_SEARCH_TIMEOUT_MS = 8000;
    private static final long CONNECT_TIMEOUT_MS = 25000;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(final Intent intent, int flags, final int startId) {
        // v2.0.6 crash-capture: idempotent, process-wide — the
        // widget / routine service can start the process without
        // the activity.
        CrashCapture.install(this);
        if (intent == null || intent.getAction() == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        startForeground(NOTIFICATION_ID, buildNotification("Working…"));
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    runCommand(intent);
                } finally {
                    stopSelf(startId);
                }
            }
        }, "remote-command").start();
        return START_NOT_STICKY;
    }

    private Notification buildNotification(String text) {
        NotificationManager manager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "TV remote commands", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Shows while the widget or a routine talks to the TV.");
            manager.createNotificationChannel(channel);
        }
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        return builder.setContentTitle("My TV Remote")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build();
    }

    private void runCommand(Intent intent) {
        String action = intent.getAction();
        CertStore store = new CertStore(this);
        if (!store.isPaired() || store.pinnedFingerprint().isEmpty()) {
            Log.i(TAG, "Not paired — open the app and pair with the TV first.");
            return;
        }
        TvProfiles.Profile active = store.activeProfile();
        String host = resolveHost(active, store.lastIp());
        if (host == null || host.isEmpty()) {
            Log.i(TAG, "No TV address saved — open the app and pair first.");
            return;
        }
        final CountDownLatch readyLatch = new CountDownLatch(1);
        final AtomicReference<String> failure = new AtomicReference<String>();
        RemoteClient.Listener listener = new RemoteClient.Listener() {
            @Override
            public void onLog(String message) {
                Log.i(TAG, message);
            }

            @Override
            public void onStatus(String status) {
            }

            @Override
            public void onConnected(String deviceModel, String deviceVendor) {
            }

            @Override
            public void onDisconnected(String reason) {
                failure.set(reason);
            }

            @Override
            public void onPowerState(boolean on) {
            }
        };
        RemoteClient client = new RemoteClient(store, listener, Build.MODEL, Build.MANUFACTURER);
        try {
            client.connectCommand(host, store.commandPort(), store.pinnedFingerprint());
            long deadline = System.currentTimeMillis() + CONNECT_TIMEOUT_MS;
            boolean ready = false;
            while (System.currentTimeMillis() < deadline) {
                if (client.isReady()) {
                    ready = true;
                    break;
                }
                if (failure.get() != null && !client.isConnected()) {
                    break;
                }
                try {
                    Thread.sleep(250);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if (!ready) {
                Log.i(TAG, "Could not reach the TV in time (" + (failure.get() == null
                        ? "no answer" : failure.get()) + "). Nothing was sent.");
                return;
            }
            if (ACTION_SEND_KEY.equals(action)) {
                int keyCode = intent.getIntExtra(EXTRA_KEY_CODE, -1);
                String label = intent.getStringExtra(EXTRA_KEY_LABEL);
                if (keyCode >= 0) {
                    client.sendKey(keyCode, label == null ? ("key " + keyCode) : label);
                    Log.i(TAG, "Sent key: " + label);
                }
            } else if (ACTION_ROUTINE.equals(action)) {
                runRoutine(client, store, intent.getStringExtra(EXTRA_ROUTINE_ID));
            }
            // Give the send executor a moment to flush before disconnect.
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        } finally {
            client.shutdown();
        }
        readyLatch.countDown();
    }

    private void runRoutine(RemoteClient client, CertStore store, String routineId) {
        if (routineId == null) {
            return;
        }
        RoutineSchedule.Action action = RoutineSchedule.actionFor(routineId);
        if (action == RoutineSchedule.Action.WAKE_AND_LAUNCH_TIVIMATE) {
            client.sendKey(RemoteMessages.KEY_POWER, "Power (wake)");
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            client.sendAppLink(store.playerAppLink());
            Log.i(TAG, "Routine arrive-home: power + launch " + store.playerAppLink());
        } else {
            client.sendKey(RemoteMessages.KEY_POWER, "Power (sleep)");
            Log.i(TAG, "Routine bedtime: power (sleep).");
        }
    }

    /**
     * Resolves the saved TV by its announced mDNS name first (v1.8.0
     * behaviour), falling back to the stored IP after
     * {@link #NAME_SEARCH_TIMEOUT_MS}. Runs the search on the main
     * thread's callbacks and waits on this worker thread.
     */
    private String resolveHost(TvProfiles.Profile active, String storedIp) {
        if (active == null || active.serviceName == null || active.serviceName.isEmpty()) {
            return storedIp;
        }
        final String wantedName = active.serviceName;
        final AtomicReference<String> found = new AtomicReference<String>();
        final CountDownLatch latch = new CountDownLatch(1);
        final TvDiscovery discovery = new TvDiscovery(this, new TvDiscovery.Listener() {
            @Override
            public void onTvFound(String serviceName, String ip, int port) {
                // Only the saved TV's own name counts — a neighbour's
                // TV answering first must never steal the command.
                if (found.get() == null && wantedName.equals(serviceName)) {
                    found.set(ip);
                    latch.countDown();
                }
            }

            @Override
            public void onTvLost(String serviceName) {
            }

            @Override
            public void onDiscoveryFailed(String reason) {
                latch.countDown();
            }
        });
        // TvDiscovery.start() must run on the main thread; post it there.
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                discovery.start();
            }
        });
        try {
            latch.await(NAME_SEARCH_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                discovery.stop();
            }
        });
        String ip = found.get();
        if (ip != null && !ip.isEmpty()) {
            Log.i(TAG, "Resolved " + active.serviceName + " by name to " + ip);
            return ip;
        }
        Log.i(TAG, "Name search found nothing in time — using stored IP " + storedIp);
        return storedIp;
    }
}
