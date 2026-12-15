package com.niteshkumar.tvremote.direct;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothHidDeviceAppQosSettings;
import android.bluetooth.BluetoothHidDeviceAppSdpSettings;
import android.bluetooth.BluetoothProfile;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Bluetooth HID device (v1.9.0): the phone becomes a Bluetooth mouse
 * and gamepad for the TV. Android framework APIs only
 * (BluetoothHidDevice, API 28+; the Executor registerApp overload
 * used here needs Android 12 / API 31+, and the service refuses to
 * start below that with a plain message).
 *
 * <p>Why Bluetooth, not the Remote v2 protocol: the protocol has NO
 * mouse/pointer message (verified in PROTOCOL.md), so a cursor can
 * never travel over Wi-Fi. Bluetooth HID is the only route, and it
 * is a different pairing: the TV pairs with the phone over
 * Bluetooth as it would with a Bluetooth mouse. The TV must be put
 * in Bluetooth pairing mode and the phone must be discoverable —
 * the service makes the phone discoverable for 120 seconds when
 * HID starts.</p>
 *
 * <p>One registration carries the combined descriptor (mouse report
 * ID 1 + gamepad report ID 2, see HidReportDescriptor). Modes:
 * MOUSE (gyroscope drives the cursor — a real air-mouse) and
 * GAMEPAD (on-screen buttons send gamepad reports). Only one mode
 * sends at a time; the UI labels which is live.</p>
 *
 * <p>UNVERIFIED until a home test: whether the Mi TV Stick accepts
 * a phone as an HID device at all, and whether HID mouse/gamepad
 * input reaches apps. The descriptor bytes and report packing are
 * desktop-tested; the pairing flow is home-test-only. v2.0.1: the
 * report-ID-byte unknown is RULED OUT as a connect cause — both
 * sendReport call sites guard on an established connection, so a
 * report-format issue can only explain "paired but no input", never
 * "cannot connect". It stays a documented fallback for that case
 * only (see BUILD-REPORT-v21.md). The 6 Nov 2026 home test showed
 * the real connect failure is upstream: discoverability is one-shot
 * (120 s) with no re-trigger and no reset path, and a declined
 * discoverable prompt failed silently.</p>
 *
 * <p>v2.0.2 (6 Nov 2026): the home test showed the TV only ever
 * lists the phone as "disconnected" — on BOTH the phone's and the
 * TV's Bluetooth settings — i.e. no HID link ever comes up. The
 * cause is lifecycle, not the report format: the service was
 * bound-only, so leaving the app to open the TV's settings
 * unbound it and unregistered the HID app before the TV could
 * connect. The service is now ALSO a started foreground service
 * (foregroundServiceType="connectedDevice") from the moment HID
 * starts until "Unregister / start over", so the registration and
 * the profile proxy survive the activity going to the background.
 * The report-ID-byte change is DEFERRED: it only addresses
 * "paired but no input", which cannot be tested until a link
 * exists — it is the documented next step if a later test pairs
 * but the cursor still does not move (see BUILD-REPORT-v202.md).</p>
 *
 * <p>v2.0.3 (6 Nov 2026): even after the keep-alive, the TV
 * keeps searching for Bluetooth and then disconnects — the
 * TV-side scan never completes the link. New route: the owner
 * types the TV's Bluetooth address in Settings (stored on the
 * TV's profile), and connectDirect() initiates the HID
 * connection from the phone side instead of waiting for the TV
 * to find us. If the direct connect fails, the flow falls back
 * to the v2.0.2 discoverable route; with no address saved,
 * behaviour is exactly v2.0.2's.</p>
 *
 * <p>v2.0.4 (6 Nov 2026): the direct connect WORKED — the link
 * came up for the first time — and then dropped almost
 * immediately, before any report was sent. The cause is the
 * missing Bluetooth bond: the app never initiated pairing, so
 * the TV accepts the HID channels, finds no bond, and tears
 * the link down. The activity now pairs first (createBond +
 * bond-state receiver) and only calls connectDirect() after
 * BOND_BONDED; connectDirect() itself stays the already-bonded
 * fast path. The repeated "discoverable prompt declined" lines
 * were our own 10 s fallback re-prompting after the drop — the
 * direct route never asks for discoverability any more. The
 * report-ID-byte change stays DEFERRED: no report is sent
 * before the drop, so it cannot explain it — it remains the
 * candidate for "paired but the cursor doesn't move" after a
 * link stays up (see BUILD-REPORT-v202.md).</p>
 * <p>v2.0.7 (7 Nov 2026): the link now stays up and the cursor still
 * does not move, so the report-ID question is finally testable — and
 * the answer is that the current code was RIGHT: Android's
 * BluetoothHidDevice.sendReport(device, id, data) takes the report
 * ID as a separate argument, so the data array must NOT include it
 * (a duplicated ID shifts the payload). The remaining suspects are
 * the composite descriptor (the host may fail to bind the pointer
 * interface of a mouse+gamepad composite) and the gyro-to-delta
 * pipeline. This build therefore adds the isolation test instead
 * of a blind byte change: a mouse-only descriptor (diagnostic
 * first, gamepad returns only after mouse-only passes) and a
 * synthetic-report mode that sends a fixed +5-right report every
 * 100 ms with gyro/taps/gamepad disabled. Every outgoing report is
 * now logged (id + payload bytes) so a home-test log can prove
 * whether a drop-to-home came from an unintended button bit or a
 * malformed report. The drop-to-home itself is treated as a
 * separate failure from no-cursor, not assumed to share a cause.
 * Air-mouse rate is 30 reports/s with ±40 counts per report; a
 * click is button bit 0 pressed then released 40 ms later, always
 * cleared on stop/switch.</p>
 */
public final class HidDeviceService extends Service {

    private static final String TAG = "HidDeviceService";

    /** v2.0.2: foreground-service keep-alive. The HID registration
     * must survive the activity leaving the foreground while the
     * user pairs on the TV — a bound-only service is destroyed
     * with the activity and the TV then sees the phone only as
     * "disconnected". The notification says plainly that the phone
     * is acting as a Bluetooth mouse/gamepad and taps back into
     * the remote. */
    private static final int HID_NOTIFICATION_ID = 1001;
    private static final String HID_CHANNEL_ID = "hid-keepalive";
    private boolean foregroundStarted;

    /** Status updates for the UI. Delivered on the main thread. */
    public interface Listener {
        void onHidStatus(String status);

        /** v2.0.1: the app registered as an HID device — the
         * activity opens the discoverable prompt (for result) from
         * here, so a declined prompt is reported instead of
         * failing silently. Called on the HID callback thread. */
        void onHidRegistered();
    }

    public enum Mode {
        OFF, MOUSE, GAMEPAD
    }

    private final IBinder binder = new LocalBinder();
    private Listener listener;
    private BluetoothHidDevice hidDevice;
    private BluetoothDevice connectedDevice;
    private BluetoothProfile.ServiceListener profileListener;
    private Mode mode = Mode.OFF;
    private SensorManager sensorManager;
    private Sensor gyroSensor;
    private SensorEventListener gyroListener;
    private long lastGyroEventNs = -1;
    private int pendingDx;
    private int pendingDy;
    private long lastMouseReportMs;
    /** v2.1.2: mouse reports actually sent (gyro + synthetic +
     * click), and when the last one went out. The 8 Nov 2026 home
     * test reported "no cursor" without saying whether any report
     * left the phone — this counter is the discriminator: reports
     * flowing + no cursor = descriptor/binding on the TV; zero
     * reports = the phone-side pipeline. */
    private long mouseReportsSent;
    private long lastMouseReportSentMs;
    private int gamepadButtons;
    private int gamepadHat = 8;

    /** v2.0.7: register mouse-only (no gamepad section) instead of
     * the composite descriptor. The composite is the prime suspect
     * for "connected but no cursor"; mouse-only is the diagnostic
     * first path. Set before startHid(); takes effect on the next
     * registration — a descriptor change needs a fresh host pairing. */
    private boolean mouseOnlyDescriptor;
    /** v2.0.7: mouse report interval — 30 reports/second (33 ms).
     * The old 16 ms (~60 Hz) is not the cause of a missing cursor,
     * but 30 Hz is the partners' agreed start point and halves the
     * flood the stick choked on (the 6 Nov "drop to home" report). */
    private static final long MOUSE_REPORT_INTERVAL_MS = 33L;
    /** v2.0.7: per-report movement clamp (counts). The remainder is
     * kept and sent on later reports, so fast waves lose nothing —
     * but pending is capped so a stale backlog can never lag behind
     * the hand by more than a few reports. */
    private static final int MOUSE_MAX_DELTA_PER_REPORT = 40;
    private static final int MOUSE_MAX_PENDING = 120;
    /** v2.0.7: synthetic-report test mode — a fixed +5-right report
     * every 100 ms with gyro, tap detector and gamepad output
     * disabled. If the cursor moves in this mode, the gyro pipeline
     * is the problem; if not, descriptor/binding is. */
    private boolean syntheticTestMode;
    private android.os.Handler syntheticHandler;
    private Runnable syntheticRunnable;
    private static final long SYNTHETIC_INTERVAL_MS = 100L;
    /** v2.0.7: mouse output suppressed until this time (uptime ms)
     * — set by the activity after a rear-tap candidate; the
     * interval's movement is discarded, not replayed. */
    private long mouseSuppressedUntilMs = -1;
    /** v2.0.7: a click press is in flight (release pending). */
    private boolean clickReleasePending;
    private android.os.Handler clickHandler;
    private Runnable clickReleaseRunnable;

    public final class LocalBinder extends Binder {
        public HidDeviceService getService() {
            return HidDeviceService.this;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        // v2.0.6 crash-capture: idempotent, process-wide — the
        // service can start the process without the activity.
        CrashCapture.install(this);
        // Notification channel for the keep-alive notification
        // (Android 8+; creating it twice is harmless).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    HID_CHANNEL_ID, "Bluetooth mouse & gamepad",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Keeps the phone acting as a Bluetooth "
                    + "mouse and gamepad while you pair the TV.");
            NotificationManager manager =
                    (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    /** v2.0.2: a startService call (in addition to the bind) keeps
     * the service — and the HID registration — alive after the
     * activity leaves the foreground. START_NOT_STICKY: if the
     * whole app is killed, the registration ends with it (the user
     * taps "Start Bluetooth HID" again); the service must never
     * resurrect itself and make the phone discoverable on its own. */
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundIfNeeded();
        return START_NOT_STICKY;
    }

    /** v2.0.2: promotes the service to foreground with the
     * keep-alive notification. Idempotent — safe to call from
     * both onStartCommand and startHid(). A failure here is
     * reported instead of crashing: the HID registration still
     * proceeds bound-only, and the status line says so. */
    private void startForegroundIfNeeded() {
        if (foregroundStarted) {
            return;
        }
        try {
            Intent open = new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent content = PendingIntent.getActivity(
                    this, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder = new Notification.Builder(this, HID_CHANNEL_ID);
            } else {
                builder = new Notification.Builder(this);
            }
            Notification notification = builder
                    .setContentTitle("My TV Remote — Bluetooth HID on")
                    .setContentText("Phone is a Bluetooth mouse & gamepad. "
                            + "Tap to open the remote.")
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentIntent(content)
                    .setOngoing(true)
                    .build();
            startForeground(HID_NOTIFICATION_ID, notification);
            foregroundStarted = true;
        } catch (Exception e) {
            Log.w(TAG, "Could not start foreground service: " + e.getMessage());
            status("Bluetooth HID could not stay in the foreground ("
                    + e.getMessage() + ") — keep the app open while pairing.");
        }
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public Mode mode() {
        return mode;
    }

    public boolean isRegistered() {
        return hidDevice != null;
    }

    public String connectedDeviceName() {
        return connectedDevice == null ? "" : String.valueOf(connectedDevice.getName());
    }

    /** v2.0.3: the Bluetooth address of the connected TV, or
     * "" when nothing is connected. Used by the auto-switch:
     * the TV that just connected is looked up among the saved
     * profiles by this address. */
    public String connectedDeviceAddress() {
        if (connectedDevice == null) {
            return "";
        }
        String address = connectedDevice.getAddress();
        return address == null ? "" : address;
    }

    /** v2.0.7: whether the next registration uses the mouse-only
     * descriptor (diagnostic) instead of the composite one. */
    public void setMouseOnlyDescriptor(boolean mouseOnly) {
        mouseOnlyDescriptor = mouseOnly;
    }

    public boolean isMouseOnlyDescriptor() {
        return mouseOnlyDescriptor;
    }

    /** v2.0.7: suppresses mouse output until the given uptime-ms
     * time; the suppressed interval's movement is discarded. */
    public void setMouseSuppressedUntil(long untilMs) {
        mouseSuppressedUntilMs = untilMs;
    }

    /** v2.0.7: whether the synthetic-report test mode is on. */
    public boolean isSyntheticTestMode() {
        return syntheticTestMode;
    }

    /** v2.0.2: whether the TV currently holds an HID link. The UI
     * highlights the Air-mouse / Gamepad controls from this. */
    public boolean isConnected() {
        return connectedDevice != null;
    }

    private void status(final String message) {
        Log.i(TAG, message);
        if (listener != null) {
            listener.onHidStatus(message);
        }
    }

    /**
     * Registers the phone as an HID device. Returns false (with a
     * status line) when Bluetooth is off, the Android version is
     * below 12, or the profile proxy cannot be obtained. Registration
     * alone does not connect anything — the TV must then pair with
     * the phone over Bluetooth.
     */
    public boolean startHid() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            status("Bluetooth mouse/gamepad needs Android 12 or newer — this phone is Android "
                    + Build.VERSION.SDK_INT + ". The Wi-Fi remote still works.");
            return false;
        }
        // v2.0.2: go foreground first, so the registration below
        // survives the activity leaving the foreground while the
        // user pairs on the TV. Idempotent if onStartCommand
        // already promoted us.
        startForegroundIfNeeded();
        if (hidDevice != null) {
            status("Already registered as a Bluetooth mouse/gamepad.");
            return true;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            status("This phone has no Bluetooth.");
            return false;
        }
        if (!adapter.isEnabled()) {
            status("Turn Bluetooth on first, then tap again.");
            return false;
        }
        profileListener = new BluetoothProfile.ServiceListener() {
            @Override
            public void onServiceConnected(int profile, BluetoothProfile proxy) {
                hidDevice = (BluetoothHidDevice) proxy;
                registerApp();
            }

            @Override
            public void onServiceDisconnected(int profile) {
                hidDevice = null;
                connectedDevice = null;
            }
        };
        if (!adapter.getProfileProxy(this, profileListener, BluetoothProfile.HID_DEVICE)) {
            status("Could not open the Bluetooth HID profile.");
            return false;
        }
        status("Registering as a Bluetooth mouse/gamepad…");
        return true;
    }

    /** v2.0.3: connects to the TV DIRECTLY by its Bluetooth
     * address instead of waiting for the TV to find us. The TV
     * keeps searching and then disconnecting, so the
     * discoverable route never completes — with the address the
     * phone initiates the HID connection itself
     * (BluetoothAdapter.getRemoteDevice + hidDevice.connect).
     * Returns true when the connect request started; the result
     * still arrives via onConnectionStateChanged. Returns false
     * (with a plain-words status) when HID is not registered,
     * the address is invalid, Bluetooth is off, or the request
     * could not start — the caller then falls back to the
     * discoverable/wait-for-TV flow. Never throws on a bad
     * address: getRemoteDevice() would, so the address is
     * validated first. */
    public boolean connectDirect(String bluetoothAddress) {
        if (hidDevice == null) {
            status("Register Bluetooth HID first (tap \"Start Bluetooth HID\").");
            return false;
        }
        if (!BluetoothAddress.isValid(bluetoothAddress)) {
            status("No Bluetooth address saved for this TV — type it in Settings first, "
                    + "or keep waiting for the TV to connect.");
            return false;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            status("This phone has no Bluetooth.");
            return false;
        }
        if (!adapter.isEnabled()) {
            status("Turn Bluetooth on first, then tap \"Start Bluetooth HID\" again.");
            return false;
        }
        try {
            BluetoothDevice device =
                    adapter.getRemoteDevice(BluetoothAddress.normalize(bluetoothAddress));
            status("Connecting directly to the TV over Bluetooth…");
            boolean started = hidDevice.connect(device);
            if (!started) {
                status("Direct Bluetooth connect could not start — waiting for the TV "
                        + "to connect instead.");
            }
            return started;
        } catch (Exception e) {
            status("Direct Bluetooth connect failed: " + e.getMessage()
                    + " — waiting for the TV to connect instead.");
            return false;
        }
    }

    private void registerApp() {
        // v2.0.7: mouse-only descriptor when the diagnostic flag is
        // set (the composite is the prime no-cursor suspect); the
        // log says which one registered, so a home-test log proves
        // which descriptor the TV actually saw.
        byte[] descriptor = mouseOnlyDescriptor
                ? HidReportDescriptor.mouseOnlyDescriptor()
                : HidReportDescriptor.combinedDescriptor();
        Log.i(TAG, "Registering HID with "
                + (mouseOnlyDescriptor ? "mouse-only" : "composite mouse+gamepad")
                + " descriptor.");
        BluetoothHidDeviceAppSdpSettings sdp = new BluetoothHidDeviceAppSdpSettings(
                "My TV Remote",
                "Phone as TV mouse and gamepad",
                "Nitesh Kumar",
                BluetoothHidDevice.SUBCLASS1_COMBO,
                descriptor);
        Executor executor = Executors.newSingleThreadExecutor();
        boolean ok = hidDevice.registerApp(sdp, null, null, executor, new BluetoothHidDevice.Callback() {
            @Override
            public void onAppStatusChanged(BluetoothDevice pluggedDevice, boolean registered) {
                if (registered) {
                    status("Registered as a Bluetooth mouse/gamepad.");
                    // v2.0.1: the activity opens the discoverable
                    // prompt for result (a Deny must be reported,
                    // and the 120 s window re-triggerable). Only
                    // when no listener is attached does the service
                    // fall back to opening the prompt itself.
                    if (listener != null) {
                        listener.onHidRegistered();
                    } else {
                        makeDiscoverable();
                    }
                } else {
                    status("Bluetooth HID registration was refused by the phone.");
                }
            }

            @Override
            public void onConnectionStateChanged(BluetoothDevice device, int state) {
                // v2.0.6 (audit 2, Finding 6): the framework can
                // deliver these callbacks with a null device
                // (notably DISCONNECTED after an unbonded link drop
                // — the Bravia case, and the state the stick's link
                // flaps through). device.getName() / device.equals()
                // would throw on the binder thread and kill the
                // whole process. A null device never identifies a TV.
                if (device == null) {
                    if (state == BluetoothProfile.STATE_DISCONNECTED) {
                        connectedDevice = null;
                        status("TV disconnected from Bluetooth HID.");
                    } else {
                        Log.i(TAG, "Bluetooth HID state " + state + " with no device.");
                    }
                    return;
                }
                if (state == BluetoothProfile.STATE_CONNECTED) {
                    connectedDevice = device;
                    status("TV connected over Bluetooth (" + device.getName() + ").");
                } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                    if (device.equals(connectedDevice)) {
                        connectedDevice = null;
                    }
                    status("TV disconnected from Bluetooth HID.");
                } else if (state == BluetoothProfile.STATE_CONNECTING) {
                    // v2.0.4: previously ignored, so a flap through
                    // CONNECTING was invisible in the log. Logged
                    // only — the link is not up yet.
                    Log.i(TAG, "Bluetooth HID: connecting to " + device.getName() + ".");
                } else if (state == BluetoothProfile.STATE_DISCONNECTING) {
                    // v2.0.4: same — a disconnect in progress is
                    // worth one log line before DISCONNECTED lands.
                    Log.i(TAG, "Bluetooth HID: disconnecting from " + device.getName() + ".");
                }
            }
        });
        if (!ok) {
            status("Bluetooth HID registration failed to start.");
        }
    }

    /** Makes the phone discoverable for 120s so the TV can find it to pair. */
    private void makeDiscoverable() {
        try {
            Intent discoverable = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
            discoverable.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120);
            discoverable.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(discoverable);
        } catch (Exception e) {
            status("Could not open the discoverable prompt: " + e.getMessage()
                    + " — make the phone discoverable from Bluetooth settings instead.");
        }
    }

    /** Starts air-mouse mode: gyroscope drives the cursor. */
    public boolean startMouse() {
        if (hidDevice == null) {
            status("Register Bluetooth HID first (tap \"Start Bluetooth HID\").");
            return false;
        }
        if (connectedDevice == null) {
            status("No TV connected over Bluetooth yet — pair the TV first, then start the mouse.");
            return false;
        }
        if (mode == Mode.MOUSE && !syntheticTestMode) {
            return true;
        }
        // v2.0.7: leaving the synthetic test mode hands the cursor back to the gyro.
        stopSyntheticTicker();
        stopGyro();
        mode = Mode.MOUSE;
        startGyro();
        status("Air-mouse ON — move the phone to move the TV cursor. (Bluetooth HID, not Wi-Fi.)");
        return true;
    }

    /** Starts gamepad mode: on-screen buttons send gamepad reports. */
    public boolean startGamepad() {
        if (hidDevice == null) {
            status("Register Bluetooth HID first (tap \"Start Bluetooth HID\").");
            return false;
        }
        if (connectedDevice == null) {
            status("No TV connected over Bluetooth yet — pair the TV first, then start the gamepad.");
            return false;
        }
        // v2.0.7: the synthetic test mode disables gamepad output; leaving it is explicit.
        stopSyntheticTicker();
        stopGyro();
        mode = Mode.GAMEPAD;
        gamepadButtons = 0;
        gamepadHat = 8;
        sendGamepadReport();
        status("Gamepad ON — the buttons below send gamepad reports over Bluetooth. (Home-test only: "
                + "the stick's gamepad support is unverified.)");
        return true;
    }

    /** Stops whichever HID mode is live (registration stays). */
    public void stopMode() {
        // v2.0.7: always clear held buttons on stop — a click press
        // must never stay down across a mode change or a TV switch.
        clearHeldButtons();
        stopSyntheticTicker();
        stopGyro();
        mode = Mode.OFF;
        status("Bluetooth mouse/gamepad stopped. Registration stays until \"Unregister / start over\".");
    }

    /**
     * v2.0.7: air-mouse click — button bit 0 pressed, then released
     * 40 ms later, with zero movement in both reports. The release
     * is posted on the main thread; if the mode stops first,
     * stopMode() releases synchronously instead (see
     * {@link #clearHeldButtons}).
     */
    public void sendMouseClick() {
        BluetoothHidDevice proxy = hidDevice;
        BluetoothDevice device = connectedDevice;
        if (mode != Mode.MOUSE || proxy == null || device == null) {
            return;
        }
        if (clickReleasePending) {
            return; // One click at a time; a second tap waits for the release.
        }
        sendMouseReportRaw(proxy, device, HidReportDescriptor.mouseReportData(1, 0, 0, 0));
        clickReleasePending = true;
        if (clickHandler == null) {
            clickHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        }
        if (clickReleaseRunnable == null) {
            clickReleaseRunnable = new Runnable() {
                @Override
                public void run() {
                    clickReleasePending = false;
                    BluetoothHidDevice p = hidDevice;
                    BluetoothDevice d = connectedDevice;
                    if (mode == Mode.MOUSE && p != null && d != null) {
                        sendMouseReportRaw(p, d, HidReportDescriptor.mouseReportData(0, 0, 0, 0));
                    }
                }
            };
        }
        clickHandler.postDelayed(clickReleaseRunnable, 40L);
    }

    /** v2.0.7: releases a held click button immediately (mode stop / TV switch). */
    private void clearHeldButtons() {
        if (clickReleasePending && clickHandler != null && clickReleaseRunnable != null) {
            clickHandler.removeCallbacks(clickReleaseRunnable);
        }
        clickReleasePending = false;
        BluetoothHidDevice proxy = hidDevice;
        BluetoothDevice device = connectedDevice;
        if (mode == Mode.MOUSE && proxy != null && device != null) {
            sendMouseReportRaw(proxy, device, HidReportDescriptor.mouseReportData(0, 0, 0, 0));
        }
        gamepadButtons = 0;
        gamepadHat = 8;
    }

    /**
     * v2.0.7: synthetic-report test mode. When on, the service sends
     * one fixed report — no buttons, +5 right, no vertical, no
     * wheel — every 100 ms, with the gyro listener stopped and
     * gamepad output disabled (startGamepad/startMouse turn it off).
     * The activity also disables rear-tap dispatch while it is on.
     */
    public void setSyntheticTestMode(boolean on) {
        if (on == syntheticTestMode) {
            return;
        }
        syntheticTestMode = on;
        if (on) {
            if (hidDevice == null || connectedDevice == null) {
                syntheticTestMode = false;
                status("Mouse test needs a connected TV first — pair the TV, then try again.");
                return;
            }
            stopGyro();
            mode = Mode.MOUSE;
            if (syntheticHandler == null) {
                syntheticHandler = new android.os.Handler(android.os.Looper.getMainLooper());
            }
            if (syntheticRunnable == null) {
                syntheticRunnable = new Runnable() {
                    @Override
                    public void run() {
                        if (!syntheticTestMode) {
                            return;
                        }
                        BluetoothHidDevice p = hidDevice;
                        BluetoothDevice d = connectedDevice;
                        if (mode == Mode.MOUSE && p != null && d != null) {
                            sendMouseReportRaw(p, d,
                                    HidReportDescriptor.syntheticMouseReportData());
                        }
                        if (syntheticHandler != null) {
                            syntheticHandler.postDelayed(syntheticRunnable, SYNTHETIC_INTERVAL_MS);
                        }
                    }
                };
            }
            syntheticHandler.post(syntheticRunnable);
            status("Mouse test ON — sending a fixed +5-right report every 100 ms. "
                    + "If the cursor moves, the gyro pipeline is the problem; if it does not "
                    + "move even now, the descriptor / binding is. Gyro, taps and gamepad are off.");
        } else {
            stopSyntheticTicker();
            status("Mouse test OFF — gyro control is back (tap \"Air-mouse: ON\" to resume).");
        }
    }

    private void stopSyntheticTicker() {
        syntheticTestMode = false;
        if (syntheticHandler != null && syntheticRunnable != null) {
            syntheticHandler.removeCallbacks(syntheticRunnable);
        }
    }

    /** v2.0.4: who called stopHid() — the first stack frame
     * outside this service (or "?" when it cannot be told).
     * The unregisterApp() call inside stopHid() is covered by
     * the same line: it only ever runs from stopHid(). */
    private static String stopHidCaller() {
        try {
            StackTraceElement[] stack = Thread.currentThread().getStackTrace();
            for (StackTraceElement frame : stack) {
                String cls = frame.getClassName();
                if (cls.equals(HidDeviceService.class.getName())
                        || cls.equals(Thread.class.getName())
                        || cls.startsWith("dalvik.")
                        || cls.startsWith("java.lang.")) {
                    continue;
                }
                return cls + "." + frame.getMethodName()
                        + ":" + frame.getLineNumber();
            }
        } catch (Exception ignored) {
        }
        return "?";
    }

    /** Unregisters the HID app and stops everything. */
    public void stopHid() {
        // v2.0.4: log the caller, so a future log can prove
        // whether the app or the TV dropped the link — the 6 Nov
        // home test needed exactly that answer and the log
        // could not give it.
        Log.i(TAG, "stopHid() called from " + stopHidCaller() + ".");
        // v2.0.7: release a held click button before unregistering.
        clearHeldButtons();
        stopSyntheticTicker();
        stopGyro();
        mode = Mode.OFF;
        BluetoothHidDevice proxy = hidDevice;
        if (proxy != null) {
            try {
                proxy.unregisterApp();
            } catch (Exception ignored) {
            }
            hidDevice = null;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter != null && profileListener != null && proxy != null) {
            try {
                adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy);
            } catch (Exception ignored) {
            }
        }
        connectedDevice = null;
        // v2.0.2: drop the foreground keep-alive and stop the
        // started service. stopSelf() inside onDestroy is a
        // no-op; stopHid() is idempotent, so the double call from
        // onDestroy is harmless.
        if (foregroundStarted) {
            try {
                stopForeground(true);
            } catch (Exception ignored) {
            }
            foregroundStarted = false;
        }
        stopSelf();
        status("Bluetooth HID unregistered.");
    }

    /** Gamepad: presses/releases one button (see HidReportDescriptor constants). */
    public void setGamepadButton(int buttonBit, boolean pressed) {
        if (mode != Mode.GAMEPAD) {
            return;
        }
        if (pressed) {
            gamepadButtons |= (1 << buttonBit);
        } else {
            gamepadButtons &= ~(1 << buttonBit);
        }
        sendGamepadReport();
    }

    /** Gamepad: sets the D-pad (hat) direction; use HidReportDescriptor.hatForDirection. */
    public void setGamepadHat(int hat) {
        if (mode != Mode.GAMEPAD) {
            return;
        }
        gamepadHat = hat;
        sendGamepadReport();
    }

    /** Gamepad: centres the sticks and releases all buttons. */
    public void releaseGamepad() {
        gamepadButtons = 0;
        gamepadHat = 8;
        if (mode == Mode.GAMEPAD) {
            sendGamepadReport();
        }
    }

    private void sendGamepadReport() {
        // v2.0.5 crash fix: snapshot once — connectedDevice is written
        // by onConnectionStateChanged on a binder thread and could
        // become null between the check and the call below.
        BluetoothHidDevice proxy = hidDevice;
        BluetoothDevice device = connectedDevice;
        if (proxy == null || device == null) {
            return;
        }
        // v2.0.7: the data array carries no report-ID byte (the ID
        // travels in sendReport's id argument); every report is
        // logged with its id + payload bytes, so a home-test log can
        // prove whether a drop-to-home came from an unintended
        // button bit or a malformed report.
        byte[] data = HidReportDescriptor.gamepadReportData(gamepadButtons, 128, 128, gamepadHat);
        logReport(HidReportDescriptor.REPORT_ID_GAMEPAD, data);
        proxy.sendReport(device, HidReportDescriptor.REPORT_ID_GAMEPAD, data);
    }

    /** v2.0.7: one send path for mouse reports — logs id + payload
     * bytes (the drop-to-home isolation evidence) and sends exactly
     * the data array, never a prepended ID byte. v2.1.2: counts
     * every report sent, so the Tilt tab can prove reports are
     * leaving the phone. */
    private void sendMouseReportRaw(BluetoothHidDevice proxy, BluetoothDevice device, byte[] data) {
        mouseReportsSent++;
        lastMouseReportSentMs = System.currentTimeMillis();
        logReport(HidReportDescriptor.REPORT_ID_MOUSE, data);
        proxy.sendReport(device, HidReportDescriptor.REPORT_ID_MOUSE, data);
    }

    /** v2.1.2: mouse reports sent since the service started. */
    public long mouseReportsSent() {
        return mouseReportsSent;
    }

    /** v2.1.2: uptime-ms of the last mouse report sent, or 0. */
    public long lastMouseReportSentMs() {
        return lastMouseReportSentMs;
    }

    /** v2.0.7: one log line per outgoing HID report: id + payload
     * bytes as hex. The Wi-Fi side already logs every key ("Sent
     * key: ..."); this is the Bluetooth half, so a log showing a
     * Home exit can be checked against exactly what left the phone. */
    private static void logReport(int reportId, byte[] data) {
        StringBuilder hex = new StringBuilder();
        for (int i = 0; i < data.length; i++) {
            if (i > 0) {
                hex.append(' ');
            }
            hex.append(String.format("%02X", data[i] & 0xFF));
        }
        Log.i(TAG, "HID report id=" + reportId + " data=[" + hex + "]");
    }

    private void startGyro() {
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager == null) {
            status("This phone has no gyroscope sensor.");
            mode = Mode.OFF;
            return;
        }
        gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        if (gyroSensor == null) {
            status("This phone has no gyroscope — air-mouse cannot work. Tilt-to-D-pad (below) "
                    + "needs a gyroscope too; use the on-screen D-pad instead.");
            mode = Mode.OFF;
            return;
        }
        lastGyroEventNs = -1;
        pendingDx = 0;
        pendingDy = 0;
        lastMouseReportMs = 0;
        gyroListener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                onGyro(event.values[0], event.values[1], event.values[2], event.timestamp);
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
            }
        };
        sensorManager.registerListener(gyroListener, gyroSensor, SensorManager.SENSOR_DELAY_GAME);
    }

    private void stopGyro() {
        if (sensorManager != null && gyroListener != null) {
            try {
                sensorManager.unregisterListener(gyroListener);
            } catch (Exception ignored) {
            }
        }
        gyroListener = null;
        sensorManager = null;
    }

    private void onGyro(float gx, float gy, float gz, long timestampNs) {
        // v2.0.5 crash fix: snapshot once — connectedDevice is written
        // by onConnectionStateChanged on a binder thread and could
        // become null between the check and the sendReport call below
        // (this runs on the sensor thread).
        BluetoothHidDevice proxy = hidDevice;
        BluetoothDevice device = connectedDevice;
        if (mode != Mode.MOUSE || proxy == null || device == null) {
            return;
        }
        // v2.0.7: a rear-tap candidate suppresses mouse output — the
        // interval's movement is discarded, not replayed.
        if (System.currentTimeMillis() < mouseSuppressedUntilMs) {
            pendingDx = 0;
            pendingDy = 0;
            lastGyroEventNs = timestampNs;
            return;
        }
        if (lastGyroEventNs < 0) {
            lastGyroEventNs = timestampNs;
            return;
        }
        float dt = (timestampNs - lastGyroEventNs) / 1_000_000_000f;
        lastGyroEventNs = timestampNs;
        int[] delta = GyroPointer.mouseDelta(gx, gy, gz, dt);
        pendingDx += delta[0];
        pendingDy += delta[1];
        // v2.0.7: cap a stale backlog so the cursor never lags the hand.
        if (pendingDx > MOUSE_MAX_PENDING) {
            pendingDx = MOUSE_MAX_PENDING;
        } else if (pendingDx < -MOUSE_MAX_PENDING) {
            pendingDx = -MOUSE_MAX_PENDING;
        }
        if (pendingDy > MOUSE_MAX_PENDING) {
            pendingDy = MOUSE_MAX_PENDING;
        } else if (pendingDy < -MOUSE_MAX_PENDING) {
            pendingDy = -MOUSE_MAX_PENDING;
        }
        long nowMs = System.currentTimeMillis();
        // v2.0.7: 30 reports/second, ±40 counts per report (the
        // remainder stays pending for the next report).
        if ((pendingDx != 0 || pendingDy != 0) && nowMs - lastMouseReportMs >= MOUSE_REPORT_INTERVAL_MS) {
            lastMouseReportMs = nowMs;
            int sendDx = clampToRange(pendingDx, MOUSE_MAX_DELTA_PER_REPORT);
            int sendDy = clampToRange(pendingDy, MOUSE_MAX_DELTA_PER_REPORT);
            pendingDx -= sendDx;
            pendingDy -= sendDy;
            sendMouseReportRaw(proxy, device,
                    HidReportDescriptor.mouseReportData(0, sendDx, sendDy, 0));
        }
    }

    private static int clampToRange(int value, int maxAbs) {
        return value < -maxAbs ? -maxAbs : (value > maxAbs ? maxAbs : value);
    }

    @Override
    public void onDestroy() {
        stopHid();
        super.onDestroy();
    }
}
