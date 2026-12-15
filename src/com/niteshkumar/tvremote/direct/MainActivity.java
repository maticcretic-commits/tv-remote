package com.niteshkumar.tvremote.direct;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.niteshkumar.tvremote.direct.proto.RemoteMessages;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * My TV Remote: native Android TV Remote v2 client.
 * Design v1.4.2 (Direction A): Wifi Remote's organisation and
 * Material-3 green-dark tokens, reimplemented originally in
 * code-built views — three-page bottom navigation (Remote /
 * Channels / Settings) with shared connection state, a shortcut
 * chip row of ICON-ONLY tiles on top, a 300dp hero card with a
 * custom-drawn D-pad disc and a D-pad / Number Pad switch, volume
 * + playback capsules, and a big Home key. Skiff's big-Home
 * emphasis and twin capsules are ideas only; nothing was copied
 * from Skiff (no licence), the Google TV app, or BT Remote. The
 * "paired forever" flow is unchanged: Paired state, auto-connect
 * on launch, auto-reconnect after a drop, one-click pairing with
 * the code field appearing inline when the TV asks for it. Player
 * choice (TiviMate / OwnTV), the channel-list switcher (India
 * full 847 / curated 65), and M3U playlist import live in
 * Settings. OwnTV launch is OFF by default in v1.4.2: its
 * bare-package launch value was rejected by the TV on 30 Oct
 * 2026 (connection reset, TV back at Home, nothing open) — see
 * PROTOCOL.md item 13. No WebView, no laptop bridge, no ADB.
 * All graphics are original: colours and glyph shapes drawn in
 * code; no icon, drawable, layout, or artwork was copied from
 * any app or repository, and no proprietary app was reverse
 * engineered — command-session behaviour follows the open
 * references recorded in PROTOCOL.md items 12-13.
 */
public class MainActivity extends Activity {

    // Palette: v1.6.0 glass/gradient language over the v1.5.0
    // settled layout (screens-v4 look only: dark navy + ambient
    // purple/teal/pink orbs, glass cards, gradient D-pad ring).
    // Surface pale ice-blue, near-white frosted cards, vivid
    // blue-to-violet gradient accent (v2.1.6 "3D in HD": the
    // washed-out mid-greys are gone — near-white glass, deep-navy
    // text, saturated blue-violet only on active controls).
    // RED is the not-connected colour (S8, always with words).
    private static final int BG = 0xFFEAF2FA;
    private static final int CARD = 0xF5F9FBFF;
    private static final int CARD2 = 0xCCFFFFFF;
    private static final int CARD_HIGHEST = 0xFFFFFFFF;
    private static final int TEXT = 0xFF18243B;
    private static final int SECONDARY = 0xFF485B75;
    private static final int PRIMARY = 0xFF385CFF;
    private static final int PRIMARY_CONTAINER = 0xFF5145FF;
    private static final int GREEN = 0xFF385CFF;
    private static final int RED = 0xFFE11D48;
    private static final int RED_TEXT = 0xFFF2B8B5;
    private static final int AMBER = 0xFFF59E0B;
    // v2.1.5 light glass theme: frosted panels over a pale gradient.
    // No blur anywhere (RenderEffect/blur is a lag risk on
    // low-end phones); the glass feel comes from translucent
    // fills + thin light borders, all static — no per-frame
    // animation, no animated background, low overdraw.
    private static final int BG_TOP = 0xFFEAF2FA;
    private static final int BG_BOTTOM = 0xFFE6EEF8;
    private static final int GLASS_FILL = 0xF5F9FBFF;
    private static final int GLASS_FILL_SOFT = 0xCCFFFFFF;
    private static final int GLASS_STROKE = 0x388AA0C8;
    /** v2.0.2: connected-but-off HID highlight — blue-tinted
     * glass, clearly different from plain glass (off) and from
     * the solid accent container (on). */
    private static final int CONNECTED_FILL = 0x40385CFF;

    private static final long DEFAULT_LAUNCH_DELAY_MS = 2500L;
    private static final long DEFAULT_DIGIT_GAP_MS = 200L;
    private static final int IMPORT_REQUEST_CODE = 1001;
    /** SAF picker for the v1.7.0 TV-numbering import (S1): the file
     * supplies numbers only; it never replaces the channel list. */
    private static final int NUMBERING_IMPORT_REQUEST_CODE = 1002;
    private static final int VOICE_PERMISSION_REQUEST_CODE = 1003;
    /** Bluetooth HID permission request (v1.9.0, Android 12+). */
    private static final int BLUETOOTH_PERMISSION_REQUEST_CODE = 1004;
    /** Protocol voice-mic permission request (v1.9.0; RECORD_AUDIO). */
    private static final int VOICE_MIC_PERMISSION_REQUEST_CODE = 1005;
    /** Bluetooth discoverable prompt (v2.0.1): opened for result so
     * a declined prompt is reported instead of failing silently. */
    private static final int DISCOVERABLE_REQUEST_CODE = 1006;
    /** Nuvio's package (research-verified from its public repo).
     * Launch by bare package is UNVERIFIED on this stick — the
     * option stays hidden until Nitesh confirms Nuvio is
     * configured, and is labelled unverified when shown. */
    private static final String NUVIO_PACKAGE = "com.nuvio.tv";
    /** Safety cap on a downloaded playlist file (bytes), not a channel cap. */
    private static final int MAX_PLAYLIST_BYTES = 16 * 1024 * 1024;
    /** Rows rendered per channel section (v1.5.0 crash fix): the full
     * list stays imported and searchable; only the first 100 rows are
     * inflated (v2.1.5, synthesis), with a visible footer giving the
     * true total. */
    private static final int RENDER_LIMIT = 100;
    /** Above this many parsed channels, the user confirms before the
     * import replaces the current list (v1.5.0 crash fix). */
    private static final int LARGE_PLAYLIST_CONFIRM = 2000;
    /** v1.8.0 discovery windows: the launch / reconnect resolve
     * waits 8s for the stored TV by name; a manual "Find TVs"
     * search runs 12s so slower TVs can answer. Either way the
     * stored IP is the fallback — discovery never blocks a
     * connection forever. */
    private static final long AUTO_DISCOVERY_TIMEOUT_MS = 8000;
    private static final long MANUAL_DISCOVERY_TIMEOUT_MS = 12000;

    private CertStore certStore;
    private RemoteClient client;
    private ExecutorService background;
    private ExecutorService logoExecutor;
    private LruCache<String, Bitmap> logoCache;
    /** Drives hold-to-repeat: first repeat after 400 ms, then every 250 ms. */
    private final Handler repeatHandler = new Handler(Looper.getMainLooper());
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    /** v2.0.6 (audit 2, Finding 4): set in onDestroy. Listener
     * runnables posted via runOnUiThread use the Activity's own
     * handler, so mainHandler.removeCallbacksAndMessages does NOT
     * cancel them — they must become no-ops after destroy instead
     * of touching a dead activity. Checked in appendLog,
     * refreshStatusCard and runNetworkDiagnosis, the funnels every
     * post-destroy runnable flows through. */
    private volatile boolean activityDestroyed;
    /** v2.0.6 (audit 2, Finding 5): set by a switch before it closes
     * the old session, consumed by the old session's onDisconnected
     * runnable. Audit 1's Finding B fix (cancelPendingReconnect in
     * switchProfile) cannot work on its own: the old session's
     * onDisconnected is posted AFTER switchProfile returns, so it
     * re-arms the timer the switch just cancelled. This flag is the
     * missing half — the disconnect the switch caused must never
     * schedule a reconnect. Cleared when consumed. */
    private boolean suppressNextReconnect;

    // Connection state.
    private boolean connected;
    private boolean socketOpen;
    private boolean keysReady;
    private String connectedModel = "";
    private volatile String connectedIp = "";
    private boolean connecting;
    private String lastConnectError = "";
    private boolean pairingInProgress;
    private boolean codeRequested;
    private String pairStatusText = "";
    /** True after the launch auto-connect attempt, so a failed first
     * attempt falls back quietly instead of looping. */
    private boolean autoConnectAttempted;
    /** The TV rejected the pinned identity at TLS: offer Pair again. */
    private boolean identityRejected;
    private boolean pairAgainRequested;
    private boolean userRequestedDisconnect;
    /** True once a command session was established this launch, so a
     * later drop is "unexpected" and earns auto-reconnect attempts. */
    private boolean wasEstablished;
    private int reconnectAttempts;
    private boolean reconnectLoopActive;
    /** v2.0.5 crash fix: the runnable scheduleReconnect posts. Kept so
     * a profile switch / forget / destroy can cancel it — the anonymous
     * runnable used to be un-cancellable, so a switch armed a timer
     * that fired a second connect into the new session, and a destroy
     * left a timer that fired into shut-down executors (the 6 Nov
     * "app closes when I switch the tv" report). */
    private Runnable reconnectRunnable;

    // v1.8.0 discovery: find the TV by name (mDNS), never type an IP.
    private TvDiscovery tvDiscovery;
    private boolean discovering;
    private boolean discoveryAutoResolve;
    private final java.util.LinkedHashMap<String, DiscoveryMatch.Discovered> discoveredTvs =
            new java.util.LinkedHashMap<String, DiscoveryMatch.Discovered>();
    private TextView discoveryNoteView;
    private LinearLayout discoveryListView;
    private Button findTvsButton;
    private Runnable discoveryTimeoutRunnable;
    /** v2.0.9: resolve-only discovery for the Mirror tab — the
     * mDNS search runs only to find the active TV's current
     * address (DHCP churn, 8 Nov 2026), then runs the pending
     * action. Never connects the Wi-Fi client itself (that is
     * auto-resolve's job); on timeout the action runs with the
     * saved address instead. */
    private boolean discoveryResolveOnly;
    private Runnable pendingResolveAction;

    // Slim top bar (v1.5.0): one-tap connection symbol + state.
    private View connDot;
    private TextView connLabel;
    private TextView statusLineView;
    private LinearLayout connectionTapView;
    /** Voice mic button (v1.7.0, S3): right end of the slim top
     * bar, licensed mic glyph, same 48dp size as the gear. */
    private ImageView micView;
    private Bitmap micBitmap;
    private LinearLayout pairedSummary;
    private TextView pairedSummaryText;
    private LinearLayout pairForm;
    private LinearLayout codeCard;
    private Button reconnectButton;
    private Button pairAgainButton;
    private Button forgetSmallButton;

    // Pair form.
    private EditText ipEdit;
    private EditText pairPortEdit;
    private EditText cmdPortEdit;
    private EditText nameEdit;
    private EditText codeEdit;
    private Button pairButton;
    private Button sendCodeButton;

    // Remote page (v1.5.0): fixed, no-scroll layout. The centre
    // mode (D-pad / number pad) and the volume display state are
    // pure-Java classes, desktop-tested (see test/TestMain.java).
    private final PadMode padMode = new PadMode();
    private final VolumeState volumeState = new VolumeState();
    private DpadView dpadView;
    private LinearLayout numbersWrap;
    /** v2.1.6: number-keypad button diameter for this screen —
     * 48dp on a normal phone, smaller on a short centre so the
     * four rows still fit (set in buildRemotePage). */
    private int numberButtonDp = LightGlassTheme.NUMBER_DP;
    private ModeToggleView modeDpadToggle;
    private ModeToggleView modeNumpadToggle;
    private ModeToggleView modeTypeToggle;
    private PlaybackGlyphView playPauseView;
    private PlaybackGlyphView muteView;
    private boolean playPauseIsPlaying;
    private boolean muteIsMuted;
    private FrameLayout centreWrap;
    /** v2.1.5: Remote icon labels, shown only in Recognition
     * mode (Settings toggle) — icon-only by default. Every
     * remoteControl() wrapper registers its label here. */
    private final java.util.ArrayList<TextView> recognitionLabels =
            new java.util.ArrayList<TextView>();
    private boolean recognitionMode;
    /** v2.1.5: the Remote shortcuts row — hidden on short screens
     * (usable height under 680dp); the tiles stay in Settings. */
    private LinearLayout remoteShortcutsRow;
    /** v2.1.5: Recognition-mode toggle button in Settings
     * (Controls section) — refreshed by refreshRecognitionToggle. */
    private Button recognitionToggleButton;
    /** v2.1.5: gear-sheet quick controls (built fresh per open;
     * refreshed from the live mode/routine state). */
    private Button gearMicButton;
    private Button gearMouseButton;
    private Button gearGamepadButton;
    private Button gearTiltButton;
    private Button gearArriveToggleButton;
    private Button gearBedtimeToggleButton;
    private TextView gearArriveTimeView;
    private TextView gearBedtimeTimeView;
    private ObjectAnimator connPulseAnimator;
    private Runnable hideHudRunnable;
    /** v2.1.6: the status-line HUD is currently showing a volume
     * label (so a field-50 report refreshes it in place). */
    private boolean hudShowingVolume;

    // Settings.
    private TextView launchDelayLabel;
    private TextView digitGapLabel;
    private SeekBar launchDelaySeek;
    private SeekBar digitGapSeek;
    private EditText appLinkEdit;
    private long currentLaunchDelayMs = DEFAULT_LAUNCH_DELAY_MS;
    private long currentDigitGapMs = DEFAULT_DIGIT_GAP_MS;
    private Button tivimateButton;
    private Button owntvButton;
    private TextView playerNote;
    private EditText playlistUrlEdit;
    private TextView importStatusView;
    private Button importCancelButton;
    /** Import state (v1.5.0 crash fix): one import at a time, with a
     * user-visible cancel. importCancelled is read by the streaming
     * parser on the background thread; both are volatile. */
    private volatile boolean importRunning = false;
    private volatile boolean importCancelled = false;

    // Channels screen (v2.1.0): the dedicated full-screen list.
    // The old Channels tab stacked ~500dp of card above the
    // scrolling region, so the list/grid got whatever height
    // was left — often none (8 Nov 2026: names/icons hidden).
    // The screen keeps only a title, the Now-on header, a
    // status line, search, one list line, and the list itself
    // (weight 1), so rows always have room.
    private LinearLayout channelsScreen;
    private boolean channelsScreenOpen;
    private LinearLayout channelListView;
    private ScrollView channelListScroll;
    /** v2.1.5: the channels screen's search field (48dp) — kept
     * as a field so reloadChannels() can clear it when the
     * query is reset. */
    private EditText channelSearchEdit;
    /** v2.1.5: the channels config sheet (built fresh per open)
     * and its player buttons, refreshed from the live player. */
    private AlertDialog configSheetDialog;
    private Button sheetTivimateButton;
    private Button sheetOwntvButton;
    /** v2.1.1: the Settings "Channel list" button (Playback &
     * Shortcuts) — the list switcher moved here when the
     * channel screen lost its switcher line. */
    private Button channelListButton;
    /** v2.1.0: the Manage-numbering panel — moved to Settings
     * when the Channels tab went (its tools are not daily
     * controls). */
    private TextView numberingSummaryView;
    private LinearLayout numberingBody;
    private boolean numberingExpanded = false;
    /** Channel-numbering status line (v1.7.0, S1). */
    private TextView numberingStatusView;
    /** v2.0.8: host-mismatch views. mismatchLineView is the amber
     * warning line under the Remote top bar's status line; the
     * Tilt tab carries the same warning as a card with the
     * one-tap fix. mismatchFixTarget is the resolved target
     * (null when no profile can be identified). */
    private TextView mismatchLineView;
    private LinearLayout mismatchCard;
    private TextView mismatchWarningView;
    private Button mismatchFixButton;
    private TiltTabModel.FixTarget mismatchFixTarget;
    private TextView tiltBtStatusView;
    private TextView tiltWifiStatusView;

    // ---- v1.7.0 state (S1/S3/S5/S6) ----
    /** Per-profile numbering layer, cached for the active
     * profile; reloaded on profile switch. */
    private NumberingMap numberingMap;
    private String numberingMapProfileId;
    /** Profiles whose v1.6.0 global number overrides have been
     * copied into their numbering map (one pass per profile). */
    private final Set<String> numberingMigratedProfiles = new HashSet<String>();
    /** Voice recognition (S3): created on demand, destroyed in
     * onPause/onDestroy. Never retained audio, never background. */
    private SpeechRecognizer speechRecognizer;
    private boolean voiceListening;
    private AlertDialog voiceListeningDialog;
    private TextView voiceListeningStatus;
    /** Link-YouTube helper code field (S6): on-screen only, never
     * stored, logged, or sent anywhere; cleared in onPause. */
    private EditText youtubeCodeEdit;
    /** Voice language option buttons + Nuvio toggle (S3, Settings). */
    private Button voiceLangEnButton;
    private Button voiceLangHiButton;
    private Button nuvioToggleButton;

    // ---- v1.9.0 state ----
    /** Protocol voice mic: streams mic audio to the TV over
     * RemoteVoiceBegin/Payload/End. The STT path above stays as
     * the fallback. */
    private VoiceMicStreamer voiceMicStreamer;
    private Button voiceMicButton;
    private TextView voiceMicStatusView;
    /** Tilt-to-D-pad: gyroscope tilt sends D-pad keys over the
     * protocol. Labelled in the UI as NOT a mouse — the protocol
     * has no pointer message; the real cursor is the BT HID mouse. */
    private SensorManager sensorManager;
    private Sensor gyroSensor;
    private SensorEventListener tiltListener;
    private final GyroPointer.TiltAccumulator tiltAccumulator = new GyroPointer.TiltAccumulator();
    private long lastTiltEventNs = -1;
    private boolean tiltEnabled;
    /** v2.0.8: input-mode selector — exactly one mode active at a
     * time (D-pad / Tilt / Air-mouse / Gamepad), one-at-a-time ON
     * by default. Selecting a mode stops the others, so tilt can
     * never fire while the air-mouse is moving the cursor (7 Nov
     * 2026 home test). Persisted as "input_mode" /
     * "input_exclusive". */
    private final InputMode inputMode = new InputMode();
    private Button tiltToggleButton;
    private TextView tiltStatusView;
    /** v2.0.7: orientation-based tilt (primary path). The gyro
     * integrator above stays only as the fallback for phones with
     * no gravity sensor — its bias drift is what made DOWN harder
     * than UP (see TiltControl). */
    private final TiltControl tiltControl = new TiltControl();
    private Sensor gravitySensor;
    private SensorEventListener gravityListener;
    private boolean tiltUsingOrientation;
    private Button tiltRecenterButton;
    /** v2.0.9: live tilt readout — the gravity sensor read on
     * the Tilt tab whether or not tilt keys are live, so the
     * readout can show the angles moving and name the gate that
     * holds keys back. Separate from the key-sending listener:
     * this one never sends anything. */
    private TextView tiltReadoutView;
    private SensorEventListener tiltReadoutListener;
    private long lastTiltReadoutMs;
    /** v2.1.2: per-direction tilt fire counters — the measurement
     * for the 8 Nov 2026 home test ("LEFT fires freely,
     * RIGHT/UP/DOWN struggle"). Incremented whenever a tilt key
     * is sent (either sensor path); reset on Recenter, so the
     * counts always belong to the current neutral. */
    private int tiltFiredUp;
    private int tiltFiredDown;
    private int tiltFiredLeft;
    private int tiltFiredRight;
    private TextView tiltCountsView;
    /** v2.1.2: the calibrated neutral, in plain words — a roll
     * neutral far from 0° is the visible signature of a neutral
     * taken while the phone was twisted. */
    private TextView tiltNeutralView;
    /** v2.0.7: back-of-phone double/triple-tap (experimental
     * setting, default ON for the home test). The detector lives
     * in the activity — it serves tilt mode (Wi-Fi) as well as the
     * air-mouse (Bluetooth) — and forwards suppression windows to
     * the HID service. */
    private RearTapDetector rearTapDetector;
    private Sensor tapAccelSensor;
    private Sensor tapGyroSensor;
    private SensorEventListener tapAccelListener;
    private SensorEventListener tapGyroListener;
    /** Latest gyroscope magnitude (rad/s) for the tap detector's
     * motion gate; updated by the tap gyro listener. */
    private float lastTapGyroMag;
    private boolean rearTapsEnabled = true;
    private Button rearTapToggleButton;
    /** v2.0.7: tap-anywhere-on-D-pad OK is suppressed this long
     * (uptime ms) after a rear double-tap, so the double-tap's OK
     * never fires twice in tilt mode. */
    private long suppressTiltTapOkUntilMs;
    /** v2.1.6: the Now Playing card is REMOVED — the synthesis
     * budget has no room for a standalone playback card, and
     * its transport actions live in the six-circle playback
     * row instead. The seek-gestures strip went with it (it
     * had no tested home on the TV; re-add path: a long-press
     * on the rewind/fast-forward circles, or a gear-sheet
     * toggle, once the keys are proven on the TV). */
    /** v2.0.7: HID diagnostics — mouse-only descriptor flag
     * (persisted; takes effect on the next registration) and the
     * synthetic-report test toggle. */
    private boolean hidMouseOnly;
    private Button hidMouseOnlyButton;
    private Button hidSyntheticButton;
    /** Bluetooth HID mouse/gamepad (bound service). */
    private HidDeviceService hidService;
    private boolean hidBound;
    private Button hidStartButton;
    private Button hidMouseButton;
    private Button hidGamepadButton;
    private Button hidStopButton;
    private Button hidDiscoverableButton;
    private Button hidUnregisterButton;
    private TextView hidStatusView;
    /** v2.0.3: the TV's Bluetooth address typed in Settings
     * (empty by default). Saved on the active TV's profile. */
    private EditText hidBtAddressEdit;
    private Button hidBtAddressSaveButton;
    private TextView hidBtAddressNote;
    private LinearLayout gamepadRow;
    /** v2.0.1: deadline of the current 120 s discoverable window
     * (System.currentTimeMillis), 0 when no window is open. */
    private long hidDiscoverableUntilMs;
    /** v2.0.3: address of the HID link the auto-switch already
     * handled — a link fires many status updates, but the
     * profile switch must run once per connection. Reset when
     * the link drops. */
    private String hidAutoSwitchedAddress = "";
    /** v2.0.4: sticky per-session discoverable decline — once
     * the prompt is declined (by a tap, or by the system
     * auto-cancelling it while the app is backgrounded), it is
     * never opened again that session. Discoverability stays
     * available only via the explicit "Make discoverable again"
     * button, which clears this flag. */
    private boolean hidDiscoverableDeclined;
    /** v2.0.4: the Bluetooth name of the TV the HID link is
     * actually connected to, stored next to the saved address
     * for the host-mismatch check (BtHostMismatch). Set once
     * per link, alongside hidAutoSwitchedAddress. */
    private String hidConnectedBtName = "";
    /** v2.0.4: bond-before-connect flow — the receiver, its
     * registration flag, whether a bond flow is running, the
     * address it is bonding, and a generation stamp so a stale
     * 60 s timeout can never fire after a newer flow. */
    private boolean bondReceiverRegistered;
    private boolean bondFlowActive;
    private String bondPendingAddress = "";
    private int bondGeneration;
    /** v2.0.4: listens for the bond result of the TV the direct
     * connect is pairing with. Registered only while a bond
     * flow is running (see startBondWait / finishBondWait).
     * Only the pending address is answered — a bond event for
     * any other device is ignored. */
    private final BroadcastReceiver bondReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null
                    || !BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(intent.getAction())) {
                return;
            }
            BluetoothDevice device =
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (device == null || device.getAddress() == null) {
                return;
            }
            String address = BluetoothAddress.normalize(device.getAddress());
            if (!bondFlowActive || !address.equals(bondPendingAddress)) {
                return;
            }
            int state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE,
                    BluetoothDevice.BOND_NONE);
            String when = android.text.format.DateFormat.format(
                    "HH:mm:ss", System.currentTimeMillis()).toString();
            appendLog("Bluetooth bond: " + address + " -> "
                    + BondFlow.stateName(state) + " at " + when + ".");
            if (state == BluetoothDevice.BOND_BONDED) {
                String bondedAddress = bondPendingAddress;
                finishBondWait();
                if (hidService != null) {
                    hidService.connectDirect(bondedAddress);
                }
            } else if (state == BluetoothDevice.BOND_NONE) {
                // Pairing failed or was declined on the TV side.
                finishBondWait();
                if (hidStatusView != null) {
                    hidStatusView.setText("Pairing didn't complete — the TV declined it "
                            + "or it timed out. Check the TV screen and try again.");
                }
                appendLog("Bluetooth HID: pairing did not complete — stopped, "
                        + "no discoverable prompt.");
            }
            // BOND_BONDING: still waiting — the 60 s timeout guards it.
        }
    };
    /** Daily routines (time-based; see RoutineSchedule). */
    private RoutineStore routineStore;
    private EditText arriveTimeEdit;
    private EditText bedtimeTimeEdit;
    private Button arriveToggleButton;
    private Button bedtimeToggleButton;
    private TextView routinesStatusView;

    // v2.0.0 main-screen mirrors of the v1.9.0 features: the same
    // controls as the Settings card, surfaced on the Remote page
    // so the new features are visible without opening Settings.
    // Settings keeps the full detail; these are the quick controls.
    private Button mainMicChip;
    private Button mainMouseChip;
    private Button mainGamepadChip;
    private Button mainTiltChip;
    /** v2.0.3: one-click connect — one tap links the Wi-Fi
     * remote AND Bluetooth HID together. The pending flags say
     * which sides this tap started and have not answered yet;
     * the generation stamps each tap so a stale finalize
     * runnable cannot clear a newer tap's flags. */
    private Button connectAllButton;
    private TextView connectAllStatusView;
    private boolean connectAllWifiPending;
    private boolean connectAllBtPending;
    private int connectAllGeneration;
    private Button mainArriveToggle;
    private Button mainBedtimeToggle;
    /** v2.0.1: one merged status view (was two separate note
     * views) — part of slimming the Routines card so the D-pad
     * below gets room. */
    private TextView mainRoutineLines;
    /** v2.2.0 Extras card: the expanded body (Connect, notes,
     * routine status) and its chevron. Collapsed by default —
     * the 48dp header row (chips + routine indicators) is the
     * card's face. */
    private LinearLayout extrasBody;
    private Button extrasChevronButton;
    private boolean extrasExpanded = false;
    /** v2.2.0: the Extras header's sideways chip scroller — a
     * tab swipe never starts on it (its own gesture owns the
     * horizontal drag). */
    private HorizontalScrollView extrasScroll;

    // Log (hidden by default).
    private TextView logView;
    private ScrollView logScroll;
    private Button logToggleButton;
    private boolean logVisible = false;

    // v1.4.2 navigation: three pages, one shared connection. Page
    // switches only toggle visibility (see showPage); nothing in
    // this class disconnects or reconnects on a switch.
    private final NavState navState = new NavState();
    private View remotePage;
    private ScrollView settingsPage;
    /** v2.0.8: fourth tab (Tilt) — tilt, air-mouse, gamepad and
     * the input-mode selector live here now, not on the Remote
     * tab or in Settings. */
    private ScrollView tiltPage;
    private NavIconView navRemoteButton;
    private NavIconView navSettingsButton;
    private NavIconView navTiltButton;
    /** v2.0.8: Tilt tab controls. Mode buttons select exactly one
     * input mode; the exclusive toggle turns one-at-a-time off
     * (v2.0.7 behaviour); the synthetic buttons record what the
     * user saw on the TV — the app cannot detect the cursor. */
    private Button tiltModeDpadButton;
    private Button tiltModeTiltButton;
    private Button tiltModeMouseButton;
    private Button tiltModeGamepadButton;
    private Button tiltExclusiveButton;
    private TextView tiltModeStatusView;
    private TextView syntheticResultView;
    /** v2.1.2: the synthetic mouse test auto-stops after 10 s —
     * it is a probe, not a mode. Answering also stops it. */
    private android.os.Handler syntheticAutoStopHandler;
    private Runnable syntheticAutoStopRunnable;
    private static final long SYNTHETIC_AUTO_STOP_MS = 10000L;
    /** v2.1.2: mouse reports actually sent — the discriminator
     * for "no cursor": reports flowing + no cursor means the
     * TV-side descriptor/binding; zero reports means the
     * phone-side pipeline never sent anything. */
    private TextView mouseReportsView;
    private Button syntheticMovedButton;
    private Button syntheticNoCursorButton;
    /** v2.1.0: fourth tab (Mirror) + the nav pill itself (hidden
     * in mirror fullscreen). v2.1.5: a fifth nav icon opens the
     * Channels list (the Remote tab's "Channels" button is gone). */
    private NavIconView navMirrorButton;
    private NavIconView navChannelsButton;
    private View navView;

    // v2.1.0 Mirror tab: live TV mirror (scrcpy) + stills
    // fallback. The session runs ONLY while this tab is open
    // (showPage starts it, leaving the tab / onPause / onDestroy
    // stops it) — never in the background.
    private LinearLayout mirrorPage;
    private View mirrorTitleView;
    private LinearLayout mirrorTvRow;
    private TextView mirrorTvView;
    private TextView mirrorBadgeView;
    private FrameLayout mirrorVideoWrap;
    private SurfaceView mirrorSurfaceView;
    private ImageView mirrorStillView;
    private TextView mirrorPlaceholderView;
    private TextView mirrorDrmLabelView;
    private Button mirrorExitFullscreenButton;
    private LinearLayout mirrorControlsRow1;
    private LinearLayout mirrorControlsRow2;
    private Button mirrorLiveButton;
    private Button mirrorStillsButton;
    private Button mirrorRefreshButton;
    private Button mirrorSnapshotButton;
    private Button mirrorFullscreenButton;
    private Button mirrorCheckButton;
    private TextView mirrorStatusView;
    private TextView mirrorErrorView;
    private Button mirrorRetryButton;
    private Button mirrorGoSettingsButton;
    private LinearLayout mirrorQualityRow;
    private Button mirrorQualityHighButton;
    private Button mirrorQualityLowButton;
    private View mirrorExplainerView;
    private View mirrorBatteryView;
    private final java.util.List<View> mirrorChromeViews = new ArrayList<View>();
    private MirrorSession mirrorSession;
    private MirrorDecoder mirrorDecoder;
    private AdbKeyStore mirrorKeyStore;
    private byte[] mirrorServerJar;
    private boolean mirrorSessionWanted;
    private boolean mirrorFullscreen;
    private int mirrorMode = MirrorSession.MODE_LIVE;
    private boolean mirrorLowQuality;
    /** Latest stills/probe frame (PNG bytes) — the snapshot source. */
    private byte[] mirrorLastPng;
    private boolean mirrorDrmLikely;
    private boolean mirrorSurfaceReady;
    private byte[] mirrorPendingSps;
    private byte[] mirrorPendingPps;
    private boolean mirrorDecoderConfigured;
    private final Handler mirrorProbeHandler = new Handler(Looper.getMainLooper());
    private final Runnable mirrorProbeRunnable = new Runnable() {
        @Override
        public void run() {
            if (mirrorSessionWanted && mirrorSession != null && mirrorSession.isLive()) {
                mirrorSession.probeOnce();
                mirrorProbeHandler.postDelayed(this, 10000);
            }
        }
    };

    // Honest app line (Remote page, v1.5.0: shown only when there
    // is something honest to say). "Opened" is set ONLY by our own
    // launch actions and labelled as asked-to-open; "Typing in"
    // ONLY from field-20 IME reports. Otherwise no app claim.
    private TextView appLineView;
    private String lastOpenedApp = "";
    private String typingApp = "";

    // Channels screen header line (v2.1.1): the screen's only
    // text line — "Channels — Now on: <name>" normally, and
    // the tap/result feedback ("Switching to…", "Switched
    // to…", "Last tapped:…", "Not connected…") in its place.
    // The old result line and the Now-on card were two views;
    // one line leaves the whole rest of the screen to the list.
    private TextView channelHeaderView;
    /** Channel whose sequence is running / just ran: the result
     * callback names it in the "Last tapped" line. */
    private String pendingSequenceName = "";

    // ---- v1.6.0 state (S1/S3/S4/S8/S9/S10) ----
    /** Back-first consume-once gate (S1) + report/session counters
     * feeding it. Report generations come from the client; the
     * session generation is read from the client at report time
     * (a fresh session invalidates old reports). */
    private final ImeBackGate backGate = new ImeBackGate();
    /** Sequential slider state (S3): one transaction, one pending. */
    private final ChannelStepper channelStepper = new ChannelStepper();
    /** Channel-list selection highlight (S2): the tapped row only;
     * rows are never rebuilt for a tap. */
    private View selectedChannelRow;
    private View confirmedChannelRow;
    private String selectedChannelKey = "";
    /** v2.1.0: the key of the last channel whose switch was
     * CONFIRMED ("Switched to"), or "" — the "NOW ON" tag on a
     * row follows this, not the tap. A tap marks the row; only
     * a confirmed send earns the tag. */
    private String confirmedChannelKey = "";
    /** Row-creation / image-request instrumentation (S2): counts
     * logged in Details so the home test can prove ordinary
     * selection does not recreate rows or reload logos. */
    private int channelRowsCreated;
    private int logoRequestsStarted;
    private int logoCacheHits;
    /** Queued channel request while one auto-connect attempt runs
     * (S9): a paired-but-disconnected tap tries once, then either
     * sends or explains in plain words — never a bare refusal. */
    private boolean pendingChannelQueued;
    private String pendingChannelName = "";
    private String pendingChannelAppLink = "";
    private String pendingChannelDigits = "";
    private int pendingChannelSubmitKey;
    private boolean pendingChannelSkipLaunch;
    private boolean pendingChannelBackFirst;
    private long pendingChannelImeGen;
    /** Last route-aware network diagnosis (S10), or null. */
    private NetworkDiagnosis.Result lastDiagnosis;
    private boolean diagnosisRunning;
    /** Profiles card views (S4) and network card views (S10). */
    private LinearLayout profilesListView;
    private TextView profilesNoteView;
    private TextView networkDiagnosisView;
    private Button backFirstToggleButton;
    /** Control-glyph bitmaps (Material Symbols PNGs), decoded once. */
    private final java.util.Map<String, Bitmap> controlBitmaps =
            new java.util.HashMap<String, Bitmap>();
    /** "Open <player> before switching" toggle in Settings. */
    private Button openBeforeSwitchButton;
    private Channel lastTappedChannel;

    // Type-on-TV status: whether the TV has reported a text field
    // (IME session state). Shown in the Type dialog (v1.5.0).
    private TextView typeStatusView;
    private boolean imeFieldReported;
    private String imeFieldLabel = "";

    // v2.1.11: the Type dialog NEVER auto-opens. (v2.1.10
    // auto-opened it on every IME report via the old gate;
    // removed 2 Dec 2026 — the uninvited pop-up was the
    // complaint.) The dialog opens only from the manual Type
    // toggle or the number-pad keyboard key. typeDialog is the
    // live Type dialog (null when closed). numpadEdit is the
    // hidden 0dp numeric input that turns phone-keyboard
    // digits into TV key presses.
    private AlertDialog typeDialog;
    private EditText numpadEdit;

    // Editable shortcut slots (Settings). Keys are slot ids.
    private final java.util.Map<String, EditText> slotLinkEdits =
            new java.util.HashMap<String, EditText>();
    private final java.util.Map<String, EditText> slotPackageEdits =
            new java.util.HashMap<String, EditText>();
    private EditText owntvLaunchValueEdit;
    private Button owntvLaunchToggleButton;
    /** "Open <player> now" in Settings (v1.5.0: moved off the
     * Remote page; the label follows the player choice). */
    private Button openPlayerButton;

    private List<Channel> channels = new ArrayList<Channel>();
    private String filterMode = "All"; // All, Favourites, Recent, or a group name.
    private String searchQuery = "";
    private String currentListLabel = "";
    // v2.1.8: Channels language + genre filters (chip rows above
    // the list). Persisted across relaunch via CertStore; loaded in
    // onCreate. filterMode above still carries Favourites / Recent.
    private String channelLanguageFilter = ChannelFilters.LANGUAGE_ALL;
    private String channelGenreFilter = ChannelFilters.GENRE_ALL;
    // v2.1.8: the filter chip buttons (labels carry live counts,
    // refreshed by refreshFilterChips) and the "N of 65" count line.
    private java.util.List<Button> languageChips = new java.util.ArrayList<Button>();
    private java.util.List<Button> genreChips = new java.util.ArrayList<Button>();
    private java.util.List<Button> savedChips = new java.util.ArrayList<Button>();
    private TextView channelCountView;

    // DIAG BUILD ONLY (1.3.0-diag engine, kept in v1.4.0): the pairing
    // session driven by the patched androidLib engine.
    private volatile RemoteClient.LibPairingHandle libPairingHandle;

    private final RemoteClient.Listener listener = new RemoteClient.Listener() {
        @Override
        public void onLog(final String message) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    appendLog(message);
                }
            });
        }

        @Override
        public void onChannelSequenceResult(final String summary) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    // Honest result line: the tap-time "Switching
                    // to…" line is replaced once the outcome is
                    // known. A successful send says "Switched to";
                    // a failed one keeps "Last tapped:" so a send
                    // that never reached the TV never claims a
                    // switch. (The success summary is "sent digits
                    // N + OK/Enter (…).")
                    // A finished sequence frees the stepper (v2.1.5:
                    // the sliders are gone, so nothing is queued).
                    channelStepper.finish();
                    if (channelHeaderView != null && !pendingSequenceName.isEmpty()) {
                        // v2.1.2: a send whose digits may have typed
                        // into a TV text field is NOT a switch — the
                        // 8 Nov 2026 home test had the header claim
                        // "Switched to" for channel 1 while the
                        // digits went into TiviMate's text field.
                        // The header stays "Last tapped" and NOW ON
                        // never moves for it.
                        boolean typedIntoField = summary != null
                                && summary.contains("may have typed there");
                        if (summary != null && summary.startsWith("sent digits")
                                && !typedIntoField) {
                            channelHeaderView.setText("Switched to " + pendingSequenceName
                                    + " — " + summary);
                            // v2.1.0: the switch is confirmed — the
                            // tapped row earns its NOW ON tag. The
                            // header keeps the "Switched to" text
                            // above (v2.1.1: one line, so refreshing
                            // it here would clobber the confirmation).
                            // A failed send never moves it.
                            if (confirmedChannelRow != null
                                    && confirmedChannelRow != selectedChannelRow) {
                                setChannelRowNowOn(confirmedChannelRow, false);
                            }
                            confirmedChannelKey = selectedChannelKey;
                            confirmedChannelRow = selectedChannelRow;
                            setChannelRowNowOn(selectedChannelRow, true);
                        } else {
                            channelHeaderView.setText("Last tapped: " + pendingSequenceName
                                    + " — " + summary);
                        }
                        pendingSequenceName = "";
                    }
                }
            });
        }

        @Override
        public void onStatus(final String status) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (status != null && status.startsWith("Connected — waiting")) {
                        socketOpen = true;
                        connecting = false;
                        wasEstablished = true;
                    }
                    if (status != null && status.startsWith("Connecting to")) {
                        connecting = true;
                        lastConnectError = "";
                    }
                    if (status != null && status.startsWith("Not connected")) {
                        connecting = false;
                        socketOpen = false;
                        lastConnectError = status;
                        // S10: "::" is an unbound IPv6 address, not a
                        // phone LAN address — the phone had no IPv4
                        // route to the TV (VPN / mobile data). Say so
                        // plainly and run the network check.
                        if (status.contains("/::") || status.contains("from ::")) {
                            appendLog("The phone had no local address on the TV's network "
                                    + "(shown as ::). It is probably on mobile data or a VPN. "
                                    + "Use home Wi-Fi with the VPN off, then try again. "
                                    + "See Settings → Network for both addresses.");
                            runNetworkDiagnosis(false);
                        }
                    }
                    if (status != null && (status.equals("Disconnected")
                            || status.startsWith("Not connected"))) {
                        socketOpen = false;
                    }
                    pairStatusText = status;
                    refreshStatusCard();
                }
            });
        }

        @Override
        public void onConnected(final String deviceModel, final String deviceVendor) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    connected = true;
                    keysReady = true;
                    wasEstablished = true;
                    connecting = false;
                    lastConnectError = "";
                    reconnectAttempts = 0;
                    reconnectLoopActive = false;
                    connectedModel = deviceModel;
                    connectedIp = certStore.lastIp();
                    if (mirrorSession != null) {
                        mirrorSession.setRemoteSessionLive(remoteSessionLiveTo(connectedIp));
                    }
                    pairStatusText = "Connected to " + deviceModel;
                    // New session: old IME reports are stale, and a
                    // channel tap queued behind one auto-connect
                    // attempt (S9) may now be sent.
                    volumeState.resetSession();
                    backGate.newSession(client.sessionGeneration());
                    appendLog("Connected to " + deviceVendor + " " + deviceModel
                            + " — keys are ready.");
                    refreshStatusCard();
                    dispatchQueuedChannel();
                    // v2.0.3: a Wi-Fi connect may complete a
                    // one-click run — refresh its status line.
                    refreshConnectAllStatus();
                }
            });
        }

        @Override
        public void onDisconnected(final String reason) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    boolean hadSession = wasEstablished;
                    boolean loopWasActive = reconnectLoopActive;
                    connected = false;
                    if (mirrorSession != null) {
                        mirrorSession.setRemoteSessionLive(false);
                    }
                    keysReady = false;
                    socketOpen = false;
                    connecting = false;
                    // Session ended: the volume estimate is stale.
                    volumeState.resetSession();
                    // New session: no text field has been reported yet.
                    // The IME guard must not warn from a dead session's
                    // report; fresh reports re-set it if a field is open.
                    typingApp = "";
                    imeFieldReported = false;
                    imeFieldLabel = "";
                    // S1/S3: the Back gate and the slider stepper are
                    // session-scoped — stale reports and stale pending
                    // targets must never fire in the next session.
                    backGate.invalidate();
                    channelStepper.invalidate();
                    // A queued channel tap survives an auto-reconnect
                    // loop (it may still send once the session is
                    // back); it is dropped with plain words only when
                    // no reconnect will follow.
                    boolean hadQueuedChannel = pendingChannelQueued;
                    refreshAppLine();
                    refreshTypeStatus();
                    // v2.0.6 (audit 2, Finding 5): consume the flag
                    // the switch set — a disconnect the switch caused
                    // must never schedule a reconnect, whatever the
                    // reason string says. When set, the whole
                    // reconnect / status-label chain below is skipped:
                    // the new connect owns the label now.
                    boolean switchCaused = suppressNextReconnect;
                    suppressNextReconnect = false;
                    boolean tlsReject = reason != null
                            && reason.contains("TLS handshake failed");
                    if (!switchCaused) {
                    if (tlsReject) {
                        identityRejected = true;
                        reconnectLoopActive = false;
                        pairStatusText = "The TV rejected this phone's identity — tap Pair again to re-pair.";
                        appendLog("The TV rejected the pinned identity at TLS. "
                                + "Pair again (no automatic re-pairing).");
                    } else if (!userRequestedDisconnect && (hadSession || loopWasActive)
                            && reconnectAttempts < RemoteClient.MAX_RECONNECT_ATTEMPTS) {
                        scheduleReconnect();
                    } else if (!userRequestedDisconnect && (hadSession || loopWasActive)) {
                        reconnectLoopActive = false;
                        pairStatusText = "Paired — could not reconnect. Tap Reconnect to try again.";
                        appendLog("Auto-reconnect gave up after "
                                + RemoteClient.MAX_RECONNECT_ATTEMPTS + " attempts.");
                    } else if (!userRequestedDisconnect && !autoConnectAttempted) {
                        pairStatusText = "Not connected.";
                    }
                    } // !switchCaused — the new connect owns the label.
                    // v2.0.6: a switch-caused drop must not drop a
                    // queued channel either — the new session's
                    // onConnected dispatches it; if the new connect
                    // fails, its own onDisconnected drops it then.
                    if (hadQueuedChannel && !reconnectLoopActive && !switchCaused) {
                        pendingChannelQueued = false;
                        appendLog("Still not connected, so \"" + pendingChannelName
                                + "\" was not sent. Check the phone is on the same Wi-Fi "
                                + "as the TV (VPN off), tap the dot to connect, then tap "
                                + "the channel again.");
                        if (channelHeaderView != null) {
                            channelHeaderView.setText("Not connected — \"" + pendingChannelName
                                    + "\" was not sent. Connect first (tap the dot), then tap again.");
                        }
                    }
                    wasEstablished = false;
                    refreshStatusCard();
                    // v2.0.3: a Wi-Fi drop during a one-click run
                    // must show in its status line.
                    refreshConnectAllStatus();
                }
            });
        }

        @Override
        public void onPowerState(boolean on) {
            // Power state is already written to the log by the client.
        }

        @Override
        public void onVolumeLevel(final int volumeMax, final int volumeLevel,
                                  final boolean muted) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    // Field-50 report: the only CONFIRMED volume.
                    // The status line shows it when it is showing
                    // a volume label; without a report the line
                    // shows the "~ estimate" instead.
                    volumeState.onReported(volumeMax, volumeLevel, muted);
                    refreshVolumeHud();
                    refreshMuteButton();
                }
            });
        }

        @Override
        public void onImeApp(final String appPackage, final String appLabel) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    typingApp = displayNameForPackage(appPackage, appLabel);
                    refreshAppLine();
                }
            });
        }

        @Override
        public void onImeStatus(final RemoteMessages.ImeStatus status) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (!status.appPackage.isEmpty()) {
                        typingApp = displayNameForPackage(status.appPackage, status.appLabel);
                        refreshAppLine();
                    }
                    imeFieldLabel = status.fieldLabel;
                    imeFieldReported = true;
                    // S1: feed the consume-once Back gate with this
                    // fresh report (package + session/report
                    // generations). Only a TiviMate report in the
                    // current session can ever arm the gate. A
                    // field-22 show request carries no app info and
                    // must never overwrite a field-20 report.
                    if (!status.appPackage.isEmpty()) {
                        backGate.onReport(status.appPackage,
                                client.sessionGeneration(), client.imeReportGeneration());
                    }
                    refreshTypeStatus();
                    // v2.1.11: NO auto-open. The Type dialog opens
                    // only from the manual Type toggle or the
                    // number-pad keyboard key — never on its own
                    // when the TV reports a text field. (v2.1.10
                    // auto-opened it here via the old gate;
                    // removed 2 Dec 2026.) The report still
                    // updates the status line and the Back gate
                    // above, so typing readiness is never lost —
                    // only the pop-up is gone.
                }
            });
        }
    };

    /** Display name for an IME-reported app: the TV's label when
     * present, else the known display name for a package we ship
     * (TiviMate, the five tiles), else the package string itself.
     * The 00:44 IST smoking-gun log reported an EMPTY label for
     * ar.tvplayer.tv — without this mapping the warning would read
     * "ar.tvplayer.tv" instead of "TiviMate". */
    private static String displayNameForPackage(String appPackage, String appLabel) {
        if (appLabel != null && !appLabel.isEmpty()) {
            return appLabel;
        }
        if (CertStore.TIVIMATE_LINK.equals(appPackage)) {
            return "TiviMate";
        }
        for (ShortcutSlots.Slot slot : ShortcutSlots.all()) {
            if (appPackage.equals(slot.packageName) && !slot.packageName.isEmpty()) {
                return slot.name;
            }
        }
        return appPackage;
    }

    /** Type-on-TV readiness line: ready only once the TV has
     * reported a text field. Never claims readiness otherwise. */
    private void refreshTypeStatus() {
        if (typeStatusView == null) {
            return;
        }
        if (!imeFieldReported) {
            typeStatusView.setText("Text field: none reported by the TV yet — "
                    + "open a search or text box on the TV first.");
        } else if (imeFieldLabel.isEmpty()) {
            typeStatusView.setText("Text field: reported by the TV — ready to type. "
                    + "If the text does not appear, check Details for the IME lines.");
        } else {
            typeStatusView.setText("Text field: \"" + imeFieldLabel + "\" — ready to type. "
                    + "If the text does not appear, check Details for the IME lines.");
        }
    }

    /** The honest app line, plus the IME warning on BOTH pages
     * (v1.5.0 smoking-gun fix, 31 Oct 2026): while a field-20/22
     * report is active, the Remote page's app line shows the
     * warning naming the app, and the Channels page shows the full
     * prescribed copy in its own warning line — the tap happens
     * there, so the warning must be visible there too. Otherwise
     * the last app WE asked to open, labelled as such; otherwise
     * the line hides — no app claim at all.
     *
     * <p>Clear-on-close: there is NO verified protocol message for
     * "field closed" in the handled messages, so the warning clears
     * when the session drops (disconnect handler) and optimistically
     * when Back is pressed in the app (see the Back handler); if
     * the field is still open, the TV's next IME report brings the
     * warning back. It also clears when a new app is opened
     * (setOpenedApp), and returns on the next fresh report.</p> */
    private void refreshAppLine() {
        if (appLineView == null) {
            return;
        }
        if (!typingApp.isEmpty()) {
            appLineView.setVisibility(View.VISIBLE);
            appLineView.setMaxLines(2);
            appLineView.setText("Text box open in " + typingApp
                    + " — number keys will type there. Press Back to close it, then tap again.");
        } else if (!lastOpenedApp.isEmpty()) {
            appLineView.setVisibility(View.VISIBLE);
            appLineView.setText("Asked to open: " + lastOpenedApp);
        } else {
            appLineView.setVisibility(View.GONE);
        }
    }

    private void setOpenedApp(String appName) {
        lastOpenedApp = appName;
        typingApp = "";
        refreshAppLine();
    }

    /** IME-active guard (v1.5.0 diagnostic, 31 Oct 2026): when
     * the TV has reported a text field open (field-20/22), number
     * keys land in that field, not in the player — the state
     * Nitesh's v1.4.2 paste showed ("Typing in: org.smarttube.beta")
     * while channel taps did nothing. Warn in plain words, naming
     * the app from the IME report, then let the tap proceed: the
     * tap is never swallowed, and Back is never auto-sent (its
     * side effects across apps are unverified). Returns true when
     * a warning was shown. */
    private boolean warnIfImeFieldOpen(String retryTail) {
        if (typingApp.isEmpty()) {
            return false;
        }
        String warning = "A text box is open in " + typingApp
                + " — number keys will type there. " + retryTail;
        appendLog(warning);
        if (channelHeaderView != null) {
            channelHeaderView.setText(warning);
        }
        return true;
    }

    /** Clear-on-close for the IME warning (v1.5.0 smoking-gun fix):
     * Back is the manual close Nitesh was told to press, and it is
     * sent from this app, so the warning clears optimistically the
     * moment he presses it — he can see it worked before re-tapping.
     * No-op when no field is reported open (Back is also plain
     * navigation). If the field is still open, the TV's next IME
     * report re-sets typingApp and the warning comes back. There is
     * no verified "field closed" protocol message, so this optimistic
     * clear + re-report is the honest mechanism available. */
    private void clearImeWarningAfterBack() {
        if (typingApp.isEmpty()) {
            return;
        }
        typingApp = "";
        imeFieldReported = false;
        imeFieldLabel = "";
        // A manual Back also consumes the gated report (S1): the
        // field the report described was just acted on by hand.
        backGate.invalidate();
        refreshAppLine();
        refreshTypeStatus();
        appendLog("Back sent. If the text box closed, the warning is gone — "
                + "tap a channel to try again. If it is still open, the TV "
                + "will report it again and the warning comes back.");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // v2.0.6 crash-capture: install before anything else so a
        // crash anywhere in this launch is recorded to crash-log.txt.
        CrashCapture.install(this);
        certStore = new CertStore(this);
        // v2.1.7: one-time launch-value migration (old stored
        // defaults -> new defaults; user-typed values untouched).
        certStore.migrateLaunchValuesV217();
        // v2.1.8: restore the persisted Channels language + genre
        // filters before the list first builds.
        channelLanguageFilter = certStore.channelLanguageFilter();
        channelGenreFilter = certStore.channelGenreFilter();
        client = new RemoteClient(certStore, listener, Build.MODEL, Build.MANUFACTURER);
        background = Executors.newSingleThreadExecutor();
        logoExecutor = Executors.newFixedThreadPool(4);
        logoCache = new LruCache<String, Bitmap>(40);
        currentLaunchDelayMs = certStore.launchDelayMs();
        currentDigitGapMs = certStore.digitGapMs();

        loadChannels();
        channelStepper.setList(channels.size(), channels.isEmpty() ? 0 : 1);
        backGate.setEnabled(certStore.backFirstEnabled());
        // v2.0.7 persisted diagnostics: mouse-only descriptor flag,
        // rear-tap experimental setting (default ON), seek-gesture
        // enablement (default OFF until tested on this TV/app).
        // v2.0.8: the input-mode one-at-a-time setting (default ON
        // — only one motion input ever fires at once).
        hidMouseOnly = getSharedPreferences("tv_remote_direct", MODE_PRIVATE)
                .getBoolean("hid_mouse_only", false);
        rearTapsEnabled = getSharedPreferences("tv_remote_direct", MODE_PRIVATE)
                .getBoolean("rear_taps_enabled", true);
        inputMode.setExclusive(getSharedPreferences("tv_remote_direct", MODE_PRIVATE)
                .getBoolean("input_exclusive", true));
        // v2.1.5: Recognition mode — Remote icon labels, off by
        // default (icon-only). Set in Settings; read here so the
        // Remote page builds with the right label visibility.
        recognitionMode = getSharedPreferences("tv_remote_direct", MODE_PRIVATE)
                .getBoolean("recognition_mode", false);
        buildUi();
        routineStore = new RoutineStore(this);
        voiceMicStreamer = new VoiceMicStreamer(client, new VoiceMicStreamer.Listener() {
            @Override
            public void onVoiceMicStarted(final int sessionId) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        appendLog("Voice (mic): streaming to the TV (session " + sessionId + ").");
                        refreshVoiceMicView();
                    }
                });
            }

            @Override
            public void onVoiceMicStopped(final String reason) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        appendLog(reason);
                        refreshVoiceMicView();
                    }
                });
            }

            @Override
            public void onVoiceMicError(final String reason) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        appendLog("Voice (mic): " + reason);
                        refreshVoiceMicView();
                    }
                });
            }
        });
        bindHidService();
        appendLog("Loaded " + channels.size() + " channels (" + currentListLabel + ").");
        refreshStatusCard();
        appendLog(appName() + " ready. Pair once with the TV's IP; after that it stays paired.");
        // v2.0.6: a previous crash survives the process death in
        // crash-log.txt — show its tail in the log so it can be
        // pasted back. The on-screen log alone dies with the crash.
        String lastCrash = CrashCapture.readLastCrash(this, 6000);
        if (!lastCrash.isEmpty()) {
            appendLog("PREVIOUS CRASH — copy these lines back if the app closed again:\n" + lastCrash);
        }
        appendLog("Pairing and channel control are UNTESTED here (no TV on this network). Home test steps are in the README.");
        if (!certStore.isPaired()) {
            appendLog("Not paired yet. Enter the TV IP and tap Pair with TV.");
        }
        // Paired forever: one auto-connect attempt on launch.
        if (certStore.isPaired() && !certStore.lastIp().isEmpty()
                && !certStore.pinnedFingerprint().isEmpty()) {
            autoConnectAttempted = true;
            userRequestedDisconnect = false;
            TvProfiles.Profile active = certStore.activeProfile();
            if (active != null && !active.serviceName.isEmpty()) {
                // v1.8.0: the TV's announced name is stored, so
                // resolve it by name first — an IP change since
                // last launch is found and the saved pairing is
                // reused. Falls back to the stored IP when the
                // name is not found in time.
                pairStatusText = "Finding " + active.serviceName + " on the Wi-Fi…";
                refreshStatusCard();
                startTvDiscovery(true);
            } else {
                if (active != null) {
                    appendLog("This TV was paired before names were saved — tap "
                            + "\"Find TVs on Wi-Fi\" in Settings once to link it by name.");
                }
                connectToStoredIp();
            }
        }
        // v2.1.5: first-run coach marks, once only.
        showCoachMarksIfNeeded();
    }

    /** v2.1.5: first-run coach marks — a once-only dialog naming
     * the three hints (OK disc, volume circles, mode circles),
     * shown after the first Remote build. Gated by a
     * SharedPreferences flag so it never repeats. */
    private void showCoachMarksIfNeeded() {
        if (getSharedPreferences("tv_remote_direct", MODE_PRIVATE)
                .getBoolean("coach_marks_shown_v215", false)) {
            return;
        }
        getSharedPreferences("tv_remote_direct", MODE_PRIVATE).edit()
                .putBoolean("coach_marks_shown_v215", true).apply();
        StringBuilder text = new StringBuilder();
        for (String mark : LightGlassTheme.COACH_MARKS) {
            if (text.length() > 0) {
                text.append("\n");
            }
            text.append("\u2022 ").append(mark);
        }
        new AlertDialog.Builder(this)
                .setTitle("Three things to know")
                .setMessage(text.toString())
                .setPositiveButton("Got it", null)
                .show();
    }

    /** Connects to the active TV at its stored IP with the saved
     * pairing — the pre-v1.8.0 path, kept as the fallback when the
     * TV cannot be found by name. */
    private void connectToStoredIp() {
        pairStatusText = "Paired — connecting to " + certStore.lastIp() + "…";
        refreshStatusCard();
        appendLog("Auto-connecting to the paired TV at " + certStore.lastIp() + "…");
        client.connectCommand(certStore.lastIp(), certStore.commandPort(),
                certStore.pinnedFingerprint());
    }

    /** v1.9.0: the phone's hardware volume buttons drive the TV
     * while the remote is connected, instead of changing the
     * phone's own volume. When not connected they behave normally
     * (the call falls through to super). Held buttons repeat, like
     * the on-screen volume keys. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (client != null && client.isConnected()
                && (keyCode == KeyEvent.KEYCODE_VOLUME_UP
                || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE)) {
            int remoteKey;
            String label;
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                remoteKey = RemoteMessages.KEY_VOLUME_UP;
                label = "Volume up";
            } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                remoteKey = RemoteMessages.KEY_VOLUME_DOWN;
                label = "Volume down";
            } else {
                remoteKey = RemoteMessages.KEY_VOLUME_MUTE;
                label = "Mute";
            }
            client.sendKey(remoteKey, label + " (phone volume button)");
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        destroyVoiceRecognizer();
        stopVoiceMicStreamer();
        stopTilt();
        stopTiltReadout();
        // v2.1.0: the mirror never runs while the app is in the
        // background (no background mirroring, ever).
        stopMirrorSession();
        // v1.8.0: a TV search never runs while the app is in the
        // background (it holds a multicast lock).
        stopTvDiscovery();
        // S6: the YouTube link code lives only on its screen.
        if (youtubeCodeEdit != null) {
            youtubeCodeEdit.setText("");
        }
        saveSettings();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // v1.7.0: a recognizer never survives a pause; keep the mic
        // button's state honest after returning.
        refreshMicView();
        refreshVoiceMicView();
        if (tiltEnabled) {
            startTilt();
        }
        // v2.0.9: the live readout runs again while the Tilt tab
        // is open, even when tilt keys are paused.
        if (navState.isTilt()) {
            startTiltReadout();
        }
        // v2.1.0: onPause stops the mirror; coming back to the
        // Mirror tab restarts it.
        if (navState.isMirror()) {
            startMirrorSession();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        activityDestroyed = true;
        destroyVoiceRecognizer();
        stopVoiceMicStreamer();
        stopTilt();
        stopRearTapListeners();
        stopMirrorSession();
        // v2.0.5 crash fix: no pending callback may fire after this
        // point into the executors shut down below — cancel the
        // reconnect timer, drop every other posted runnable (HUD
        // hides, repeats, finalize notes), and stop the D-pad repeat.
        // Callbacks posted from binder / executor threads after this
        // line are covered by RemoteClient's own shutdown guard.
        cancelPendingReconnect();
        mainHandler.removeCallbacksAndMessages(null);
        repeatHandler.removeCallbacksAndMessages(null);
        if (dpadView != null) {
            dpadView.cancelRepeat();
        }
        unbindHidService();
        // v2.0.4: a bond flow must not outlive the activity —
        // unregister the receiver and drop the pending flow.
        finishBondWait();
        stopTvDiscovery();
        if (libPairingHandle != null) {
            libPairingHandle.abort();
            libPairingHandle = null;
        }
        client.shutdown();
        background.shutdownNow();
        logoExecutor.shutdownNow();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        // v2.0.1: the discoverable prompt is opened for result so
        // a Deny is reported plainly (v2.0.0 fired it from the
        // service and a Deny failed silently). RESULT_OK carries
        // the granted duration; the deadline text was set when the
        // prompt opened.
        if (requestCode == DISCOVERABLE_REQUEST_CODE) {
            if (resultCode == RESULT_OK) {
                appendLog("Bluetooth HID: phone discoverable until "
                        + QuickControls.discoverableUntilText(hidDiscoverableUntilMs) + ".");
            } else {
                // v2.0.4: sticky for the session — a decline (tap
                // or system auto-cancel while backgrounded) must
                // never re-open the prompt by itself. The explicit
                // "Make discoverable again" button still can.
                hidDiscoverableDeclined = true;
                if (hidStatusView != null) {
                    hidStatusView.setText("Discoverable prompt declined — the TV cannot see "
                            + "the phone. Tap \"Make discoverable again\" to retry.");
                }
                appendLog("Bluetooth HID: discoverable prompt declined.");
            }
            return;
        }
        if (requestCode == NUMBERING_IMPORT_REQUEST_CODE) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                if (numberingStatusView != null) {
                    numberingStatusView.setText("Numbering import cancelled — nothing changed.");
                }
                return;
            }
            handleNumberingFilePicked(data.getData());
            return;
        }
        if (requestCode != IMPORT_REQUEST_CODE || resultCode != RESULT_OK || data == null
                || data.getData() == null) {
            return;
        }
        final Uri uri = data.getData();
        if (importRunning) {
            importStatusView.setText("An import is already running — wait, or tap Cancel import.");
            return;
        }
        beginImport();
        importStatusView.setText("Reading the playlist file…");
        background.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    // v1.5.0: the file stream feeds the streaming parser
                    // through the same byte cap as downloads — the old
                    // path had NO size cap at all.
                    InputStream in = getContentResolver().openInputStream(uri);
                    parseAndFinish(in, "");
                } catch (final Exception e) {
                    importFailed("Could not read that file: " + e.getMessage(),
                            "Playlist file import failed: " + e.getMessage());
                }
            }
        });
    }

    // ------------------------------------------------------------------
    // Auto-reconnect
    // ------------------------------------------------------------------

    private void scheduleReconnect() {
        final int attempt = reconnectAttempts;
        final long delay = RemoteClient.reconnectDelayMs(attempt);
        reconnectAttempts++;
        reconnectLoopActive = true;
        pairStatusText = "Connection dropped — reconnecting (attempt " + reconnectAttempts
                + " of " + RemoteClient.MAX_RECONNECT_ATTEMPTS + ")…";
        appendLog("Connection dropped. Reconnecting in " + (delay / 1000) + "s (attempt "
                + reconnectAttempts + " of " + RemoteClient.MAX_RECONNECT_ATTEMPTS
                + ", no re-pairing).");
        refreshStatusCard();
        // v2.0.5: tracked (see reconnectRunnable) so a switch or a
        // destroy can cancel it.
        reconnectRunnable = new Runnable() {
            @Override
            public void run() {
                if (userRequestedDisconnect || !certStore.isPaired()) {
                    reconnectLoopActive = false;
                    refreshStatusCard();
                    return;
                }
                // v2.0.5: a session that came up meanwhile (the new TV
                // after a switch, or an in-flight connect) must not get
                // a second connect fired at it — the old session's
                // timer is stale. The in-flight connect resolves on
                // its own and schedules the next attempt if it fails.
                if (connected || connecting) {
                    reconnectLoopActive = false;
                    refreshStatusCard();
                    return;
                }
                reconnectWithNameResolution();
            }
        };
        mainHandler.postDelayed(reconnectRunnable, delay);
    }

    /** v2.0.5: cancels a pending reconnect timer (switch / forget /
     * destroy). The old session's drop must never reconnect the new TV. */
    private void cancelPendingReconnect() {
        if (reconnectRunnable != null) {
            mainHandler.removeCallbacks(reconnectRunnable);
            reconnectRunnable = null;
        }
        reconnectLoopActive = false;
        reconnectAttempts = 0;
    }

    /** v1.8.0: a reconnect after a drop resolves the stored TV
     * by its announced name first (it may have moved), and falls
     * back to the stored IP when the name is not found in time.
     * A search already running is left alone — the stored IP is
     * used instead of queueing a second search. */
    private void reconnectWithNameResolution() {
        // v2.0.5: never fire a second connect at a live session — a
        // stale timer from the previous TV must stay silent.
        if (connected && keysReady) {
            reconnectLoopActive = false;
            return;
        }
        TvProfiles.Profile active = certStore.activeProfile();
        if (active != null && !active.serviceName.isEmpty() && !discovering) {
            startTvDiscovery(true);
            return;
        }
        client.connectCommand(certStore.lastIp(), certStore.commandPort(),
                certStore.pinnedFingerprint());
    }

    // ------------------------------------------------------------------
    // Data
    // ------------------------------------------------------------------

    private void loadChannels() {
        String source = certStore.listSource();
        try {
            if (CertStore.LIST_IMPORTED.equals(source) && certStore.hasImportedChannels()) {
                // v1.5.0: parse the persisted text directly — no UTF-8
                // byte[] copy of a multi-MB string on the main thread.
                channels = ChannelStore.loadText(certStore.importedChannelsText());
                currentListLabel = "imported playlist";
            } else {
                String asset = CertStore.LIST_CURATED.equals(source)
                        ? "channels-curated.txt" : "channels-india.txt";
                InputStream in = getAssets().open(asset);
                try {
                    channels = ChannelStore.load(in);
                } finally {
                    in.close();
                }
                currentListLabel = CertStore.LIST_CURATED.equals(source)
                        ? "curated 65" : "India full";
            }
            appendLogSafe("Loaded " + channels.size() + " channels (" + currentListLabel + ").");
            // Loads the profile map (migrating v1.6.0 corrections
            // once) and updates the numbering status line.
            refreshNumberingStatus();
        } catch (Exception e) {
            appendLogSafe("Could not load channel list: " + e.getMessage());
            channels = new ArrayList<Channel>();
            currentListLabel = "none";
        }
    }

    private void reloadChannels() {
        filterMode = "All";
        // v2.1.8: a new list has new groups, so stale language /
        // genre filters go back to All with the list (and the reset
        // is persisted, so a relaunch after a list switch does not
        // re-apply them). The curated 65 keep their filters across
        // a plain relaunch — onCreate loads them, it never calls
        // this method.
        channelLanguageFilter = ChannelFilters.LANGUAGE_ALL;
        channelGenreFilter = ChannelFilters.GENRE_ALL;
        certStore.setChannelLanguageFilter(ChannelFilters.LANGUAGE_ALL);
        certStore.setChannelGenreFilter(ChannelFilters.GENRE_ALL);
        searchQuery = "";
        if (channelSearchEdit != null) {
            channelSearchEdit.setText("");
        }
        loadChannels();
        channelStepper.setList(channels.size(), channels.isEmpty() ? 0 : 1);
        rebuildChannelList();
        refreshChannelHeader();
    }

    private void appendLogSafe(String message) {
        // Called before the UI exists (loadChannels runs before buildUi).
        if (logView != null) {
            appendLog(message);
        }
    }

    private int effectiveNumber(Channel channel) {
        // v1.7.0 (S1): manual override wins, then the imported /
        // calibrated number, then a v1.6.0 global correction
        // (read-only legacy fallback, migrated into the profile
        // map by migrateLegacyNumbering), then the seed.
        NumberingMap map = numberingMap();
        Integer override = map.overrideFor(channel.overrideKey());
        if (override != null) {
            return override.intValue();
        }
        Integer imported = map.importedFor(channel.overrideKey());
        if (imported != null) {
            return imported.intValue();
        }
        if (certStore.hasNumberOverride(channel.overrideKey())) {
            return certStore.numberOverride(channel.overrideKey(), channel.seedNumber);
        }
        return channel.seedNumber;
    }

    /** The active profile's numbering map, cached. Reloads (and
     * migrates legacy corrections) when the profile changes. */
    private NumberingMap numberingMap() {
        TvProfiles.Profile active = certStore.activeProfile();
        String pid = active == null ? "" : active.id;
        if (numberingMap == null || !pid.equals(numberingMapProfileId)) {
            numberingMapProfileId = pid;
            numberingMap = certStore.numberingMapFor(pid);
            migrateLegacyNumbering();
        }
        return numberingMap;
    }

    private void saveNumberingMap() {
        TvProfiles.Profile active = certStore.activeProfile();
        certStore.saveNumberingMap(active == null ? "" : active.id, numberingMap());
    }

    /** One pass per profile: v1.6.0 stored number corrections
     * globally ("num_" keys). Copy each loaded channel's legacy
     * correction into this profile's override layer once, so the
     * corrections survive and Reset-all can clear them. Legacy
     * keys are never written again after this copy. Called only
     * from numberingMap(), which has already loaded the map. */
    private void migrateLegacyNumbering() {
        TvProfiles.Profile active = certStore.activeProfile();
        String pid = active == null ? "" : active.id;
        if (numberingMigratedProfiles.contains(pid)) {
            return;
        }
        numberingMigratedProfiles.add(pid);
        boolean changed = false;
        for (Channel channel : channels) {
            String key = channel.overrideKey();
            if (!numberingMap.hasOverride(key)
                    && certStore.hasNumberOverride(key)) {
                numberingMap.setOverride(key,
                        certStore.numberOverride(key, channel.seedNumber));
                changed = true;
            }
        }
        if (changed) {
            saveNumberingMap();
        }
    }

    private void refreshNumberingStatus() {
        if (numberingStatusView == null) {
            return;
        }
        NumberingMap map = numberingMap();
        TvProfiles.Profile active = certStore.activeProfile();
        String tv = active == null ? "" : " · " + active.name;
        String undo = certStore.numberingUndoFor(active == null ? "" : active.id).isEmpty()
                ? "" : " · undo available";
        numberingStatusView.setText("Numbering: " + map.overrideCount() + " manual, "
                + map.importedCount() + " imported numbers" + tv + undo
                + ". Manual numbers always win; Reset all restores playlist order.");
    }

    private Channel findChannel(String key) {
        for (Channel channel : channels) {
            if (channel.overrideKey().equals(key)) {
                return channel;
            }
        }
        return null;
    }

    private List<String> groupNames() {
        LinkedHashSet<String> groups = new LinkedHashSet<String>();
        for (Channel channel : channels) {
            groups.add(channel.group);
        }
        return new ArrayList<String>(groups);
    }

    // ------------------------------------------------------------------
    // UI helpers (all original, code-built; no artwork from any app)
    // ------------------------------------------------------------------

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }

    private float sp(int value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value,
                getResources().getDisplayMetrics());
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    /** v2.0.0 glass panel: translucent fill + thin light border.
     * Used for cards, buttons and chips so the whole app reads as
     * one frosted-glass surface over the shell gradient. */
    private GradientDrawable glass(int fillArgb, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fillArgb);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), GLASS_STROKE);
        return drawable;
    }

    /** v2.2.0 depth system: one shared 3D drawable set for every
     * button, chip, card and pill. The drawable (DepthDrawable)
     * draws the shadow + face gradient + top sheen; the numbers
     * (resting 2dp / pressed 0dp / selected 4dp / important 5dp)
     * live in DepthStyle. Glass / rounded stay for the
     * non-interactive surfaces (status strip, bubbles, inputs). */
    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    private DepthDrawable depth(int fill, int radiusDp) {
        return DepthDrawable.resting(fill, dp(radiusDp), density());
    }

    /** v2.1.6: resting surface at a synthesis elevation (dish
     * 8dp, bottom nav 12dp, top pill 4dp). */
    private DepthDrawable depthElevated(int fill, int radiusDp, int elevationDp) {
        return DepthDrawable.restingElevated(fill, dp(radiusDp), density(), elevationDp);
    }

    /** v2.1.6: recessed surface — 0dp, no shadow, a darker
     * inset panel (the centre panel behind the D-pad). */
    private DepthDrawable recessed(int fill, int radiusDp) {
        return DepthDrawable.recessed(fill, dp(radiusDp), density());
    }

    private DepthDrawable depthSelected(int radiusDp) {
        return DepthDrawable.selected(PRIMARY_CONTAINER, dp(radiusDp), density());
    }

    private DepthDrawable depthImportant(int radiusDp) {
        return DepthDrawable.important(PRIMARY, dp(radiusDp), density());
    }

    /** v2.1.5: the raised 3D gradient disc — blue to violet with
     * the depth system's shadow layers + top sheen. radiusDp is
     * half the button's diameter, so the rounded rect draws as a
     * circle. Used for every active/selected circular button
     * (OK disc, mode circles, bottom-nav disc, pressed sound and
     * number circles). */
    private DepthDrawable gradientDisc(int radiusDp, int depthState) {
        return DepthDrawable.gradient(LightGlassTheme.gradientStops(),
                dp(radiusDp), density(), depthState);
    }

    /** v2.1.6: gradient disc at a synthesis elevation (OK 10dp,
     * pressed sound/number discs 5dp). */
    private DepthDrawable gradientDisc(int radiusDp, int depthState, int elevationDp) {
        return DepthDrawable.gradientElevated(LightGlassTheme.gradientStops(),
                dp(radiusDp), density(), depthState, elevationDp);
    }

    /** v2.1.5: the raised 3D white-glass disc — the idle state of
     * every circular button. Same depth system, half-size radius,
     * so the surface reads as a raised circle, not a flat disc. */
    private DepthDrawable glassDisc(int radiusDp) {
        return depth(GLASS_FILL, radiusDp);
    }

    /** v2.1.6: white-glass disc at a synthesis elevation
     * (ordinary Remote buttons 5dp). */
    private DepthDrawable glassDisc(int radiusDp, int elevationDp) {
        return depthElevated(GLASS_FILL, radiusDp, elevationDp);
    }

    /** Toggle background: important (bright green, 5dp) when on,
     * resting glass (2dp) when off. Used by every Settings toggle
     * and the mirror quality buttons. */
    private void setToggleBackground(Button button, boolean on) {
        if (button == null) {
            return;
        }
        button.setBackground(on ? depthImportant(16) : depth(GLASS_FILL, 16));
    }

    /** v2.1.5 shell background: pale gradient with two soft
     * decorative orbs (LightGlassBackground). One drawable,
     * drawn once — no animation. */
    private Drawable shellGradient() {
        return new LightGlassBackground();
    }

    /** v2.0.0 quick-chip state: ON is the accent container with
     * accent text; OFF is plain glass. Mirrors the Settings
     * controls' meaning without duplicating their handlers. */
    private void styleQuickChip(Button chip, boolean on) {
        if (chip == null) {
            return;
        }
        chip.setBackground(on ? depthSelected(16) : depth(GLASS_FILL, 16));
        chip.setTextColor(on ? Color.WHITE : TEXT);
        chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** v2.0.2 HID control state — three visibly different states
     * for the Air-mouse / Gamepad chip and the Settings buttons.
     * The rule lives in QuickControls.hidState() (desktop-tested):
     * ON (mode running) is the solid accent container, CONNECTED
     * (link up, mode off) is a green-tinted glass highlight with
     * accent text, OFF (no link) is plain glass. Nitesh's
     * requirement (6 Nov 2026): the chip must be HIGHLIGHTED when
     * connected, so a paired TV is obvious at a glance. */
    private void styleHidControl(Button control, boolean on, boolean connected) {
        if (control == null) {
            return;
        }
        switch (QuickControls.hidState(connected, on)) {
            case ON:
                control.setBackground(depthSelected(16));
                control.setTextColor(Color.WHITE);
                control.setTypeface(Typeface.DEFAULT_BOLD);
                break;
            case CONNECTED:
                control.setBackground(depth(CONNECTED_FILL, 16));
                control.setTextColor(PRIMARY);
                control.setTypeface(Typeface.DEFAULT_BOLD);
                break;
            default:
                control.setBackground(depth(GLASS_FILL, 16));
                control.setTextColor(TEXT);
                control.setTypeface(Typeface.DEFAULT);
                break;
        }
    }

    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout horizontal() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

    /** A glass card: rounded corners, translucent fill, thin
     * light border (v2.0.0 — was a flat navy card before).
     * v2.2.0: the card is a resting 3D surface (2dp) from the
     * shared depth set, so cards lift off the shell gradient. */
    private LinearLayout card() {
        LinearLayout layout = vertical();
        layout.setBackground(depth(GLASS_FILL, 24));
        layout.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        layout.setLayoutParams(params);
        return layout;
    }

    private TextView cardTitle(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(TEXT);
        return view;
    }

    private TextView section(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(TEXT);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        params.bottomMargin = dp(2);
        view.setLayoutParams(params);
        return view;
    }

    private TextView note(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        view.setTextColor(SECONDARY);
        return view;
    }

    private TextView label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(TEXT);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        return view;
    }

    private Button makeButton(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextColor(TEXT);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        button.setBackground(depth(GLASS_FILL, 16));
        button.setPadding(dp(16), dp(8), dp(16), dp(8));
        button.setOnClickListener(listener);
        button.setMinHeight(dp(48));
        return button;
    }

    private Button primaryButton(String text, View.OnClickListener listener) {
        Button button = makeButton(text, listener);
        button.setBackground(depthImportant(16));
        button.setTextColor(Color.WHITE);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        return button;
    }

    private Button optionButton(String text, boolean selected, View.OnClickListener listener) {
        Button button = makeButton(text, listener);
        button.setBackground(selected ? depthImportant(16) : depth(GLASS_FILL, 16));
        button.setTextColor(selected ? Color.WHITE : TEXT);
        button.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return button;
    }

    /** v2.0.0 main-screen quick chip: glass, weight 1 in its row,
     * 13sp label so four chips fit a phone width. State styling
     * comes from styleQuickChip, refreshed with the Settings
     * controls. */
    private Button quickChip(String text, View.OnClickListener listener) {
        Button chip = makeButton(text, listener);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.rightMargin = dp(6);
        chip.setLayoutParams(params);
        styleQuickChip(chip, false);
        return chip;
    }

    /** A quick chip sized to its content for a horizontally
     * scrolling row (weight is meaningless there — the row is
     * wider than the screen). Used by the Extras header row. */
    private void sizeChipForScroll(Button chip) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = dp(6);
        chip.setLayoutParams(params);
    }

    /** v2.2.0: expands / collapses the Extras card body. The
     * collapsed row (chips + routine indicators + chevron) is
     * always visible; the body holds Connect, the notes and the
     * routine status lines. */
    private void setExtrasExpanded(boolean expanded) {
        extrasExpanded = expanded;
        if (extrasBody != null) {
            extrasBody.setVisibility(expanded ? View.VISIBLE : View.GONE);
        }
        if (extrasChevronButton != null) {
            extrasChevronButton.setText(expanded ? "\u25BE" : "\u25B8");
            extrasChevronButton.setContentDescription(expanded
                    ? "Extras — tap to collapse." : "Extras — tap to expand.");
        }
    }

    /** Drops the trailing margin on a row's last child so the row
     * ends flush with the card edge (same as the shortcut tiles). */
    private void trimLastMargin(LinearLayout row) {
        View last = row.getChildAt(row.getChildCount() - 1);
        if (last != null) {
            LinearLayout.LayoutParams params =
                    (LinearLayout.LayoutParams) last.getLayoutParams();
            params.rightMargin = 0;
            last.setLayoutParams(params);
        }
    }

    private EditText makeEdit(String hint, int inputType) {
        EditText edit = new EditText(this);
        edit.setHint(hint);
        edit.setHintTextColor(SECONDARY);
        edit.setTextColor(TEXT);
        edit.setBackground(glass(GLASS_FILL, 16));
        edit.setInputType(inputType);
        edit.setMinHeight(dp(48));
        edit.setPadding(dp(14), dp(8), dp(14), dp(8));
        return edit;
    }

    private void tintSeekBar(SeekBar seekBar) {
        ColorStateList amber = ColorStateList.valueOf(PRIMARY);
        seekBar.setProgressTintList(amber);
        seekBar.setThumbTintList(amber);
    }

    // ------------------------------------------------------------------
    // UI construction (v1.4.2): three pages under one bottom
    // navigation bar. The pages share every field in this class —
    // connection, pairing, channels, last-opened app — so switching
    // pages never drops the session, restarts pairing, or restarts
    // a channel change. Order: Remote -> Channels -> Settings.
    // ------------------------------------------------------------------

    // ------------------------------------------------------------------
    // UI construction (v1.5.0): clean minimal Remote page that fits
    // one screen with NO scroll; Channels and Settings stay
    // scrollable pages. All pages share the connection state, so
    // switching pages never drops the session. The Remote page has
    // no big in-app title and no manual paragraphs: a slim top
    // bar, a mode row, the big diamond pad with edge sliders, one
    // playback row, one Home/Back/Menu row, and five tiles.
    // ------------------------------------------------------------------

    /** The display name, from the single source: res/values
     * strings.xml app_name. Renaming the app is a one-string
     * change there. */
    private String appName() {
        return getString(R.string.app_name);
    }

    /** True when the phone has animations turned off: slides and
     * bounces become a simple fade, per the research spec. */
    private boolean reducedMotion() {
        try {
            float scale = Settings.Global.getFloat(getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return scale == 0f;
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Shared press feedback (research section 2): a short haptic
     * tick plus a 0.96 scale pulse (~150 ms); a plain fade when
     * motion is reduced. Called on every control's press. */
    private void pressFeedback(final View v) {
        if (v == null) {
            return;
        }
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (reducedMotion()) {
            v.setAlpha(0.55f);
            v.postDelayed(new Runnable() {
                @Override
                public void run() {
                    v.setAlpha(1f);
                }
            }, 120);
            return;
        }
        v.animate().cancel();
        v.setScaleX(0.96f);
        v.setScaleY(0.96f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
    }

    /** Height of the system status bar. The shell is padded by
     * this plus a margin, so nothing on any page is ever drawn
     * under the status bar / notifications (the v1.4.2 overlap
     * complaint). No fullscreen flags are set anywhere. */
    private int statusBarHeightPx() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) {
            return getResources().getDimensionPixelSize(id);
        }
        return dp(24);
    }

    /** Screen width in dp (v2.1.6: the D-pad caps its dish
     * diameter against it). */
    private int screenWidthDp() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        return (int) (metrics.widthPixels / metrics.density);
    }

    private void buildUi() {
        LinearLayout shell = vertical();
        shell.setBackground(shellGradient());
        shell.setPadding(0, statusBarHeightPx() + dp(8), 0, 0);
        LinearLayout content = vertical();
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        content.setLayoutParams(contentParams);
        shell.addView(content);

        // v2.1.5: the Remote page does NOT scroll — it is one
        // fixed screen (the stack is 576dp with shortcuts, 516dp
        // without; see LightGlassTheme.fitsOneScreen). The other
        // pages stay ScrollViews.
        LinearLayout remoteInner = buildRemotePage();
        remoteInner.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        remotePage = remoteInner;
        content.addView(remotePage);

        // v2.1.0: no Channels tab — the channels screen is a
        // full-screen list built below (buildChannelsScreen)
        // and opened from the Remote tab's "Channels" button.
        // It lives in the content area and covers the current
        // tab while open (nav hidden).
        buildChannelsScreen(content);

        mirrorPage = buildMirrorPage(content);

        // v2.0.8: Tilt tab — fourth page (Remote / Mirror /
        // Tilt / Settings). Tilt, air-mouse, gamepad and
        // the input-mode selector live here now; the Remote tab
        // keeps only the essentials.
        tiltPage = makePage(content);
        LinearLayout tiltRoot = pageRoot(tiltPage);
        tiltRoot.addView(pageTitle("Tilt", "Motion input — one at a time"));
        buildTiltPage(tiltRoot);
        tiltRoot.addView(pageFooter());

        settingsPage = makePage(content);
        LinearLayout settingsRoot = pageRoot(settingsPage);
        settingsRoot.addView(pageTitle("Settings", ""));
        // v2.1.5: grouped Settings — eight collapsible sections
        // (synthesis). Every existing card is preserved inside
        // its section; Routines was extracted from the Controls
        // card into its own card, and the numbering panel is its
        // own Channels section. The Playback & Shortcuts card
        // stays one card (player + list switcher + shortcuts +
        // text field + OwnTV launch + import + timings are built
        // as one method — splitting it is not clean).
        LinearLayout tvPairingBody = settingsSection(settingsRoot,
                "TV & Pairing", "Paired TVs and pairing", true);
        buildProfilesCard(tvPairingBody);
        buildPairCard(tvPairingBody);
        LinearLayout networkBody = settingsSection(settingsRoot,
                "Network", "Connection and diagnosis", false);
        buildNetworkCard(networkBody);
        LinearLayout controlsBody = settingsSection(settingsRoot,
                "Controls", "Voice, Bluetooth & HID", false);
        buildV19Card(controlsBody);
        LinearLayout shortcutsBody = settingsSection(settingsRoot,
                "Shortcuts", "Player, shortcuts, volume", false);
        buildSettingsCard(shortcutsBody);
        LinearLayout channelsBody = settingsSection(settingsRoot,
                "Channels", "Channel numbers", false);
        buildNumberingPanel(channelsBody);
        LinearLayout routinesBody = settingsSection(settingsRoot,
                "Routines", "Daily arrive-home and bedtime", false);
        buildRoutinesCard(routinesBody);
        LinearLayout detailsBody = settingsSection(settingsRoot,
                "Details", "Version and log", false);
        buildDetailsCard(detailsBody);
        LinearLayout helpBody = settingsSection(settingsRoot,
                "Help", "How to use the remote", false);
        buildHelpCard(helpBody);
        settingsRoot.addView(pageFooter());

        navView = buildBottomNav();
        // v2.1.5: the white pill floats 12dp above the bottom edge
        // and never grows wider than 360dp (centred on wide phones).
        DisplayMetrics navMetrics = getResources().getDisplayMetrics();
        int screenWidthDp = (int) (navMetrics.widthPixels / navMetrics.density);
        int navSideMarginDp = Math.max(12, (screenWidthDp - 360) / 2);
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        navParams.leftMargin = dp(navSideMarginDp);
        navParams.rightMargin = dp(navSideMarginDp);
        navParams.bottomMargin = dp(12);
        navView.setLayoutParams(navParams);
        shell.addView(navView);
        setContentView(shell);
        // v2.2.0: guarded tab swipe on every page (see
        // attachTabSwipe — the D-pad, the chip scrollers and the
        // search box are excluded).
        attachTabSwipe(remotePage);
        attachTabSwipe(mirrorPage);
        attachTabSwipe(tiltPage);
        attachTabSwipe(settingsPage);
        showPage(NavState.PAGE_REMOTE);
    }

    private ScrollView makePage(LinearLayout content) {
        ScrollView page = new ScrollView(this);
        page.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(page);
        return page;
    }

    private LinearLayout pageRoot(ScrollView page) {
        LinearLayout root = vertical();
        root.setPadding(dp(16), dp(12), dp(16), dp(24));
        page.addView(root);
        return root;
    }

    /** v2.2.0: page title with the Halo-Dial logo at the left
     * (28dp) — the same mark as the Remote header (32dp) and the
     * launcher icon, drawn originally in code. */
    private LinearLayout pageTitle(String titleText, String subtitle) {
        LinearLayout row = horizontal();
        row.setGravity(Gravity.CENTER_VERTICAL);
        HaloDialView logo = new HaloDialView(this);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        logoParams.rightMargin = dp(10);
        logo.setLayoutParams(logoParams);
        logo.setContentDescription("My TV Remote logo");
        row.addView(logo);
        LinearLayout textCol = vertical();
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT);
        textCol.addView(title);
        if (subtitle != null && !subtitle.isEmpty()) {
            textCol.addView(note(subtitle));
        }
        row.addView(textCol);
        return row;
    }

    private TextView pageFooter() {
        TextView footer = note(appName() + " — personal use. Channel numbers follow the "
                + "selected playlist's own order; the TV must be on the same Wi-Fi.");
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(10);
        footer.setLayoutParams(footerParams);
        return footer;
    }

    private LinearLayout buildBottomNav() {
        LinearLayout nav = horizontal();
        // v2.1.6: white pill, 56dp high (52dp targets + 2dp
        // padding top and bottom), 28dp radius — five
        // icon-only buttons (D-pad, Channels list, Mirror, Tilt,
        // Settings). Selected is the 44dp gradient disc; the
        // icons themselves are 52dp touch targets. The pill is
        // a 12dp-elevation surface (synthesis), so it floats
        // visibly above the page.
        nav.setBackground(depthElevated(GLASS_FILL, 28,
                LightGlassTheme.NAV_ELEVATION_DP));
        nav.setPadding(dp(8), dp(2), dp(8), dp(2));
        nav.setGravity(Gravity.CENTER);
        navRemoteButton = navIcon(NavIconView.ICON_DPAD, "Remote", NavState.PAGE_REMOTE);
        navChannelsButton = navIcon(NavIconView.ICON_LIST, "Channels", -1);
        navMirrorButton = navIcon(NavIconView.ICON_MIRROR, "Mirror", NavState.PAGE_MIRROR);
        navTiltButton = navIcon(NavIconView.ICON_TILT, "Tilt", NavState.PAGE_TILT);
        navSettingsButton = navIcon(NavIconView.ICON_GEAR, "Settings", NavState.PAGE_SETTINGS);
        nav.addView(navRemoteButton);
        nav.addView(navChannelsButton);
        nav.addView(navMirrorButton);
        nav.addView(navTiltButton);
        nav.addView(navSettingsButton);
        return nav;
    }

    private NavIconView navIcon(int iconKind, String description, final int page) {
        NavIconView icon = new NavIconView(iconKind, description);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));
        icon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                if (page < 0) {
                    // Channels is a full-screen overlay, not a tab.
                    showChannelsScreen(true);
                    return;
                }
                showPage(page);
            }
        });
        // v2.2.0: long-press anywhere on the pill toggles
        // Remote <-> Mirror — the two tabs he switches between
        // most, reachable without aiming at a small button.
        icon.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                pressFeedback(v);
                showPage(navState.current() == NavState.PAGE_REMOTE
                        ? NavState.PAGE_MIRROR : NavState.PAGE_REMOTE);
                return true;
            }
        });
        return icon;
    }

    /** Shows one page and hides the others. The connection is never
     * touched here — visibility only. v2.1.0: the Mirror tab is
     * the one exception to "never touch anything on a switch" —
     * its session runs only while the tab is open, so entering
     * Mirror starts it and leaving Mirror stops it. */
    /** v2.1.0: Android Back closes the channels screen first —
     * it is an overlay on the current tab, not a tab itself. */
    @Override
    public void onBackPressed() {
        if (channelsScreenOpen) {
            showChannelsScreen(false);
            return;
        }
        super.onBackPressed();
    }

    private void showPage(int page) {
        if (channelsScreenOpen) {
            showChannelsScreen(false);
        }
        navState.show(page);
        int current = navState.current();
        remotePage.setVisibility(current == NavState.PAGE_REMOTE ? View.VISIBLE : View.GONE);
        if (mirrorPage != null) {
            mirrorPage.setVisibility(current == NavState.PAGE_MIRROR ? View.VISIBLE : View.GONE);
        }
        if (tiltPage != null) {
            tiltPage.setVisibility(current == NavState.PAGE_TILT ? View.VISIBLE : View.GONE);
        }
        settingsPage.setVisibility(current == NavState.PAGE_SETTINGS ? View.VISIBLE : View.GONE);
        styleNavIcon(navRemoteButton, current == NavState.PAGE_REMOTE);
        styleNavIcon(navMirrorButton, current == NavState.PAGE_MIRROR);
        styleNavIcon(navTiltButton, current == NavState.PAGE_TILT);
        styleNavIcon(navSettingsButton, current == NavState.PAGE_SETTINGS);
        // The Channels icon is an overlay opener, never a tab —
        // it is never the selected disc.
        if (navChannelsButton != null) {
            navChannelsButton.setSelectedState(false);
        }
        View visible = current == NavState.PAGE_REMOTE ? remotePage
                : current == NavState.PAGE_MIRROR ? mirrorPage
                : current == NavState.PAGE_TILT ? tiltPage : settingsPage;
        animatePageIn(visible);
        if (current == NavState.PAGE_MIRROR) {
            startMirrorSession();
        } else {
            stopMirrorSession();
        }
        if (current == NavState.PAGE_TILT) {
            refreshMismatchViews();
            refreshInputModeViews();
            startTiltReadout();
        } else {
            stopTiltReadout();
        }
    }

    /** v2.1.5: the nav icon's selected state is its 44dp gradient
     * disc (drawn by the icon itself); unselected is the bare
     * glyph. No text, no background swap. */
    private void styleNavIcon(NavIconView icon, boolean selected) {
        if (icon == null) {
            return;
        }
        icon.setSelectedState(selected);
    }

    /** v2.2.0: guarded tab swipe. A horizontal drag across a page
     * moves one tab (Remote / Channels / Mirror / Settings) — but
     * never a drag that starts on the D-pad area, the Extras chip
     * scroller, the channel filter chips, or the channel search
     * box, which own their own gestures. The decision math is
     * SwipeTabs (desktop-tested); this is only the touch wiring.
     * The listener returns false for every event, so it never
     * consumes a touch — taps, scrolls and the D-pad all work
     * exactly as before. */
    private void attachTabSwipe(View page) {
        if (page == null) {
            return;
        }
        page.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private boolean ignored;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getAction();
                if (action == MotionEvent.ACTION_DOWN) {
                    downX = event.getRawX();
                    downY = event.getRawY();
                    ignored = touchInView(downX, downY, centreWrap)
                            || touchInView(downX, downY, extrasScroll);
                    return false;
                }
                if (action == MotionEvent.ACTION_UP) {
                    if (!ignored) {
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (SwipeTabs.shouldSwipe(dx, dy, dp(48))) {
                            showPage(SwipeTabs.nextPage(navState.current(),
                                    SwipeTabs.direction(dx)));
                        }
                    }
                    ignored = false;
                    return false;
                }
                if (action == MotionEvent.ACTION_CANCEL) {
                    ignored = false;
                    return false;
                }
                return false;
            }
        });
    }

    /** True when the raw screen point (x, y) falls inside the
     * view's on-screen rect. A null, hidden, or not-yet-laid-out
     * view (zero size) never matches, so a guard on another page
     * can never fire. */
    private boolean touchInView(float x, float y, View view) {
        if (view == null || !view.isShown()) {
            return false;
        }
        int[] loc = new int[2];
        view.getLocationOnScreen(loc);
        return x >= loc[0] && x < loc[0] + view.getWidth()
                && y >= loc[1] && y < loc[1] + view.getHeight();
    }

    // ------------------------------------------------------------------
    // Mirror tab (v2.1.0): live TV mirror (scrcpy) + stills fallback.
    // The session runs ONLY while this tab is open (showPage starts
    // it; leaving the tab / onPause / onDestroy stops it) — never
    // in the background. Live video is the phone's own scrcpy
    // client (AdbClient + MirrorSession + MirrorDecoder); stills
    // are screencap polling on the same ADB connection. No laptop,
    // no bridge.
    // ------------------------------------------------------------------

    private LinearLayout buildMirrorPage(LinearLayout content) {
        loadMirrorQuality();
        LinearLayout page = vertical();
        page.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        page.setPadding(dp(16), dp(12), dp(16), dp(24));
        content.addView(page);

        mirrorTitleView = pageTitle("Mirror", "");
        page.addView(mirrorTitleView);
        mirrorChromeViews.add(mirrorTitleView);

        mirrorTvRow = horizontal();
        mirrorTvRow.setGravity(Gravity.CENTER_VERTICAL);
        mirrorTvView = note("");
        mirrorTvView.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        mirrorTvRow.addView(mirrorTvView);
        mirrorBadgeView = note("");
        mirrorTvRow.addView(mirrorBadgeView);
        page.addView(mirrorTvRow);
        mirrorChromeViews.add(mirrorTvRow);

        // Video area: black field, 16:9 in normal mode, full-page in
        // fullscreen. SurfaceView (live) and ImageView (stills) share
        // the field; only one is visible at a time.
        mirrorVideoWrap = new FrameLayout(this);
        mirrorVideoWrap.setBackgroundColor(Color.BLACK);
        LinearLayout.LayoutParams wrapParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(202));
        wrapParams.topMargin = dp(10);
        mirrorVideoWrap.setLayoutParams(wrapParams);
        mirrorVideoWrap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mirrorFullscreen) {
                    setMirrorFullscreen(false);
                }
            }
        });
        mirrorSurfaceView = new SurfaceView(this);
        mirrorSurfaceView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER));
        mirrorSurfaceView.setVisibility(View.GONE);
        mirrorVideoWrap.addView(mirrorSurfaceView);
        mirrorSurfaceView.getHolder().addCallback(mirrorSurfaceCallback);
        mirrorStillView = new ImageView(this);
        mirrorStillView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mirrorStillView.setBackgroundColor(Color.BLACK);
        mirrorStillView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER));
        mirrorStillView.setVisibility(View.GONE);
        mirrorVideoWrap.addView(mirrorStillView);
        mirrorPlaceholderView = new TextView(this);
        mirrorPlaceholderView.setText("Open this tab to mirror the TV.\n"
                + "Live video starts automatically; stills appear if live can't start.");
        mirrorPlaceholderView.setTextColor(SECONDARY);
        mirrorPlaceholderView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        mirrorPlaceholderView.setGravity(Gravity.CENTER);
        mirrorPlaceholderView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        mirrorVideoWrap.addView(mirrorPlaceholderView);
        mirrorDrmLabelView = new TextView(this);
        mirrorDrmLabelView.setText("This app blocks screen capture — the picture is protected.\n"
                + "Switch to the home screen or another app to see the mirror.");
        mirrorDrmLabelView.setTextColor(TEXT);
        mirrorDrmLabelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        mirrorDrmLabelView.setGravity(Gravity.CENTER);
        mirrorDrmLabelView.setBackgroundColor(0xB0000000);
        mirrorDrmLabelView.setPadding(dp(12), dp(8), dp(12), dp(8));
        mirrorDrmLabelView.setVisibility(View.GONE);
        mirrorDrmLabelView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        mirrorVideoWrap.addView(mirrorDrmLabelView);
        mirrorExitFullscreenButton = makeButton("Exit fullscreen", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setMirrorFullscreen(false);
            }
        });
        FrameLayout.LayoutParams exitParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        exitParams.setMargins(0, dp(8), dp(8), 0);
        mirrorExitFullscreenButton.setLayoutParams(exitParams);
        mirrorExitFullscreenButton.setVisibility(View.GONE);
        mirrorVideoWrap.addView(mirrorExitFullscreenButton);
        page.addView(mirrorVideoWrap);
        mirrorVideoWrap.post(new Runnable() {
            @Override
            public void run() {
                sizeMirrorVideo();
            }
        });

        // Controls row 1: tier toggle + refresh.
        mirrorControlsRow1 = horizontal();
        mirrorLiveButton = quickChip("Live", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setMirrorMode(MirrorSession.MODE_LIVE);
            }
        });
        mirrorControlsRow1.addView(mirrorLiveButton);
        mirrorStillsButton = quickChip("Stills", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setMirrorMode(MirrorSession.MODE_STILLS);
            }
        });
        mirrorControlsRow1.addView(mirrorStillsButton);
        mirrorRefreshButton = quickChip("Refresh", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                restartMirrorSession();
            }
        });
        mirrorControlsRow1.addView(mirrorRefreshButton);
        trimLastMargin(mirrorControlsRow1);
        page.addView(mirrorControlsRow1);
        mirrorChromeViews.add(mirrorControlsRow1);

        // Controls row 2: snapshot + fullscreen.
        mirrorControlsRow2 = horizontal();
        mirrorSnapshotButton = quickChip("Snapshot", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                saveMirrorSnapshot();
            }
        });
        mirrorControlsRow2.addView(mirrorSnapshotButton);
        mirrorFullscreenButton = quickChip("Fullscreen", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setMirrorFullscreen(true);
            }
        });
        mirrorControlsRow2.addView(mirrorFullscreenButton);
        mirrorCheckButton = quickChip("Check connection", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                probeMirrorConnection();
            }
        });
        mirrorControlsRow2.addView(mirrorCheckButton);
        trimLastMargin(mirrorControlsRow2);
        page.addView(mirrorControlsRow2);
        mirrorChromeViews.add(mirrorControlsRow2);

        mirrorStatusView = note("");
        page.addView(mirrorStatusView);
        mirrorChromeViews.add(mirrorStatusView);

        mirrorErrorView = note("");
        mirrorErrorView.setTextColor(RED_TEXT);
        mirrorErrorView.setVisibility(View.GONE);
        page.addView(mirrorErrorView);
        mirrorChromeViews.add(mirrorErrorView);

        mirrorRetryButton = primaryButton("Retry", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                restartMirrorSession();
            }
        });
        mirrorRetryButton.setVisibility(View.GONE);
        page.addView(mirrorRetryButton);
        mirrorChromeViews.add(mirrorRetryButton);

        mirrorGoSettingsButton = primaryButton("Go to Settings", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                showPage(NavState.PAGE_SETTINGS);
            }
        });
        mirrorGoSettingsButton.setVisibility(View.GONE);
        page.addView(mirrorGoSettingsButton);
        mirrorChromeViews.add(mirrorGoSettingsButton);

        // Quality row: the server's size/bitrate are fixed at
        // start, so changing quality restarts the mirror.
        mirrorQualityRow = horizontal();
        mirrorQualityRow.setGravity(Gravity.CENTER_VERTICAL);
        mirrorQualityRow.addView(note("Quality: "));
        mirrorQualityHighButton = optionButton("High · 1280", !mirrorLowQuality,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        setMirrorQuality(false);
                    }
                });
        mirrorQualityRow.addView(mirrorQualityHighButton);
        mirrorQualityLowButton = optionButton("Low · 800", mirrorLowQuality,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        setMirrorQuality(true);
                    }
                });
        mirrorQualityRow.addView(mirrorQualityLowButton);
        page.addView(mirrorQualityRow);
        mirrorChromeViews.add(mirrorQualityRow);

        mirrorExplainerView = note("No sound comes with the mirror — the TV can't send audio "
                + "to the phone. On Netflix, Prime Video and YouTube the picture is black "
                + "because those apps block screen capture; menus and other apps show normally.");
        page.addView(mirrorExplainerView);
        mirrorChromeViews.add(mirrorExplainerView);
        mirrorBatteryView = note("Live mirror uses Wi-Fi and battery — it stops when you leave this tab.");
        page.addView(mirrorBatteryView);
        mirrorChromeViews.add(mirrorBatteryView);

        refreshMirrorModeButtons();
        refreshMirrorQualityButtons();
        return page;
    }

    /** Sizes the video field 16:9 (normal) or full-page
     * (fullscreen, video centred 16:9 inside it). */
    private void sizeMirrorVideo() {
        if (mirrorVideoWrap == null || mirrorSurfaceView == null || mirrorStillView == null) {
            return;
        }
        int w = mirrorVideoWrap.getWidth();
        if (w <= 0) {
            mirrorVideoWrap.post(new Runnable() {
                @Override
                public void run() {
                    sizeMirrorVideo();
                }
            });
            return;
        }
        int videoH = (w * 9) / 16;
        mirrorSurfaceView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, videoH, Gravity.CENTER));
        mirrorStillView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, videoH, Gravity.CENTER));
        ViewGroup.LayoutParams wrapParams = mirrorVideoWrap.getLayoutParams();
        wrapParams.height = mirrorFullscreen ? ViewGroup.LayoutParams.MATCH_PARENT : videoH;
        mirrorVideoWrap.setLayoutParams(wrapParams);
    }

    private void setMirrorFullscreen(boolean fullscreen) {
        if (mirrorFullscreen == fullscreen || mirrorPage == null) {
            return;
        }
        mirrorFullscreen = fullscreen;
        for (View v : mirrorChromeViews) {
            v.setVisibility(fullscreen ? View.GONE : View.VISIBLE);
        }
        if (navView != null) {
            navView.setVisibility(fullscreen ? View.GONE : View.VISIBLE);
        }
        if (mirrorExitFullscreenButton != null) {
            mirrorExitFullscreenButton.setVisibility(fullscreen ? View.VISIBLE : View.GONE);
        }
        sizeMirrorVideo();
    }

    private void refreshMirrorModeButtons() {
        styleQuickChip(mirrorLiveButton, mirrorMode == MirrorSession.MODE_LIVE);
        styleQuickChip(mirrorStillsButton, mirrorMode == MirrorSession.MODE_STILLS);
    }

    private void refreshMirrorQualityButtons() {
        if (mirrorQualityHighButton != null) {
            setToggleBackground(mirrorQualityHighButton, !mirrorLowQuality);
            mirrorQualityHighButton.setTextColor(!mirrorLowQuality ? Color.WHITE : TEXT);
            mirrorQualityHighButton.setTypeface(!mirrorLowQuality
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (mirrorQualityLowButton != null) {
            setToggleBackground(mirrorQualityLowButton, mirrorLowQuality);
            mirrorQualityLowButton.setTextColor(mirrorLowQuality ? Color.WHITE : TEXT);
            mirrorQualityLowButton.setTypeface(mirrorLowQuality
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private void setMirrorMode(int mode) {
        if (mirrorMode == mode) {
            return;
        }
        mirrorMode = mode;
        refreshMirrorModeButtons();
        if (mirrorSession != null && mirrorSessionWanted) {
            mirrorSession.setMode(mode);
        }
    }

    private void setMirrorQuality(boolean low) {
        if (mirrorLowQuality == low) {
            return;
        }
        mirrorLowQuality = low;
        saveMirrorQuality();
        refreshMirrorQualityButtons();
        if (mirrorSessionWanted) {
            restartMirrorSession();
        }
    }

    private void loadMirrorQuality() {
        mirrorLowQuality = getSharedPreferences("tv_remote_direct", MODE_PRIVATE)
                .getBoolean("mirror_low_quality", false);
    }

    private void saveMirrorQuality() {
        getSharedPreferences("tv_remote_direct", MODE_PRIVATE).edit()
                .putBoolean("mirror_low_quality", mirrorLowQuality).apply();
    }

    private void updateMirrorBadge(String text) {
        if (mirrorBadgeView != null) {
            mirrorBadgeView.setText(text);
        }
    }

    private void showMirrorError(String text, boolean goSettings) {
        if (mirrorErrorView != null) {
            mirrorErrorView.setText(text);
            mirrorErrorView.setVisibility(View.VISIBLE);
        }
        if (mirrorRetryButton != null) {
            mirrorRetryButton.setVisibility(goSettings ? View.GONE : View.VISIBLE);
        }
        if (mirrorGoSettingsButton != null) {
            mirrorGoSettingsButton.setVisibility(goSettings ? View.VISIBLE : View.GONE);
        }
    }

    private void hideMirrorError() {
        if (mirrorErrorView != null) {
            mirrorErrorView.setVisibility(View.GONE);
        }
        if (mirrorRetryButton != null) {
            mirrorRetryButton.setVisibility(View.GONE);
        }
        if (mirrorGoSettingsButton != null) {
            mirrorGoSettingsButton.setVisibility(View.GONE);
        }
    }

    private void ensureMirrorSession() {
        if (mirrorSession != null) {
            return;
        }
        if (mirrorKeyStore == null) {
            mirrorKeyStore = new AdbKeyStore(new File(getFilesDir(), "adb"));
        }
        if (mirrorServerJar == null) {
            try {
                InputStream in = getAssets().open("scrcpy-server-v5.0.1");
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) >= 0) {
                    out.write(buf, 0, n);
                }
                in.close();
                mirrorServerJar = out.toByteArray();
            } catch (IOException e) {
                // Empty jar: the session refuses live with a plain
                // message and stills keep working.
                mirrorServerJar = new byte[0];
            }
        }
        mirrorSession = new MirrorSession(mirrorKeyStore, mirrorServerJar, mirrorSessionListener);
        mirrorDecoder = new MirrorDecoder(mirrorDecoderListener);
    }

    /** v2.0.9: mirror resolves the active TV by its announced
     * name before every start — the saved IP may be stale after
     * DHCP churn (8 Nov 2026: stick 192.168.1.4 → 192.168.1.8
     * broke mirror while the Wi-Fi remote had already
     * re-resolved). The actual start runs in
     * startMirrorSessionResolved once the address is fresh (or
     * the saved address, on timeout). */
    private void startMirrorSession() {
        if (mirrorSessionWanted || mirrorPage == null) {
            return;
        }
        TvProfiles.Profile active = certStore.profiles().active();
        if (active == null || active.ip == null || active.ip.isEmpty()) {
            showMirrorError("Pair a TV first — the Mirror tab uses the TV paired in Settings.",
                    true);
            updateMirrorBadge("Off");
            return;
        }
        mirrorSessionWanted = true;
        hideMirrorError();
        startAddressResolution(new Runnable() {
            @Override
            public void run() {
                startMirrorSessionResolved();
            }
        });
    }

    /** v2.1.1: true when the Remote v2 session is live to this
     * address — the TV is provably on and on the same Wi-Fi
     * (the remote session is talking to it), so a port-5555
     * timeout cannot be a Wi-Fi problem: it means the TV is
     * not answering on 5555, i.e. its ADB debugging is off.
     * {@code connectedIp} is the address the live session is
     * on; the conjunction with isConnected() keeps a stale
     * address from ever claiming a live session. */
    private boolean remoteSessionLiveTo(String ip) {
        return ip != null && !ip.isEmpty()
                && client != null && client.isConnected()
                && ip.equals(connectedIp);
    }

    /** The mirror start itself, after address resolution: re-reads
     * the active profile (its address may have moved) and starts
     * the session at the fresh address. No-ops when the session
     * was cancelled while resolving (tab left / app paused). */
    private void startMirrorSessionResolved() {
        if (!mirrorSessionWanted) {
            return;
        }
        TvProfiles.Profile active = certStore.profiles().active();
        if (active == null || active.ip == null || active.ip.isEmpty()) {
            showMirrorError("Pair a TV first — the Mirror tab uses the TV paired in Settings.",
                    true);
            updateMirrorBadge("Off");
            return;
        }
        if (mirrorTvView != null) {
            mirrorTvView.setText(active.name + " · " + active.ip);
        }
        // v2.1.0: narrate the step AFTER discovery on the status
        // line — "Found … at … — connecting to port 5555…". The
        // 8 Nov 01:13 IST log looped Finding/Found three times
        // with no session and no failure: the tab never said
        // what it tried next. If this line sticks, the connect
        // itself is hanging (auth wait / unanswered port); if it
        // flips to the diagnosis text, the failure is named.
        if (mirrorStatusView != null) {
            mirrorStatusView.setText("Found " + active.name + " at " + active.ip
                    + " — connecting to port 5555…");
        }
        ensureMirrorSession();
        mirrorSession.setTargetName(active.name);
        mirrorSession.setRemoteSessionLive(remoteSessionLiveTo(active.ip));
        mirrorSession.start(active.ip, AdbClient.ADB_PORT, mirrorMode,
                mirrorLowQuality ? MirrorSession.QUALITY_LOW_MAX_SIZE
                        : MirrorSession.QUALITY_HIGH_MAX_SIZE,
                mirrorLowQuality ? MirrorSession.QUALITY_LOW_BIT_RATE
                        : MirrorSession.QUALITY_HIGH_BIT_RATE);
        mirrorProbeHandler.postDelayed(mirrorProbeRunnable, 10000);
        updateMirrorBadge("…");
    }

    /** v2.1.0: a plain TCP probe of the mirror port — it
     * answers the question the failure text cannot: is
     * anything on the TV listening on port 5555 at all? Runs
     * off the UI thread; the result is plain words on the
     * status line. A refusal means network ADB was never
     * enabled on the TV; a timeout means the TV is not
     * answering; anything else is reported as tried. */
    private void probeMirrorConnection() {
        final TvProfiles.Profile active = certStore.profiles().active();
        if (active == null || active.ip == null || active.ip.isEmpty()) {
            if (mirrorStatusView != null) {
                mirrorStatusView.setText("Pair a TV first — the check needs a TV paired in Settings.");
            }
            return;
        }
        final String ip = active.ip;
        final String tvName = active.name;
        if (mirrorStatusView != null) {
            mirrorStatusView.setText(MirrorDiagnosis.tryingText(tvName, ip, AdbClient.ADB_PORT));
        }
        background.execute(new Runnable() {
            @Override
            public void run() {
                String result;
                Socket socket = new Socket();
                try {
                    socket.connect(new InetSocketAddress(ip, AdbClient.ADB_PORT), 5000);
                    result = "Port 5555 on " + tvName + " (" + ip + ") answered — the TV is "
                            + "listening for mirror connections. If the mirror still fails, "
                            + "tap Retry: the failure is past the port, not the port itself.";
                } catch (IOException e) {
                    MirrorDiagnosis.FailureKind kind = MirrorDiagnosis.classify(e);
                    result = MirrorDiagnosis.connectFailureText(tvName, ip, AdbClient.ADB_PORT, kind,
                            remoteSessionLiveTo(ip));
                } finally {
                    try {
                        socket.close();
                    } catch (IOException ignored) {
                    }
                }
                final String text = result;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (mirrorStatusView != null) {
                            mirrorStatusView.setText(text);
                        }
                        appendLog("Mirror port check: " + text);
                    }
                });
            }
        });
    }

    private void restartMirrorSession() {
        stopMirrorSession();
        hideMirrorError();
        startMirrorSession();
    }

    private void stopMirrorSession() {
        mirrorSessionWanted = false;
        mirrorProbeHandler.removeCallbacks(mirrorProbeRunnable);
        if (mirrorFullscreen) {
            setMirrorFullscreen(false);
        }
        if (mirrorSession != null) {
            mirrorSession.stop();
        }
        if (mirrorDecoder != null) {
            mirrorDecoder.release();
        }
        mirrorDecoderConfigured = false;
        mirrorPendingSps = null;
        mirrorPendingPps = null;
        updateMirrorBadge("Off");
        if (mirrorStillBitmap != null) {
            mirrorStillBitmap.recycle();
            mirrorStillBitmap = null;
        }
    }

    private void saveMirrorSnapshot() {
        byte[] png = mirrorLastPng;
        if (png == null || png.length == 0) {
            if (mirrorStatusView != null) {
                mirrorStatusView.setText("Nothing to save yet — wait for a frame to appear.");
            }
            return;
        }
        String name = "mirror-" + System.currentTimeMillis() + ".png";
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/My TV Remote");
            }
            Uri uri = getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new IOException("The gallery would not take the picture.");
            }
            OutputStream os = getContentResolver().openOutputStream(uri);
            if (os == null) {
                throw new IOException("The gallery would not take the picture.");
            }
            os.write(png);
            os.close();
            if (mirrorStatusView != null) {
                mirrorStatusView.setText("Snapshot saved to Pictures / My TV Remote.");
            }
        } catch (Exception e) {
            if (mirrorStatusView != null) {
                mirrorStatusView.setText("Couldn't save the snapshot: " + e.getMessage());
            }
        }
    }

    /** Decodes a stills/probe PNG off the UI thread, shows it (for
     * stills), and checks whether the frame is (near-)uniform
     * black — the DRM signature. The probe frame is never shown;
     * it only feeds the black check and the snapshot. */
    private Bitmap mirrorStillBitmap;

    private void decodeMirrorPng(final byte[] png, final boolean probe) {
        background.execute(new Runnable() {
            @Override
            public void run() {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(png, 0, png.length, bounds);
                int sample = 1;
                while (bounds.outWidth / sample > 960) {
                    sample *= 2;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                final Bitmap bitmap = BitmapFactory.decodeByteArray(png, 0, png.length, opts);
                final boolean black = bitmap != null && mirrorIsBlackFrame(bitmap);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        mirrorLastPng = png;
                        if (!probe) {
                            if (bitmap != null) {
                                if (mirrorStillBitmap != null && mirrorStillBitmap != bitmap) {
                                    mirrorStillBitmap.recycle();
                                }
                                mirrorStillBitmap = bitmap;
                                mirrorStillView.setImageBitmap(bitmap);
                                mirrorStillView.setVisibility(View.VISIBLE);
                                mirrorSurfaceView.setVisibility(View.GONE);
                                mirrorPlaceholderView.setVisibility(View.GONE);
                            }
                        } else if (bitmap != null) {
                            bitmap.recycle();
                        }
                        setMirrorDrmLikely(black);
                    }
                });
            }
        });
    }

    /** True when the frame's mean luminance is under 10/255 — a
     * full-screen protected video surface (or a TV showing
     * nothing at all). A dark menu still has text and icons, so
     * it reads well above this. Heuristic, labelled as such in
     * the report; the tab's explainer says the same in words. */
    private boolean mirrorIsBlackFrame(Bitmap bitmap) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int stepX = Math.max(1, w / 32);
        int stepY = Math.max(1, h / 32);
        long total = 0;
        int count = 0;
        for (int y = 0; y < h; y += stepY) {
            for (int x = 0; x < w; x += stepX) {
                int pixel = bitmap.getPixel(x, y);
                total += (((pixel >> 16) & 0xFF) + ((pixel >> 8) & 0xFF) + (pixel & 0xFF)) / 3;
                count++;
            }
        }
        return count > 0 && (total / count) < 10;
    }

    private void setMirrorDrmLikely(boolean likely) {
        mirrorDrmLikely = likely;
        boolean showingPicture = (mirrorStillView != null
                && mirrorStillView.getVisibility() == View.VISIBLE)
                || (mirrorSurfaceView != null
                && mirrorSurfaceView.getVisibility() == View.VISIBLE);
        if (mirrorDrmLabelView != null) {
            mirrorDrmLabelView.setVisibility(
                    likely && showingPicture ? View.VISIBLE : View.GONE);
        }
    }

    private final MirrorSession.Listener mirrorSessionListener = new MirrorSession.Listener() {
        @Override
        public void onStatus(final String text) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mirrorStatusView != null) {
                        mirrorStatusView.setText(text);
                    }
                }
            });
        }

        @Override
        public void onAuthWaiting() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mirrorStatusView != null) {
                        mirrorStatusView.setText("Check the TV for the 'Allow USB debugging?' "
                                + "prompt — tap Allow.");
                    }
                }
            });
        }

        @Override
        public void onStillFrame(final byte[] png) {
            decodeMirrorPng(png, false);
        }

        @Override
        public void onProbeFrame(final byte[] png) {
            decodeMirrorPng(png, true);
        }

        @Override
        public void onLiveConfig(final byte[] sps, final byte[] pps) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    mirrorPendingSps = sps;
                    mirrorPendingPps = pps;
                    maybeConfigureMirrorDecoder();
                }
            });
        }

        @Override
        public void onLiveUnit(final byte[] annexB, final boolean key) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mirrorDecoderConfigured && mirrorDecoder != null) {
                        mirrorDecoder.feed(annexB, key);
                        if (mirrorSurfaceView.getVisibility() != View.VISIBLE) {
                            mirrorSurfaceView.setVisibility(View.VISIBLE);
                            mirrorStillView.setVisibility(View.GONE);
                            mirrorPlaceholderView.setVisibility(View.GONE);
                        }
                        updateMirrorBadge("Live");
                    }
                }
            });
        }

        @Override
        public void onLiveFailed(final String reason) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mirrorDecoder != null) {
                        mirrorDecoder.release();
                    }
                    mirrorDecoderConfigured = false;
                    updateMirrorBadge("Stills");
                }
            });
        }

        @Override
        public void onError(final String reason) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    appendLog("Mirror failed: " + reason);
                    showMirrorError(reason, false);
                    updateMirrorBadge("Off");
                }
            });
        }

        @Override
        public void onStopped() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    updateMirrorBadge("Off");
                }
            });
        }
    };

    private final MirrorDecoder.Listener mirrorDecoderListener = new MirrorDecoder.Listener() {
        @Override
        public void onFirstFrame(final int width, final int height) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    updateMirrorBadge("Live");
                    if (mirrorStatusView != null) {
                        mirrorStatusView.setText("Live · " + width + "×" + height);
                    }
                }
            });
        }

        @Override
        public void onStalled() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    // A frozen live picture is worse than stills:
                    // drop to the stills tier and let the user
                    // retry Live when they want it.
                    if (mirrorDecoder != null) {
                        mirrorDecoder.release();
                    }
                    mirrorDecoderConfigured = false;
                    mirrorMode = MirrorSession.MODE_STILLS;
                    refreshMirrorModeButtons();
                    if (mirrorSession != null && mirrorSessionWanted) {
                        mirrorSession.setMode(MirrorSession.MODE_STILLS);
                    }
                    if (mirrorStatusView != null) {
                        mirrorStatusView.setText("Live video froze — showing stills instead.");
                    }
                    updateMirrorBadge("Stills");
                }
            });
        }

        @Override
        public void onError(final String reason) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mirrorDecoder != null) {
                        mirrorDecoder.release();
                    }
                    mirrorDecoderConfigured = false;
                    mirrorMode = MirrorSession.MODE_STILLS;
                    refreshMirrorModeButtons();
                    if (mirrorSession != null && mirrorSessionWanted) {
                        mirrorSession.setMode(MirrorSession.MODE_STILLS);
                    }
                    updateMirrorBadge("Stills");
                }
            });
        }
    };

    private final SurfaceHolder.Callback mirrorSurfaceCallback = new SurfaceHolder.Callback() {
        @Override
        public void surfaceCreated(SurfaceHolder holder) {
            mirrorSurfaceReady = true;
            maybeConfigureMirrorDecoder();
        }

        @Override
        public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        }

        @Override
        public void surfaceDestroyed(SurfaceHolder holder) {
            mirrorSurfaceReady = false;
            if (mirrorDecoder != null) {
                mirrorDecoder.release();
            }
            mirrorDecoderConfigured = false;
        }
    };

    private void maybeConfigureMirrorDecoder() {
        if (!mirrorSurfaceReady || mirrorPendingSps == null || mirrorPendingPps == null
                || mirrorSurfaceView == null || mirrorDecoder == null) {
            return;
        }
        mirrorDecoder.configure(mirrorPendingSps, mirrorPendingPps,
                mirrorSurfaceView.getHolder().getSurface());
        mirrorDecoderConfigured = true;
    }

    // ------------------------------------------------------------------
    // TV profiles (S4) + network diagnosis (S10)
    // ------------------------------------------------------------------

    /** Saved TVs card: one active TV at a time, shared phone
     * identity, per-TV pinned fingerprint. Switching closes the
     * old session cleanly; forgetting one TV never touches the
     * others or the phone identity. */
    /** v2.2.0: one collapsible Settings section — a 56dp tappable
     * header row (Depth resting, title 18sp bold + summary 13sp +
     * chevron on a 48dp touch target) above the section body.
     * Returns the body; the section's cards are built into it by
     * the caller. The toggle reads the body's own visibility, so
     * no per-section state fields are needed. */
    /** v2.1.5: Settings sections by title, so the channels
     * config sheet can expand one ("Manage numbering" jumps to
     * Settings → Channels). */
    private final java.util.Map<String, LinearLayout> settingsSectionBodies =
            new java.util.HashMap<String, LinearLayout>();
    private final java.util.Map<String, TextView> settingsSectionChevrons =
            new java.util.HashMap<String, TextView>();

    private LinearLayout settingsSection(LinearLayout root, String title,
            String summary, boolean expanded) {
        LinearLayout header = horizontal();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(depth(GLASS_FILL, 16));
        header.setPadding(dp(12), dp(8), dp(12), dp(8));
        header.setMinimumHeight(dp(56));
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerParams.topMargin = dp(12);
        header.setLayoutParams(headerParams);
        header.setClickable(true);
        header.setFocusable(true);
        header.setContentDescription(title + ". Tap to expand or collapse.");
        LinearLayout textCol = vertical();
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(TEXT);
        textCol.addView(titleView);
        TextView summaryView = new TextView(this);
        summaryView.setText(summary);
        summaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        summaryView.setTextColor(SECONDARY);
        summaryView.setMaxLines(1);
        summaryView.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(summaryView);
        header.addView(textCol);
        final TextView chevronView = new TextView(this);
        chevronView.setText(expanded ? "\u25BE" : "\u25B8");
        chevronView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        chevronView.setTextColor(TEXT);
        chevronView.setGravity(Gravity.CENTER);
        chevronView.setMinWidth(dp(48));
        chevronView.setMinHeight(dp(48));
        header.addView(chevronView);
        root.addView(header);
        final LinearLayout body = vertical();
        body.setVisibility(expanded ? View.VISIBLE : View.GONE);
        root.addView(body);
        settingsSectionBodies.put(title, body);
        settingsSectionChevrons.put(title, chevronView);
        header.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                boolean nowExpanded = body.getVisibility() != View.VISIBLE;
                body.setVisibility(nowExpanded ? View.VISIBLE : View.GONE);
                chevronView.setText(nowExpanded ? "\u25BE" : "\u25B8");
            }
        });
        return body;
    }

    /** Expands one Settings section by title (used by the
     * channels config sheet's "Manage numbering" jump). */
    private void expandSettingsSection(String title) {
        LinearLayout body = settingsSectionBodies.get(title);
        TextView chevron = settingsSectionChevrons.get(title);
        if (body != null) {
            body.setVisibility(View.VISIBLE);
        }
        if (chevron != null) {
            chevron.setText("\u25BE");
        }
    }

    private void buildProfilesCard(LinearLayout root) {
        LinearLayout card = card();
        card.addView(cardTitle("TVs"));
        profilesNoteView = note("");
        card.addView(profilesNoteView);
        profilesListView = vertical();
        card.addView(profilesListView);
        Button addTvButton = primaryButton("Add another TV", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                saveSettings();
                String ip = ipEdit == null ? "" : ipEdit.getText().toString().trim();
                if (ip.isEmpty()) {
                    appendLog("Enter the new TV's IP in the pair form below first, "
                            + "then tap Add another TV.");
                    return;
                }
                TvProfiles.Profile added = certStore.addProfile(ip,
                        parseInt(pairPortEdit.getText().toString(), 6467),
                        parseInt(cmdPortEdit.getText().toString(), 6466));
                if (codeEdit != null) {
                    codeEdit.setText("");
                }
                codeRequested = false;
                pairAgainRequested = false;
                identityRejected = false;
                appendLog("Added " + added.name + " (" + ip + "). The previous TV stays "
                        + "saved. Pair with the code shown on THIS TV.");
                refreshStatusCard();
            }
        });
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addParams.topMargin = dp(8);
        addTvButton.setLayoutParams(addParams);
        card.addView(addTvButton);
        // v1.8.0: find the TV by name (mDNS) — no IP typing.
        // Manual IP entry (Update IP below, and the pair form)
        // stays as the fallback when no TV is found.
        discoveryNoteView = note("Find the TV by its name on the Wi-Fi — no IP to type.");
        card.addView(discoveryNoteView);
        discoveryListView = vertical();
        card.addView(discoveryListView);
        findTvsButton = primaryButton("Find TVs on Wi-Fi", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                startTvDiscovery(false);
            }
        });
        LinearLayout.LayoutParams findParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        findParams.topMargin = dp(8);
        findTvsButton.setLayoutParams(findParams);
        card.addView(findTvsButton);
        root.addView(card);
        refreshProfilesCard();
    }

    private void refreshProfilesCard() {
        if (profilesListView == null) {
            return;
        }
        profilesListView.removeAllViews();
        TvProfiles all = certStore.profiles();
        TvProfiles.Profile active = all.active();
        if (all.count() == 0) {
            if (profilesNoteView != null) {
                profilesNoteView.setText("No TV saved yet — pair with the form below.");
            }
            return;
        }
        if (profilesNoteView != null) {
            profilesNoteView.setText("One phone identity for all TVs. Switching closes "
                    + "the old session first. Forgetting one TV never affects the "
                    + "others or the phone identity.");
        }
        for (final TvProfiles.Profile profile : all.all()) {
            // v2.2.0: profile rows are 76dp cards (Depth resting),
            // not bare rows — the "Use this TV" tap handler is
            // unchanged (switchProfile, v2.0.6 guards intact).
            LinearLayout row = horizontal();
            row.setBackground(depth(GLASS_FILL, 16));
            row.setMinimumHeight(dp(76));
            row.setPadding(dp(10), dp(6), dp(10), dp(6));
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = dp(8);
            row.setLayoutParams(rowParams);
            TextView info = new TextView(this);
            info.setText(profile.name + " · " + profile.ip + "\n"
                    + (active != null && active.id.equals(profile.id) ? "Active"
                            : profile.paired ? "Paired" : "Not paired")
                    + (profile.migrated ? " · pairing carried over from v1.5.1" : "")
                    + (profile.paired && !profile.fingerprint.isEmpty()
                            ? " · pin " + profile.fingerprintShort() : ""));
            info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            info.setTextColor(TEXT);
            info.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(info);
            if (active == null || !active.id.equals(profile.id)) {
                Button useButton = makeButton("Use this TV", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        switchProfile(profile.id);
                    }
                });
                row.addView(useButton);
            }
            // v1.7.0 (S5): an address change is not a re-pair — the
            // pairing is kept, only the stored IP moves.
            Button updateIpButton = makeButton("Update IP", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pressFeedback(v);
                    showUpdateIpDialog(profile);
                }
            });
            LinearLayout.LayoutParams updateIpParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            updateIpParams.leftMargin = dp(6);
            updateIpButton.setLayoutParams(updateIpParams);
            row.addView(updateIpButton);
            Button forgetButton = makeButton("Forget", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pressFeedback(v);
                    onForgetProfileConfirm(profile);
                }
            });
            LinearLayout.LayoutParams forgetParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            forgetParams.leftMargin = dp(6);
            forgetButton.setLayoutParams(forgetParams);
            row.addView(forgetButton);
            profilesListView.addView(row);
        }
    }

    private void onForgetProfileConfirm(final TvProfiles.Profile profile) {
        new AlertDialog.Builder(this)
                .setTitle("Forget " + profile.name + "?")
                .setMessage("This clears only this TV's pairing (its pinned certificate). "
                        + "The phone identity and any other saved TVs are kept. "
                        + "You will need to pair again with this TV's code to use it.")
                .setPositiveButton("Forget this TV", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        forgetProfile(profile);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void forgetProfile(TvProfiles.Profile profile) {
        boolean wasActive = certStore.activeProfile() != null
                && certStore.activeProfile().id.equals(profile.id);
        if (wasActive) {
            userRequestedDisconnect = true;
            cancelPendingReconnect();
            client.disconnect();
            connected = false;
            keysReady = false;
            socketOpen = false;
            wasEstablished = false;
            codeRequested = false;
            autoConnectAttempted = false;
        }
        certStore.forgetProfile(profile.id);
        identityRejected = false;
        pairAgainRequested = false;
        if (wasActive) {
            // v1.7.0: the forgotten TV's map must not leak into
            // whatever TV becomes active next.
            numberingMap = null;
            numberingMapProfileId = null;
            rebuildChannelList();
            refreshNumberingStatus();
        }
        appendLog("Forgot " + profile.name + " (" + profile.ip + "): its pairing is cleared. "
                + "Other TVs and the phone identity are untouched.");
        refreshStatusCard();
    }

    /** Switches the active TV: clean close, cancel pending work,
     * update the pair form, auto-connect when paired. Never two
     * sessions at once; no discovery in v1.6.0. */
    private void switchProfile(String id) {
        TvProfiles.Profile before = certStore.activeProfile();
        if (before != null && before.id.equals(id)) {
            return;
        }
        // v2.0.6 crash-capture: tap-path entry — the profile id is
        // enough to identify the target; the exit line below names it.
        appendLog("Tap: switching TV to profile " + id + ".");
        // v2.0.5 crash fixes: the old TV's pending reconnect timer
        // must not fire a second connect at the new TV, and a bond
        // flow running for the old TV must not connect Bluetooth to
        // it after the switch (that re-triggered auto-switch back).
        cancelPendingReconnect();
        if (bondFlowActive) {
            appendLog("Switched TV — dropped the pending Bluetooth pairing for "
                    + bondPendingAddress + ".");
            finishBondWait();
        }
        // v2.0.6 (audit 2, Finding 5): the old session's
        // onDisconnected is posted after this method returns, so it
        // would re-arm the timer just cancelled above — mark this
        // disconnect as switch-caused so it never schedules one.
        suppressNextReconnect = true;
        client.disconnect();
        backGate.invalidate();
        channelStepper.invalidate();
        // v2.1.0: switching TV stops the mirror; it restarts fresh
        // for the new TV when the Mirror tab is opened again.
        stopMirrorSession();
        // v1.7.0: the numbering map is per-profile — drop the
        // cached map so the next access loads the new TV's map,
        // and rebuild the list with its numbers.
        numberingMap = null;
        numberingMapProfileId = null;
        pendingChannelQueued = false;
        connected = false;
        keysReady = false;
        socketOpen = false;
        identityRejected = false;
        pairAgainRequested = false;
        codeRequested = false;
        lastDiagnosis = null;
        if (!certStore.setActiveProfile(id)) {
            appendLog("Could not switch TV — that profile is gone.");
            return;
        }
        TvProfiles.Profile profile = certStore.activeProfile();
        if (profile == null) {
            refreshStatusCard();
            return;
        }
        if (ipEdit != null) {
            ipEdit.setText(profile.ip);
        }
        if (pairPortEdit != null) {
            pairPortEdit.setText(String.valueOf(profile.pairingPort));
        }
        if (cmdPortEdit != null) {
            cmdPortEdit.setText(String.valueOf(profile.commandPort));
        }
        // v2.0.3: the Bluetooth address belongs to the TV —
        // show the new TV's saved address (or an empty field).
        if (hidBtAddressEdit != null) {
            hidBtAddressEdit.setText(profile.bluetoothAddress);
        }
        if (hidBtAddressNote != null) {
            hidBtAddressNote.setText(profile.bluetoothAddress.isEmpty()
                    ? "No Bluetooth address saved — the app waits for the TV to connect as before."
                    : "Saved — \"Start Bluetooth HID\" will connect directly to this TV.");
        }
        rebuildChannelList();
        refreshNumberingStatus();
        appendLog("Switched to " + profile.name + " (" + profile.ip + "). The previous "
                + "session was closed first; only one TV is controlled at a time.");
        refreshStatusCard();
        if (profile.paired && !profile.fingerprint.isEmpty()) {
            userRequestedDisconnect = false;
            client.connectCommand(profile.ip, profile.commandPort, profile.fingerprint);
        }
    }

    /** Network diagnosis card (S10): plain words, both addresses,
     * fix steps. No location permission; no SSID reads. */
    private void buildNetworkCard(LinearLayout root) {
        LinearLayout card = card();
        card.addView(cardTitle("Network"));
        networkDiagnosisView = note("Not checked yet. If the TV will not connect, "
                + "check here — it shows the phone's address and the TV's address "
                + "side by side.");
        card.addView(networkDiagnosisView);
        Button checkButton = makeButton("Check network", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                runNetworkDiagnosis(true);
            }
        });
        LinearLayout.LayoutParams checkParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        checkParams.topMargin = dp(8);
        checkButton.setLayoutParams(checkParams);
        card.addView(checkButton);
        card.addView(note("The phone and TV must be on the same home Wi-Fi. "
                + "A VPN, mobile data, or guest Wi-Fi puts them on different networks. "
                + "This check reads only network addresses — no location, no Wi-Fi names."));
        root.addView(card);
    }

    private void runNetworkDiagnosis(final boolean manual) {
        // v2.0.6: post-destroy runOnUiThread posts are not cancelled
        // by mainHandler.removeCallbacksAndMessages — become a no-op.
        if (activityDestroyed || diagnosisRunning) {
            return;
        }
        diagnosisRunning = true;
        background.execute(new Runnable() {
            @Override
            public void run() {
                final java.util.List<NetworkDiagnosis.PhoneAddress> addresses =
                        collectPhoneAddresses();
                final String tvIp = certStore.lastIp();
                final int tvPort = certStore.commandPort();
                Boolean tcp = null;
                if (tvIp != null && !tvIp.isEmpty()) {
                    tcp = tcpTest(tvIp, tvPort, 1500);
                }
                final NetworkDiagnosis.Result result =
                        NetworkDiagnosis.diagnose(addresses, tvIp, tvPort, tcp);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        diagnosisRunning = false;
                        lastDiagnosis = result;
                        if (networkDiagnosisView != null) {
                            networkDiagnosisView.setText(result.plainText);
                        }
                        refreshStatusCard();
                        if (manual || result.verdict != NetworkDiagnosis.Verdict.SAME_NETWORK) {
                            appendLog("Network check: " + result.plainText);
                        }
                    }
                });
            }
        });
    }

    /** Phone IPv4 addresses with real prefix lengths, via
     * ConnectivityManager/LinkProperties (ACCESS_NETWORK_STATE).
     * "::" and other non-IPv4/loopback addresses are left for
     * NetworkDiagnosis to ignore and report plainly. */
    private java.util.List<NetworkDiagnosis.PhoneAddress> collectPhoneAddresses() {
        java.util.List<NetworkDiagnosis.PhoneAddress> out =
                new java.util.ArrayList<NetworkDiagnosis.PhoneAddress>();
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) {
                return out;
            }
            java.util.Set<String> seen = new java.util.HashSet<String>();
            for (Network network : cm.getAllNetworks()) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(network);
                String transport = "";
                if (caps != null) {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        transport = "Wi-Fi";
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        transport = "VPN";
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        transport = "Mobile";
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                        transport = "Ethernet";
                    }
                }
                LinkProperties props = cm.getLinkProperties(network);
                if (props == null) {
                    continue;
                }
                for (android.net.LinkAddress linkAddress : props.getLinkAddresses()) {
                    InetAddress address = linkAddress.getAddress();
                    if (address == null) {
                        continue;
                    }
                    String host = address.getHostAddress();
                    if (host == null || seen.contains(host)) {
                        continue;
                    }
                    seen.add(host);
                    out.add(new NetworkDiagnosis.PhoneAddress(
                            host, linkAddress.getPrefixLength(), transport));
                }
            }
        } catch (Exception ignored) {
            // Diagnosis degrades to "no address" wording, never a crash.
        }
        return out;
    }

    /** Bounded plain TCP probe to the TV's command port: only
     * reachability, never a protocol exchange. */
    private Boolean tcpTest(String host, int port, int timeoutMs) {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            return true;
        } catch (Exception ignored) {
            return false;
        } finally {
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }

    /** Back-first toggle (S1), default ON, in Settings. */
    private void refreshBackFirstToggle() {
        if (backFirstToggleButton == null) {
            return;
        }
        boolean on = certStore.backFirstEnabled();
        backFirstToggleButton.setText("Close detected text field before channel entry: "
                + (on ? "ON" : "OFF"));
        backFirstToggleButton.setBackground((on ? depthImportant(16) : depth(GLASS_FILL, 16)));
        backFirstToggleButton.setTextColor(on ? Color.WHITE : TEXT);
        backFirstToggleButton.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** Pairing lives on the Settings page in v1.4.2 (moved out of
     * the status card). One-click pairing, unchanged: one button,
     * the code field appears inline when the TV asks for it. */
    private void buildPairCard(LinearLayout root) {
        LinearLayout card = card();
        card.addView(cardTitle("Pair with TV"));
        // One-click pair form (shown when not paired, pairing, or re-pairing).
        pairForm = vertical();
        LinearLayout.LayoutParams formParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        formParams.topMargin = dp(8);
        pairForm.setLayoutParams(formParams);
        pairForm.addView(note("TV IP only \u2014 no auto-discovery. Find it in the TV's Settings -> Network."));
        pairForm.addView(label("TV IP"));
        ipEdit = makeEdit("192.168.1.4", InputType.TYPE_CLASS_TEXT);
        ipEdit.setText(certStore.lastIp());
        ipEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        ipEdit.setMinHeight(dp(52));
        pairForm.addView(ipEdit);

        LinearLayout portRow = horizontal();
        LinearLayout.LayoutParams portParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        portParams.topMargin = dp(8);
        portRow.setLayoutParams(portParams);
        portRow.addView(label("Pair port: "));
        pairPortEdit = makeEdit("6467", InputType.TYPE_CLASS_NUMBER);
        pairPortEdit.setText(String.valueOf(certStore.pairingPort()));
        pairPortEdit.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        portRow.addView(pairPortEdit);
        portRow.addView(label(" Cmd port: "));
        cmdPortEdit = makeEdit("6466", InputType.TYPE_CLASS_NUMBER);
        cmdPortEdit.setText(String.valueOf(certStore.commandPort()));
        cmdPortEdit.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        portRow.addView(cmdPortEdit);
        pairForm.addView(portRow);

        pairForm.addView(label("Phone name"));
        nameEdit = makeEdit(appName(), InputType.TYPE_CLASS_TEXT);
        nameEdit.setText(certStore.clientName());
        nameEdit.setMinHeight(dp(52));
        pairForm.addView(nameEdit);

        pairButton = primaryButton("Pair with TV", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onPairClicked();
            }
        });
        pairButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        pairButton.setMinHeight(dp(80));
        LinearLayout.LayoutParams pairParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pairParams.topMargin = dp(14);
        pairButton.setLayoutParams(pairParams);
        pairForm.addView(pairButton);
        card.addView(pairForm);

        // Code card (S9): ALWAYS VISIBLE inside the pair form,
        // greyed with a hint until the TV asks for the code. The
        // old behaviour (hidden until the secret-request step)
        // looked like "no place to input the data" whenever the
        // handshake timed out before that step.
        codeCard = vertical();
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        codeParams.topMargin = dp(16);
        codeCard.setLayoutParams(codeParams);
        codeCard.addView(note("The TV shows the 6-character code over whatever is playing — "
                + "the Home screen does not need to be open."));
        TextView codeLabel = label("Code on your TV — type it below");
        codeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        codeLabel.setTypeface(Typeface.DEFAULT_BOLD);
        codeCard.addView(codeLabel);
        codeEdit = makeEdit("Code box unlocks when the TV asks", InputType.TYPE_CLASS_TEXT);
        codeEdit.setEnabled(false);
        codeEdit.setAlpha(0.5f);
        codeEdit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        codeEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        codeEdit.setMinHeight(dp(60));
        codeEdit.setGravity(Gravity.CENTER);
        codeCard.addView(codeEdit);
        sendCodeButton = primaryButton("Confirm code", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onSendCodeClicked();
            }
        });
        sendCodeButton.setEnabled(false);
        sendCodeButton.setAlpha(0.5f);
        sendCodeButton.setMinHeight(dp(56));
        LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        confirmParams.topMargin = dp(8);
        sendCodeButton.setLayoutParams(confirmParams);
        codeCard.addView(sendCodeButton);
        // Visibility follows the pair form (refreshStatusCard);
        // it is never hidden while pairing is possible.
        card.addView(codeCard);

        root.addView(card);
    }

    /** The connection states, shown on the slim top bar (v1.5.0).
     * One dot + one label + one short line; the dot pulses while
     * the app is searching/connecting, and the pad dims while the
     * TV is offline (research section 2). Pair-form visibility
     * (Settings page) is driven from the same states. */
    /** Connection status (v1.6.0, S8): a persistent strip on the
     * Remote page (top bar) AND the Channels page, beside the
     * active TV name/IP, with Details on tap (Channels strip).
     * Every state pairs a DISTINCT symbol with WORDS; never
     * colour alone. Not connected is RED. "Paired" lives in the
     * profile/security line only and never substitutes for
     * "Connected". No announcement on every retry tick: the
     * strip updates silently; the log carries the detail. */
    /** v2.1.5: the 8dp connection bead — a solid coloured circle
     * (blue connected, amber connecting, grey offline, rose
     * identity-rejected). The status line next to it carries the
     * words; the bead is only the colour. */
    private GradientDrawable beadDrawable(int colour) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(colour);
        return drawable;
    }

    private void refreshStatusCard() {
        // v2.0.6: post-destroy runOnUiThread posts are not cancelled
        // by mainHandler.removeCallbacksAndMessages — become a no-op.
        if (activityDestroyed) {
            return;
        }
        if (connLabel == null) {
            return;
        }
        boolean paired = certStore.isPaired();
        TvProfiles.Profile active = certStore.activeProfile();
        String tvName = active != null ? active.name : "";
        String tvIp = certStore.lastIp();
        String labelText;
        String line;
        String symbol;
        int dot;
        boolean searching = false;
        boolean dimPad = false;
        if (connected && keysReady) {
            symbol = "\u2713";
            // v1.8.0: "Connected to <name> (<ip>)" so the user can
            // see which TV by name, and which address it resolved
            // to — the proof that name-based connection worked.
            String shownName = tvName.isEmpty() ? connectedModel : tvName;
            // v2.0.0: the top bar shows the TV NAME, not the word
            // "Connected" — the green tick + the status line below
            // carry the connected state.
            labelText = shownName.isEmpty() ? "Connected" : shownName;
            line = "Connected to " + shownName + " (" + connectedIp + ")";
            if (!connectedModel.isEmpty() && !connectedModel.equals(shownName)) {
                line += " \u00b7 " + connectedModel;
            }
            dot = GREEN;
        } else if (identityRejected) {
            symbol = "!";
            labelText = "Not connected \u2014 TV identity changed";
            line = "The TV's certificate does not match the pinned one. "
                    + "Pair again in Settings \u2014 do not ignore this.";
            dot = RED;
            dimPad = true;
        } else if (!connected && lastDiagnosis != null && tvIp != null && !tvIp.isEmpty()
                && lastDiagnosis.tvShown.startsWith(tvIp)
                && (lastDiagnosis.verdict == NetworkDiagnosis.Verdict.DIFFERENT_RANGE
                        || lastDiagnosis.verdict == NetworkDiagnosis.Verdict.NO_DIRECT_ROUTE
                        || lastDiagnosis.verdict == NetworkDiagnosis.Verdict.NO_ADDRESS)) {
            symbol = "\u26a0";
            labelText = "Different network";
            line = "Phone: " + lastDiagnosis.phoneShown + " \u00b7 TV: " + lastDiagnosis.tvShown
                    + " \u2014 see Settings \u2192 Network for the fix steps.";
            dot = RED;
            dimPad = true;
        } else if (pairingInProgress) {
            symbol = "\u21bb";
            labelText = "Pairing\u2026";
            line = pairStatusText.isEmpty() ? "Pairing with the TV\u2026" : pairStatusText;
            dot = AMBER;
            searching = true;
            dimPad = true;
        } else if (socketOpen) {
            symbol = "\u21bb";
            labelText = "Not connected \u2014 Connecting\u2026";
            line = "Waiting for the TV's setup\u2026";
            dot = AMBER;
            searching = true;
            dimPad = true;
        } else if (connecting || reconnectLoopActive) {
            symbol = "\u21bb";
            labelText = "Not connected \u2014 " + (reconnectLoopActive ? "Reconnecting\u2026" : "Connecting\u2026");
            line = pairStatusText.isEmpty()
                    ? "Connecting to " + tvIp + "\u2026"
                    : pairStatusText;
            dot = AMBER;
            searching = true;
            dimPad = true;
        } else if (paired) {
            symbol = "\u2715";
            labelText = "Not connected";
            line = "Paired with " + (tvName.isEmpty() ? tvIp : tvName + " \u00b7 " + tvIp)
                    + " \u2014 tap the dot to connect.";
            if (!lastConnectError.isEmpty()) {
                line = lastConnectError;
            }
            dot = RED;
            dimPad = true;
        } else {
            symbol = "\u2715";
            labelText = "Not paired";
            line = "Not connected \u2014 pairing required. Tap the dot to pair with the TV.";
            dot = RED;
            dimPad = true;
        }
        connDot.setBackground(beadDrawable(dot));
        connDot.setContentDescription(symbol + " " + labelText);
        connLabel.setText(labelText);
        // v2.0.8: the active input mode rides on the status line,
        // so the Remote tab always shows which motion input is
        // live ("Mode: Air-mouse" explains a quiet pad).
        if (statusLineView != null) {
            statusLineView.setText(line + " · Mode: " + inputMode.label());
        }
        // v2.0.8: the host-mismatch warning + fix follow the same
        // link state (Remote amber line + Tilt tab card).
        refreshMismatchViews();
        setConnPulse(searching);
        if (centreWrap != null) {
            centreWrap.setAlpha(dimPad ? 0.45f : 1f);
        }
        boolean showPairForm = !paired || pairingInProgress || pairAgainRequested || identityRejected;
        if (pairForm != null) {
            pairForm.setVisibility(showPairForm ? View.VISIBLE : View.GONE);
        }
        if (pairedSummary != null) {
            pairedSummary.setVisibility(showPairForm ? View.GONE : View.VISIBLE);
        }
        if (paired) {
            if (pairedSummaryText != null) {
                pairedSummaryText.setText("Paired with " + tvIp
                        + ". The app connects itself on launch and after a drop \u2014 no need to pair again.");
            }
        }
        if (reconnectButton != null) {
            reconnectButton.setVisibility(paired && !connected && !pairingInProgress
                    && !reconnectLoopActive ? View.VISIBLE : View.GONE);
        }
        // S9: the code box is ALWAYS VISIBLE inside the pair form
        // (greyed until the TV asks). Visibility follows the pair
        // form, never the secret-request step.
        if (codeCard != null) {
            codeCard.setVisibility(showPairForm ? View.VISIBLE : View.GONE);
        }
        if (codeEdit != null) {
            codeEdit.setEnabled(codeRequested);
            codeEdit.setAlpha(codeRequested ? 1f : 0.5f);
            codeEdit.setHint(codeRequested
                    ? "6-character code from the TV"
                    : "Code box unlocks when the TV asks");
        }
        if (sendCodeButton != null) {
            sendCodeButton.setEnabled(codeRequested);
            sendCodeButton.setAlpha(codeRequested ? 1f : 0.5f);
        }
        refreshProfilesCard();
        refreshBackFirstToggle();
        // v2.0.7: the Now Playing card shows the selected device,
        // so a TV switch refreshes it too.
    }

    /** Searching pulse on the connection dot: a slow alpha pulse
     * while connecting/reconnecting; steady otherwise. Never runs
     * when motion is reduced. */
    private void setConnPulse(boolean on) {
        if (connDot == null) {
            return;
        }
        if (connPulseAnimator != null) {
            connPulseAnimator.cancel();
            connPulseAnimator = null;
            connDot.setAlpha(1f);
        }
        if (on && !reducedMotion()) {
            connPulseAnimator = ObjectAnimator.ofFloat(connDot, "alpha", 1f, 0.35f, 1f);
            connPulseAnimator.setDuration(900);
            connPulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
            connPulseAnimator.start();
        }
    }

    /** Bounded ripple foreground for flat buttons and tiles
     * (research section 2): the ripple spreads from the touch
     * point inside a rounded mask matching the view's shape. */
    private void rippleForeground(View v) {
        if (v == null || Build.VERSION.SDK_INT < 23) {
            return;
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(16));
        android.graphics.drawable.RippleDrawable ripple =
                new android.graphics.drawable.RippleDrawable(
                        ColorStateList.valueOf(0x40FFFFFF), null, mask);
        v.setForeground(ripple);
    }

    /** Page-change transition: a short ease-out fade of the page
     * coming in. Never blocks input; reduced motion keeps the
     * fade and drops any slide. */
    private void animatePageIn(View page) {
        if (page == null) {
            return;
        }
        page.animate().cancel();
        page.setAlpha(0.35f);
        page.animate().alpha(1f).setDuration(200).start();
    }

    /** One tap on the connection symbol: reconnect when paired,
     * open Settings pairing when not paired, and do nothing but
     * say so when already connected. */
    private void onConnectionSymbolTapped() {
        if (connected && keysReady) {
            appendLog("Already connected to " + connectedModel + ".");
            return;
        }
        if (certStore.isPaired()) {
            onReconnectClicked();
            return;
        }
        showPage(NavState.PAGE_SETTINGS);
        appendLog("Not paired yet — enter the TV IP in Settings and pair.");
    }

    /** Transient status (v2.1.6): written into the second line
     * of the connection pill, under the TV name — never as a
     * floating pill across the D-pad (the v2.1.5 HUD and the
     * channel/volume bubbles overlapped the pad and hid the
     * arrows). It reports what was SENT and says "check TV" —
     * never "now watching" — and the connection line comes
     * back 2.5 s later via refreshStatusCard(). */
    private void showChannelHud(String text) {
        if (statusLineView == null) {
            return;
        }
        hudShowingVolume = false;
        statusLineView.setText(text);
        if (hideHudRunnable != null) {
            mainHandler.removeCallbacks(hideHudRunnable);
        }
        hideHudRunnable = new Runnable() {
            @Override
            public void run() {
                hudShowingVolume = false;
                refreshStatusCard();
            }
        };
        mainHandler.postDelayed(hideHudRunnable, 2500);
    }

    /** Volume status: shows the VolumeState label in the
     * status line (a real report when the TV sent one,
     * "~ estimate" otherwise — the estimate is labelled as
     * one, never presented as a confirmed value). */
    private void showVolumeBubble() {
        if (statusLineView == null) {
            return;
        }
        hudShowingVolume = true;
        showChannelHud(volumeState.label());
        hudShowingVolume = true;
    }

    /** Channel-slider status: direction + "check TV", never a
     * fake channel number. */
    private void showChannelBubble(String text) {
        showChannelHud(text);
    }

    /** Refreshes a visible volume status line after a
     * field-50 report. */
    private void refreshVolumeHud() {
        if (hudShowingVolume && statusLineView != null) {
            statusLineView.setText(volumeState.label());
        }
    }

    /** Slider keys: drag travel becomes repeated keys, sent in
     * order, alongside the animation — never before it and never
     * delayed by it. Offline drags show "Not connected" and send
     * nothing. */
    private void onSliderKeys(boolean isVolume, int upKeys, int downKeys) {
        if (!connected || !keysReady) {
            showChannelHud("Not connected — tap the dot to connect");
            return;
        }
        for (int i = 0; i < upKeys; i++) {
            if (isVolume) {
                client.sendKey(RemoteMessages.KEY_VOLUME_UP, "Volume up");
                volumeState.stepUp();
            } else {
                client.sendKey(RemoteMessages.KEY_CHANNEL_UP, "Channel up");
            }
        }
        for (int i = 0; i < downKeys; i++) {
            if (isVolume) {
                client.sendKey(RemoteMessages.KEY_VOLUME_DOWN, "Volume down");
                volumeState.stepDown();
            } else {
                client.sendKey(RemoteMessages.KEY_CHANNEL_DOWN, "Channel down");
            }
        }
        if (isVolume) {
            showVolumeBubble();
        } else if (upKeys > 0) {
            showChannelBubble("Channel up sent — check TV");
        } else if (downKeys > 0) {
            showChannelBubble("Channel down sent — check TV");
        }
    }

    /** Switches the centre between the D-pad and the number pad,
     * with a short fade. The two never share the screen. */
    private void setPadMode(int mode) {
        padMode.show(mode);
        boolean dpad = padMode.isDpad();
        if (dpadView != null) {
            dpadView.setVisibility(dpad ? View.VISIBLE : View.GONE);
        }
        if (numbersWrap != null) {
            numbersWrap.setVisibility(dpad ? View.GONE : View.VISIBLE);
        }
        if (modeDpadToggle != null) {
            modeDpadToggle.setSelectedState(dpad);
        }
        if (modeNumpadToggle != null) {
            modeNumpadToggle.setSelectedState(!dpad);
        }
        if (centreWrap != null) {
            centreWrap.animate().cancel();
            if (reducedMotion()) {
                centreWrap.setAlpha(1f);
            } else {
                centreWrap.setAlpha(0.4f);
                centreWrap.animate().alpha(1f).setDuration(200).start();
            }
        }
        // v2.1.10: the phone's numeric keyboard follows the
        // keypad — open on Numbers, dismiss on Remote.
        if (dpad) {
            hideNumpadKeyboard();
        } else {
            showNumpadKeyboard();
        }
    }

    /** v2.1.10: open the phone's NUMERIC keyboard when the
     * numbers keypad is shown — the hidden numpadEdit takes
     * focus and its TextWatcher turns each typed digit into a
     * TV key press. Same 150 ms pattern as the pairing code
     * field; the delayed check makes sure the user has not
     * already switched back to the D-pad. */
    private void showNumpadKeyboard() {
        if (numpadEdit == null) {
            return;
        }
        numpadEdit.requestFocus();
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (numpadEdit == null || padMode == null || padMode.isDpad()) {
                    return;
                }
                InputMethodManager imm = (InputMethodManager)
                        getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(numpadEdit, InputMethodManager.SHOW_IMPLICIT);
                }
            }
        }, 150);
    }

    /** v2.1.10: dismiss the numeric keyboard when leaving the
     * numbers keypad for the D-pad. */
    private void hideNumpadKeyboard() {
        if (numpadEdit == null) {
            return;
        }
        InputMethodManager imm = (InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(numpadEdit.getWindowToken(), 0);
        }
        numpadEdit.clearFocus();
    }

    /** v2.1.5: the gear sheet — Quick controls (Mic, Air-mouse,
     * Gamepad, Tilt) + Routines, moved off the first screen into
     * this dialog from the top-bar gear. The buttons reuse the
     * existing handlers (onMicClicked, the setInputMode toggles,
     * onRoutineToggleClicked / runRoutineNow); the sheet refreshes
     * its own buttons from the live state after every tap, and
     * routine toggles also refresh the Settings card so the two
     * never disagree. */
    private void showGearSheet() {
        LinearLayout wrap = vertical();
        wrap.setPadding(dp(20), dp(12), dp(20), dp(8));
        wrap.addView(section("Quick controls"));
        wrap.addView(note("One input at a time — picking one stops the others."));
        LinearLayout row1 = horizontal();
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(8);
        row1.setLayoutParams(rowParams);
        gearMicButton = quickChip("Mic", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onMicClicked();
                refreshGearSheet();
            }
        });
        row1.addView(gearMicButton);
        gearMouseButton = quickChip("Air-mouse", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(inputMode.isMouse() ? InputMode.DPAD : InputMode.MOUSE);
                refreshGearSheet();
            }
        });
        row1.addView(gearMouseButton);
        LinearLayout row2 = horizontal();
        row2.setLayoutParams(rowParams);
        gearGamepadButton = quickChip("Gamepad", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(inputMode.isGamepad() ? InputMode.DPAD : InputMode.GAMEPAD);
                refreshGearSheet();
            }
        });
        row2.addView(gearGamepadButton);
        gearTiltButton = quickChip("Tilt", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(inputMode.isTilt() ? InputMode.DPAD : InputMode.TILT);
                refreshGearSheet();
            }
        });
        row2.addView(gearTiltButton);
        wrap.addView(row1);
        wrap.addView(row2);
        wrap.addView(section("Routines"));
        wrap.addView(note("Daily, at a time you pick. Arrive-home wakes the TV and opens "
                + "TiviMate; Bedtime puts it to sleep."));
        wrap.addView(gearRoutineRow(true));
        wrap.addView(gearRoutineRow(false));
        refreshGearSheet();
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Quick controls")
                .setView(wrap)
                .setPositiveButton("Done", null)
                .create();
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(glass(0xFFFFFFFF, 24));
        }
    }

    /** One gear-sheet routine row: time + ON/OFF toggle + Run. */
    private LinearLayout gearRoutineRow(final boolean arriveHome) {
        LinearLayout row = horizontal();
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(8);
        row.setLayoutParams(rowParams);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView timeView = new TextView(this);
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        timeView.setTextColor(TEXT);
        timeView.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(timeView);
        final Button toggleButton = makeButton("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onRoutineToggleClicked(arriveHome);
                refreshRoutinesView();
                refreshGearSheet();
            }
        });
        toggleButton.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(toggleButton);
        Button runButton = makeButton("Run", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                runRoutineNow(arriveHome ? RoutineSchedule.ROUTINE_ARRIVE_HOME
                        : RoutineSchedule.ROUTINE_BEDTIME);
            }
        });
        LinearLayout.LayoutParams runParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        runParams.leftMargin = dp(8);
        runButton.setLayoutParams(runParams);
        row.addView(runButton);
        if (arriveHome) {
            gearArriveTimeView = timeView;
            gearArriveToggleButton = toggleButton;
        } else {
            gearBedtimeTimeView = timeView;
            gearBedtimeToggleButton = toggleButton;
        }
        return row;
    }

    /** Refreshes the gear sheet's buttons from the live state. */
    private void refreshGearSheet() {
        if (gearMicButton != null) {
            styleQuickChip(gearMicButton, voiceListening);
        }
        if (gearMouseButton != null) {
            styleQuickChip(gearMouseButton, inputMode.isMouse());
        }
        if (gearGamepadButton != null) {
            styleQuickChip(gearGamepadButton, inputMode.isGamepad());
        }
        if (gearTiltButton != null) {
            styleQuickChip(gearTiltButton, inputMode.isTilt());
        }
        if (routineStore != null) {
            if (gearArriveTimeView != null) {
                gearArriveTimeView.setText("Arrive-home "
                        + routineStore.arriveHomeTimeText());
            }
            if (gearArriveToggleButton != null) {
                boolean on = routineStore.isArriveHomeEnabled();
                gearArriveToggleButton.setText(on ? "ON" : "OFF");
                setToggleBackground(gearArriveToggleButton, on);
            }
            if (gearBedtimeTimeView != null) {
                gearBedtimeTimeView.setText("Bedtime "
                        + routineStore.bedtimeTimeText());
            }
            if (gearBedtimeToggleButton != null) {
                boolean on = routineStore.isBedtimeEnabled();
                gearBedtimeToggleButton.setText(on ? "ON" : "OFF");
                setToggleBackground(gearBedtimeToggleButton, on);
            }
        }
    }

    /** Type-on-TV as a dialog (v1.5.0): the Remote page stays a
     * single no-scroll screen, and typing stays one tap away.
     * The IME readiness line lives here now. */
    private void showTypeDialog() {
        LinearLayout wrap = vertical();
        wrap.setPadding(dp(20), dp(8), dp(20), dp(8));
        final EditText typeEdit = makeEdit("Type here, then Send…",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        typeEdit.setMinHeight(dp(56));
        typeEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        wrap.addView(typeEdit);
        typeStatusView = note("Text field: none reported by the TV yet — "
                + "open a search or text box on the TV first.");
        wrap.addView(typeStatusView);
        refreshTypeStatus();
        // Recent texts (DeepSeek): tap one to fill the field.
        final java.util.List<String> recents = recentTexts();
        if (!recents.isEmpty()) {
            TextView recentLabel = note("Recent");
            LinearLayout.LayoutParams recentParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            recentParams.topMargin = dp(8);
            recentLabel.setLayoutParams(recentParams);
            wrap.addView(recentLabel);
            for (final String recent : recents) {
                TextView recentView = new TextView(this);
                recentView.setText(recent);
                recentView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                recentView.setTextColor(TEXT);
                recentView.setPadding(dp(4), dp(6), dp(4), dp(6));
                recentView.setClickable(true);
                recentView.setFocusable(true);
                recentView.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        typeEdit.setText(recent);
                        typeEdit.setSelection(recent.length());
                    }
                });
                wrap.addView(recentView);
            }
        }
        // Bottom row: Clear (text) + a 56dp circular gradient
        // Send button (paper plane). No drawn QWERTY — v2.1.10:
        // the phone keyboard opens itself when the dialog
        // opens (see below), so no extra tap is needed.
        LinearLayout bottomRow = horizontal();
        LinearLayout.LayoutParams bottomParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bottomParams.topMargin = dp(12);
        bottomRow.setLayoutParams(bottomParams);
        bottomRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        Button clearButton = makeButton("Clear", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                typeEdit.setText("");
            }
        });
        bottomRow.addView(clearButton);
        PlaybackGlyphView sendButton = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_SEND, false, "Send to TV");
        sendButton.setCircular(true);
        sendButton.setBackground(gradientDisc(28, DepthDrawable.STATE_IMPORTANT));
        LinearLayout.LayoutParams sendParams = new LinearLayout.LayoutParams(
                dp(56), dp(56));
        sendParams.leftMargin = dp(12);
        sendButton.setLayoutParams(sendParams);
        bottomRow.addView(sendButton);
        wrap.addView(bottomRow);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Type on TV")
                .setView(wrap)
                .setNegativeButton("Cancel", null)
                .create();
        // v2.1.11: keep the live dialog in a field (null when
        // closed); clear it on dismiss.
        typeDialog = dialog;
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                typeDialog = null;
            }
        });
        sendButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = typeEdit.getText().toString();
                if (text.isEmpty()) {
                    appendLog("Type something first.");
                    return;
                }
                client.sendText(text);
                recordRecentText(text);
                dialog.dismiss();
            }
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(glass(0xFFFFFFFF, 24));
            // v2.1.10: belt-and-braces — the window asks for the
            // keyboard on open, and the posted showSoftInput below
            // (same 150 ms pattern as the pairing code field)
            // opens it once the window has attached.
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        typeEdit.requestFocus();
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (typeDialog == null || !typeDialog.isShowing()) {
                    return;
                }
                InputMethodManager imm = (InputMethodManager)
                        getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(typeEdit, InputMethodManager.SHOW_IMPLICIT);
                }
            }
        }, 150);
    }

    /** Recent Type-on-TV texts, newest first (max 5), stored as
     * one newline-separated preference. */
    private static final int MAX_RECENT_TEXTS = 5;

    private java.util.List<String> recentTexts() {
        String raw = getSharedPreferences("tv_remote_direct", MODE_PRIVATE)
                .getString("recent_texts_v215", "");
        java.util.List<String> out = new java.util.ArrayList<String>();
        if (!raw.isEmpty()) {
            for (String line : raw.split("\n")) {
                if (!line.trim().isEmpty()) {
                    out.add(line);
                }
            }
        }
        return out;
    }

    private void recordRecentText(String text) {
        java.util.List<String> list = recentTexts();
        list.remove(text);
        list.add(0, text);
        while (list.size() > MAX_RECENT_TEXTS) {
            list.remove(list.size() - 1);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(list.get(i));
        }
        getSharedPreferences("tv_remote_direct", MODE_PRIVATE).edit()
                .putString("recent_texts_v215", sb.toString()).apply();
    }

    /** Digit-by-digit send animation for a channel tap
     * (research section 2): the number badge lights per digit at
     * the real send timing. The row's own touch-down feedback
     * (flash + scale, in channelRow) fires before the sequence
     * runs, so the tap is always seen landing. */
    private void animateChannelSend(final View row, final TextView numberView,
                                    final String digits) {
        if (numberView == null || digits == null || digits.isEmpty()) {
            return;
        }
        final long gap = Math.max(50L, currentDigitGapMs);
        for (int i = 0; i < digits.length(); i++) {
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    numberView.setTextColor(PRIMARY);
                    numberView.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            numberView.setTextColor(PRIMARY);
                        }
                    }, Math.max(80L, gap));
                }
            }, (long) i * gap);
        }
    }

    /** One app tile. v1.5.0: rectangular rounded tile, flat fill,
     * and redrawn bolder glyphs — one consistent stroke weight
     * (dp(3)) and larger shapes across all kinds, no brand
     * artwork, no text. Pressed state shows a light overlay.
     * The Slot contract (colour + glyph kind + name) is kept
     * from v1.4.2; only the drawing is redrawn. */
    private final class GlyphView extends View {
        private final ShortcutSlots.Slot slot;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        /** v2.1.6 icon chain (first non-null wins at draw time):
         * 1) the phone's own launcher icon — the launcher
         * activity's icon first, then the application icon — for
         * each candidate package (TV package, then its phone
         * alias; see LightGlassTheme.iconCandidatePackages).
         * The phone's PackageManager cannot see packages
         * installed only on the TV, so TV-only apps fall
         * through; 2) the bundled Simple Icons PNG (untinted);
         * 3) a code-drawn brand-coloured tile in the app's own
         * colours (Prime blue + smile, SmartTube red + play
         * triangle, OwnTV orange + screen, CocoFlix green +
         * clapperboard) — never a generic grey symbol; 4) the
         * Material Symbol PNG (tinted) — only for slots with
         * no brand tile; 5) a monogram, the last resort. A
         * missing resource never crashes — the chain just
         * falls through. The build report names the provenance
         * of each shortcut's icon. */
        private final Drawable packageIcon;
        private final Bitmap brandBitmap;
        private final Bitmap glyphBitmap;
        private boolean circular;

        GlyphView(ShortcutSlots.Slot slot) {
            super(MainActivity.this);
            this.slot = slot;
            setContentDescription(slot.name);
            setClickable(true);
            setFocusable(true);
            packageIcon = loadPackageIcon(slot);
            brandBitmap = loadBrandBitmap(
                    LightGlassTheme.brandDrawableName(slot.id));
            glyphBitmap = loadMaterialBitmap(slot.iconDrawable);
        }

        /** 1) The phone's own launcher icon — the launcher
         * activity's icon first (the mark as the user knows
         * it), then the application icon — for each candidate
         * package in order. Null when no candidate package is
         * installed on the phone. NOTE: this needs the
         * &lt;queries&gt; entries in AndroidManifest.xml for the
         * candidate packages — without them the launcher-intent
         * lookup silently returns null on Android 11+. */
        private Drawable loadPackageIcon(ShortcutSlots.Slot slot) {
            PackageManager pm = getContext().getPackageManager();
            for (String packageName
                    : LightGlassTheme.iconCandidatePackages(slot.id)) {
                try {
                    Intent intent = pm.getLaunchIntentForPackage(packageName);
                    if (intent != null && intent.getComponent() != null) {
                        Drawable d = pm.getActivityIcon(intent.getComponent());
                        if (d != null) {
                            return d;
                        }
                    }
                } catch (Exception ignored) {
                }
                try {
                    Drawable d = pm.getApplicationIcon(packageName);
                    if (d != null) {
                        return d;
                    }
                } catch (Exception ignored) {
                }
            }
            return null;
        }

        /** 2) The bundled Simple Icons PNG (untinted — the mark
         * keeps its own colours). Null when the slot has no
         * bundled mark (see LightGlassTheme.brandDrawableName). */
        private Bitmap loadBrandBitmap(String drawableName) {
            if (drawableName == null) {
                return null;
            }
            try {
                int resId = getResources().getIdentifier(
                        drawableName, "drawable", getPackageName());
                if (resId != 0) {
                    return BitmapFactory.decodeResource(getResources(), resId);
                }
            } catch (Exception ignored) {
            }
            return null;
        }

        /** 3) The Material Symbol PNG from the supplied pack
         * (tinted with the tile's muted accent at draw time).
         * Null when the resource is missing. */
        private Bitmap loadMaterialBitmap(String drawableName) {
            Bitmap bitmap = null;
            try {
                int resId = getResources().getIdentifier(
                        drawableName, "drawable", getPackageName());
                if (resId != 0) {
                    bitmap = BitmapFactory.decodeResource(getResources(), resId);
                }
            } catch (Exception ignored) {
            }
            return bitmap;
        }

        /** 3) Code-drawn brand tile (v2.1.6): the app's own
         * colours and a stylised version of its mark, drawn in
         * code — the fallback for TV-only apps the phone's
         * PackageManager cannot see (the exact APK artwork
         * could not be pulled: adb to the stick is blocked in
         * this sandbox). These are original stylised drawings,
         * not copied artwork: Prime's blue with a smile swoosh,
         * SmartTube's red with a play triangle and antenna,
         * OwnTV's orange with a screen outline, CocoFlix's
         * green with a clapperboard, YouTube's red with a play
         * triangle. Never a generic grey symbol. */
        private void drawBrandTile(Canvas canvas, float cx, float cy, float s) {
            float size = s * 0.62f;
            float left = cx - size / 2f;
            float top = cy - size / 2f;
            float radius = size * 0.18f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(LightGlassTheme.brandTileColor(slot.id));
            canvas.drawRoundRect(new RectF(left, top, left + size, top + size),
                    radius, radius, paint);
            paint.setColor(Color.WHITE);
            if ("prime".equals(slot.id)) {
                // Smile swoosh: a bottom arc with an arrow tip
                // at the right end.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.07f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                RectF arc = new RectF(left + size * 0.18f, top + size * 0.22f,
                        left + size * 0.82f, top + size * 0.78f);
                canvas.drawArc(arc, 20, 140, false, paint);
                Path tip = new Path();
                float tx = left + size * 0.80f;
                float ty = top + size * 0.66f;
                tip.moveTo(tx, ty);
                tip.lineTo(tx - size * 0.10f, ty - size * 0.06f);
                tip.lineTo(tx - size * 0.02f, ty + size * 0.08f);
                tip.close();
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(tip, paint);
            } else if ("smarttube_beta".equals(slot.id)) {
                // Play triangle with a small antenna above it.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.05f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(cx + size * 0.10f, top + size * 0.30f,
                        cx + size * 0.28f, top + size * 0.12f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx + size * 0.28f, top + size * 0.12f,
                        size * 0.045f, paint);
                Path tri = new Path();
                tri.moveTo(cx - size * 0.12f, top + size * 0.38f);
                tri.lineTo(cx + size * 0.22f, top + size * 0.58f);
                tri.lineTo(cx - size * 0.12f, top + size * 0.78f);
                tri.close();
                canvas.drawPath(tri, paint);
            } else if ("owntv".equals(slot.id)) {
                // Screen outline with a stand.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.06f);
                canvas.drawRoundRect(new RectF(left + size * 0.20f, top + size * 0.26f,
                        left + size * 0.80f, top + size * 0.68f),
                        size * 0.05f, size * 0.05f, paint);
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(cx, top + size * 0.68f, cx, top + size * 0.76f, paint);
                canvas.drawLine(cx - size * 0.10f, top + size * 0.76f,
                        cx + size * 0.10f, top + size * 0.76f, paint);
            } else if ("cocoflix".equals(slot.id)) {
                // Clapperboard: a board with a hinged top strip
                // and diagonal stripes.
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(new RectF(left + size * 0.18f, top + size * 0.32f,
                        left + size * 0.82f, top + size * 0.78f),
                        size * 0.05f, size * 0.05f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.05f);
                canvas.drawLine(left + size * 0.18f, top + size * 0.32f,
                        left + size * 0.82f, top + size * 0.20f, paint);
                canvas.drawLine(left + size * 0.30f, top + size * 0.30f,
                        left + size * 0.42f, top + size * 0.20f, paint);
                canvas.drawLine(left + size * 0.52f, top + size * 0.27f,
                        left + size * 0.64f, top + size * 0.17f, paint);
            } else {
                // YouTube (and any future red tile): play triangle.
                Path tri = new Path();
                tri.moveTo(cx - size * 0.10f, top + size * 0.32f);
                tri.lineTo(cx + size * 0.24f, top + size * 0.55f);
                tri.lineTo(cx - size * 0.10f, top + size * 0.78f);
                tri.close();
                canvas.drawPath(tri, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        /** v2.1.5: circular mode for the Remote-page tiles — no
         * drawn tile (the caller sets a raised glass-disc
         * background) and no pressed overlay (the disc dips
         * itself). The glyph / monogram drawing is unchanged. */
        void setCircular(boolean value) {
            circular = value;
            invalidate();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            // Glass tile (S6/S12, v2.0.0 frosted): translucent
            // glass fill, muted accent border, large accent glyph.
            // No brand fills: the glyph colour is the accent, the
            // tile itself stays dark. Circular mode skips the tile
            // — the caller's DepthDrawable disc is the surface.
            if (!circular) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(GLASS_FILL);
                canvas.drawRoundRect(new RectF(0, 0, w, h), dp(12), dp(12), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setColor(slot.tileColor);
                canvas.drawRoundRect(new RectF(dp(1), dp(1), w - dp(1), h - dp(1)),
                        dp(12), dp(12), paint);
            }
            float cx = w / 2f;
            float cy = h / 2f;
            float s = Math.min(w, h);
            if (packageIcon != null) {
                // 1) Real launcher icon — drawn at full size, its
                // own artwork (adaptive icons draw their own
                // background; the glass disc frames it).
                float size = s * 0.72f;
                packageIcon.setBounds((int) (cx - size / 2f), (int) (cy - size / 2f),
                        (int) (cx + size / 2f), (int) (cy + size / 2f));
                packageIcon.draw(canvas);
            } else if (brandBitmap != null) {
                // 2) Bundled brand mark — UNTINTED, its own colours.
                float size = s * 0.62f;
                RectF dst = new RectF(cx - size / 2f, cy - size / 2f,
                        cx + size / 2f, cy + size / 2f);
                canvas.drawBitmap(brandBitmap, null, dst, null);
            } else if (LightGlassTheme.hasBrandTile(slot.id)) {
                // 3) Code-drawn brand tile in the app's own
                // colours — the fallback for TV-only apps the
                // phone's PackageManager cannot see. Never a
                // generic grey symbol.
                drawBrandTile(canvas, cx, cy, s);
            } else if (glyphBitmap != null) {
                // 4) Material Symbol, tinted with the tile accent
                // — only for slots with no brand tile.
                float size = s * 0.62f;
                RectF dst = new RectF(cx - size / 2f, cy - size / 2f,
                        cx + size / 2f, cy + size / 2f);
                Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
                tint.setColorFilter(new PorterDuffColorFilter(slot.tileColor,
                        PorterDuff.Mode.SRC_IN));
                canvas.drawBitmap(glyphBitmap, null, dst, tint);
            } else {
                // Fallback: accent disc with the app's initial.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(slot.tileColor);
                canvas.drawCircle(cx, cy, s * 0.22f, paint);
                paint.setColor(TEXT);
                paint.setTextSize(s * 0.30f);
                paint.setTextAlign(Paint.Align.CENTER);
                Paint.FontMetrics fm = paint.getFontMetrics();
                canvas.drawText(slot.name.substring(0, 1), cx,
                        cy - (fm.ascent + fm.descent) / 2f, paint);
                paint.setTextAlign(Paint.Align.LEFT);
            }
            if (isPressed() && !circular) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x22FFFFFF);
                canvas.drawRoundRect(new RectF(0, 0, w, h), dp(12), dp(12), paint);
            }
        }

        private void drawPlayTriangle(Canvas canvas, float cx, float cy, float size) {
            Path triangle = new Path();
            triangle.moveTo(cx - size * 0.55f, cy - size * 0.75f);
            triangle.lineTo(cx + size * 0.85f, cy);
            triangle.lineTo(cx - size * 0.55f, cy + size * 0.75f);
            triangle.close();
            canvas.drawPath(triangle, paint);
        }
    }

    /** The circular D-pad (v2.1.5): one 192dp glass dish with four
     * 56dp raised circular arrow buttons around a 64dp gradient
     * OK disc. Every circle is a DepthDrawable (shadow layers +
     * top sheen), so the pad reads as raised 3D, not flat. Hit-
     * testing is by circle distance (nearest arrow centre within
     * 28dp, OK within 32dp); outside all circles is no zone.
     * Hold-to-repeat on the directions; the pressed arrow swaps
     * to the gradient disc with a white chevron. Offline taps
     * show "Not connected" instead of sending. */
    private final class DpadView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int pressedZone = 0;
        private boolean repeating;
        /** v2.1.6: the dish diameter is set by the layout pass
         * (layoutForUsable) — 216dp on a 360dp-wide phone,
         * larger on wider/taller screens. The view's own
         * measured size is the authority at draw time. */
        private int dishDiameterDp = LightGlassTheme.DISH_DP;
        /** v2.1.5: the 3D circles — dish, idle arrow, pressed
         * arrow (gradient), OK disc (gradient). Created once; the
         * bounds are set per draw from the view size. */
        private final DepthDrawable dishDrawable;
        private final DepthDrawable arrowDrawable;
        private final DepthDrawable arrowPressedDrawable;
        private final DepthDrawable okDrawable;

        DpadView() {
            super(MainActivity.this);
            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(sp(15));
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setShadowLayer(dp(1), 0f, dp(1), 0x33000000);
            setContentDescription("Direction pad. Up, down, left, right, and OK in the centre.");
            setFocusable(true);
            float d = density();
            dishDrawable = DepthDrawable.restingElevated(GLASS_FILL_SOFT,
                    dp(LightGlassTheme.DISH_DP / 2), d,
                    LightGlassTheme.DISH_ELEVATION_DP);
            arrowDrawable = DepthDrawable.restingElevated(GLASS_FILL,
                    dp(LightGlassTheme.ARROW_DP / 2), d,
                    LightGlassTheme.BUTTON_ELEVATION_DP);
            arrowPressedDrawable = DepthDrawable.gradientElevated(
                    LightGlassTheme.gradientStops(),
                    dp(LightGlassTheme.ARROW_DP / 2), d,
                    DepthDrawable.STATE_SELECTED, LightGlassTheme.BUTTON_ELEVATION_DP);
            okDrawable = DepthDrawable.gradientElevated(
                    LightGlassTheme.gradientStops(),
                    dp(LightGlassTheme.OK_DP / 2), d,
                    DepthDrawable.STATE_IMPORTANT, LightGlassTheme.OK_ELEVATION_DP);
        }

        /** v2.1.6: the layout pass sets the dish diameter for
         * this screen (216dp on a 360dp phone, up to the
         * width cap on larger ones). The view is re-measured
         * and redrawn. */
        void setDishDiameterDp(int dishDp) {
            dishDiameterDp = Math.max(LightGlassTheme.DISH_MIN_DP,
                    Math.min(LightGlassTheme.dishMaxForWidth(screenWidthDp()), dishDp));
            requestLayout();
            invalidate();
        }

        /** Dish radius in px: half the layout-set dish
         * diameter, shrunk proportionally only on a screen
         * too narrow to hold it so the pad never clips. */
        private float dishRadiusPx() {
            return Math.min(dp(dishDiameterDp / 2),
                    Math.min(getWidth(), getHeight()) / 2f - dp(6));
        }

        /** Geometry scale: 1 on a normal phone, smaller when the
         * dish had to shrink. Arrow centres, radii and chevrons
         * scale with it so the pad stays proportional. */
        private float geometryScale() {
            return dishRadiusPx() / dp(dishDiameterDp / 2);
        }

        /** 0 = none, 1 = up, 2 = down, 3 = left, 4 = right, 5 = OK. */
        private int zoneFor(float x, float y) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float dx = x - cx;
            float dy = y - cy;
            float dist = (float) Math.hypot(dx, dy);
            float scale = geometryScale();
            if (dist <= dp(LightGlassTheme.OK_DP / 2) * scale) {
                return 5;
            }
            float arrowOffset = dp(LightGlassTheme.arrowCentreOffsetDp()) * scale;
            float arrowRadius = dp(LightGlassTheme.ARROW_DP / 2) * scale;
            float[][] centres = {
                    {cx, cy - arrowOffset},
                    {cx, cy + arrowOffset},
                    {cx - arrowOffset, cy},
                    {cx + arrowOffset, cy}
            };
            for (int i = 0; i < centres.length; i++) {
                float ddx = x - centres[i][0];
                float ddy = y - centres[i][1];
                if (Math.hypot(ddx, ddy) <= arrowRadius) {
                    return i + 1;
                }
            }
            return 0;
        }

        private void fireZone(int zone) {
            if (zone == 1) {
                client.sendKey(RemoteMessages.KEY_DPAD_UP, "Up");
            } else if (zone == 2) {
                client.sendKey(RemoteMessages.KEY_DPAD_DOWN, "Down");
            } else if (zone == 3) {
                client.sendKey(RemoteMessages.KEY_DPAD_LEFT, "Left");
            } else if (zone == 4) {
                client.sendKey(RemoteMessages.KEY_DPAD_RIGHT, "Right");
            } else if (zone == 5) {
                client.sendKey(RemoteMessages.KEY_DPAD_CENTER, "OK");
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                // v2.0.1: in tilt mode the directions come from
                // tilting, so the whole pad is the OK button — a tap
                // anywhere on it sends OK. The small centre circle
                // was too hard to hit while holding the phone
                // tilted (6 Nov home test). Tilt OFF keeps the
                // normal zone behaviour below.
                if (tiltEnabled) {
                    // v2.0.7: a rear double-tap just fired OK — its
                    // tap-anywhere twin must not fire a second OK.
                    if (android.os.SystemClock.uptimeMillis() < suppressTiltTapOkUntilMs) {
                        return true;
                    }
                    pressedZone = 5;
                    repeating = false;
                    invalidate();
                    if (!connected || !keysReady) {
                        showChannelHud("Not connected — tap the dot to connect");
                        return true;
                    }
                    pressFeedback(this);
                    fireZone(5);
                    return true;
                }
                int zone = zoneFor(event.getX(), event.getY());
                if (zone == 0) {
                    return false;
                }
                // v2.0.8: in Air-mouse / Gamepad mode the pad
                // directions are off — selecting a mode stops the
                // others, and a tap here must not fight the motion
                // input. The HUD says where to switch back. (In
                // Tilt mode the branch above already made the whole
                // pad the OK button.)
                if (!inputMode.allowsPadDirections()) {
                    showChannelHud(inputMode.label()
                            + " is on — switch the input mode on the Tilt tab to use the pad");
                    return true;
                }
                pressedZone = zone;
                repeating = false;
                invalidate();
                if (!connected || !keysReady) {
                    showChannelHud("Not connected — tap the dot to connect");
                    return true;
                }
                pressFeedback(this);
                fireZone(zone);
                if (zone != 5) {
                    mainHandler.postDelayed(repeatRunnable, 400);
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL) {
                pressedZone = 0;
                repeating = false;
                mainHandler.removeCallbacks(repeatRunnable);
                invalidate();
                return true;
            }
            return true;
        }

        private final Runnable repeatRunnable = new Runnable() {
            @Override
            public void run() {
                if (pressedZone == 0 || pressedZone == 5) {
                    return;
                }
                repeating = true;
                fireZone(pressedZone);
                mainHandler.postDelayed(this, 250);
            }
        };

        /** v2.0.5 crash fix: stops the held-key repeat (called from
         * onDestroy so a repeat cannot fire into the shut-down send
         * executor and kill the app). */
        void cancelRepeat() {
            pressedZone = 0;
            repeating = false;
            mainHandler.removeCallbacks(repeatRunnable);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float dishR = dishRadiusPx();
            float scale = geometryScale();
            float arrowOffset = dp(LightGlassTheme.arrowCentreOffsetDp()) * scale;
            float arrowR = dp(LightGlassTheme.ARROW_DP / 2) * scale;
            float okR = dp(LightGlassTheme.OK_DP / 2) * scale;
            int[] state = getDrawableState();
            // The dish: a raised white-glass circle (shadow + sheen
            // from the depth system, not a flat fill).
            dishDrawable.setBounds((int) (cx - dishR), (int) (cy - dishR),
                    (int) (cx + dishR), (int) (cy + dishR));
            dishDrawable.setState(state);
            dishDrawable.draw(canvas);
            // Recessed inner ring (v2.1.6): a darker inset circle
            // inside the dish, so the arrows and OK sit in a
            // "bowl" — the dish edge reads as raised, the centre
            // as pressed in. A darker fill plus a 1dp shadow
            // line on its upper inner edge (light from top-left).
            float ringR = dishR * 0.78f;
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFD9E4F2);
            canvas.drawCircle(cx, cy, ringR, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, dp(1)));
            paint.setColor(0x66839BC0);
            canvas.drawArc(new RectF(cx - ringR, cy - ringR, cx + ringR, cy + ringR),
                    200, 140, false, paint);
            paint.setColor(0xCCFFFFFF);
            canvas.drawArc(new RectF(cx - ringR, cy - ringR, cx + ringR, cy + ringR),
                    20, 140, false, paint);
            // The four arrow discs: white glass idle, gradient disc
            // while pressed (the disc dips itself on press).
            float[][] centres = {
                    {cx, cy - arrowOffset},
                    {cx, cy + arrowOffset},
                    {cx - arrowOffset, cy},
                    {cx + arrowOffset, cy}
            };
            for (int i = 0; i < centres.length; i++) {
                DepthDrawable disc = pressedZone == i + 1
                        ? arrowPressedDrawable : arrowDrawable;
                disc.setBounds((int) (centres[i][0] - arrowR),
                        (int) (centres[i][1] - arrowR),
                        (int) (centres[i][0] + arrowR),
                        (int) (centres[i][1] + arrowR));
                disc.setState(state);
                disc.draw(canvas);
            }
            // Centre OK disc: the blue-to-violet gradient, always.
            okDrawable.setBounds((int) (cx - okR), (int) (cy - okR),
                    (int) (cx + okR), (int) (cy + okR));
            okDrawable.setState(state);
            okDrawable.draw(canvas);
            // Chevrons: gradient glyphs — white-to-pale on the
            // pressed gradient disc, dark-to-darker idle. No
            // direction words (v2.1.5 is icon-only on the pad).
            float chev = dp(11) * scale;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(4));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            drawChevron(canvas, cx, cy - arrowOffset, 1, chev);
            drawChevron(canvas, cx, cy + arrowOffset, 2, chev);
            drawChevron(canvas, cx - arrowOffset, cy, 3, chev);
            drawChevron(canvas, cx + arrowOffset, cy, 4, chev);
            // "OK" in white on the gradient disc.
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float textY = cy - (fm.ascent + fm.descent) / 2f;
            canvas.drawText("OK", cx, textY, textPaint);
        }

        private void drawChevron(Canvas canvas, float x, float y, int zone, float s) {
            boolean pressed = pressedZone == zone;
            paint.setShader(new LinearGradient(0, y - s, 0, y + s,
                    pressed ? 0xFFFFFFFF : 0xFF2A3A52,
                    pressed ? 0xFFDCE6FF : TEXT, Shader.TileMode.CLAMP));
            Path p = new Path();
            if (zone == 1) {
                p.moveTo(x - s, y + s * 0.6f);
                p.lineTo(x, y - s * 0.6f);
                p.lineTo(x + s, y + s * 0.6f);
            } else if (zone == 2) {
                p.moveTo(x - s, y - s * 0.6f);
                p.lineTo(x, y + s * 0.6f);
                p.lineTo(x + s, y - s * 0.6f);
            } else if (zone == 3) {
                p.moveTo(x + s * 0.6f, y - s);
                p.lineTo(x - s * 0.6f, y);
                p.lineTo(x + s * 0.6f, y + s);
            } else {
                p.moveTo(x - s * 0.6f, y - s);
                p.lineTo(x + s * 0.6f, y);
                p.lineTo(x - s * 0.6f, y + s);
            }
            canvas.drawPath(p, paint);
            paint.setShader(null);
        }
    }

    /** v2.1.5: a raised 3D circular sound button (52dp) — channel
     * up/down on the left of the pad, volume up/down on the right.
     * Idle is the white-glass disc; while held it swaps to the
     * gradient disc with a white glyph. Hold-to-repeat (400ms
     * first, then 250ms) goes through onSliderKeys, so a held
     * button steps repeatedly like the old edge sliders did.
     * Long-press labels do not apply here — the press IS the
     * action (a key fires on touch-down), so the first-run coach
     * marks and the content description carry the meaning. */
    private final class CircleButton extends View {
        static final int KIND_CH_UP = 0;
        static final int KIND_CH_DOWN = 1;
        static final int KIND_VOL_UP = 2;
        static final int KIND_VOL_DOWN = 3;

        private final int kind;
        private final boolean isVolume;
        private final boolean up;
        private boolean held;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final DepthDrawable idleDisc;
        private final DepthDrawable heldDisc;
        private final Runnable repeatRunnable = new Runnable() {
            @Override
            public void run() {
                if (!held) {
                    return;
                }
                onSliderKeys(isVolume, up ? 1 : 0, up ? 0 : 1);
                mainHandler.postDelayed(this, 250);
            }
        };

        CircleButton(int kind, String description) {
            super(MainActivity.this);
            this.kind = kind;
            isVolume = kind == KIND_VOL_UP || kind == KIND_VOL_DOWN;
            up = kind == KIND_CH_UP || kind == KIND_VOL_UP;
            setContentDescription(description);
            setClickable(true);
            setFocusable(true);
            idleDisc = glassDisc(LightGlassTheme.SOUND_DP / 2,
                    LightGlassTheme.BUTTON_ELEVATION_DP);
            heldDisc = gradientDisc(LightGlassTheme.SOUND_DP / 2,
                    DepthDrawable.STATE_SELECTED, LightGlassTheme.BUTTON_ELEVATION_DP);
            setBackground(idleDisc);
            setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    if (event.getAction() == MotionEvent.ACTION_DOWN) {
                        held = true;
                        setBackground(heldDisc);
                        invalidate();
                        pressFeedback(v);
                        onSliderKeys(isVolume, up ? 1 : 0, up ? 0 : 1);
                        mainHandler.postDelayed(repeatRunnable, 400);
                        return true;
                    }
                    if (event.getAction() == MotionEvent.ACTION_UP
                            || event.getAction() == MotionEvent.ACTION_CANCEL) {
                        held = false;
                        mainHandler.removeCallbacks(repeatRunnable);
                        setBackground(idleDisc);
                        invalidate();
                        return true;
                    }
                    return false;
                }
            });
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float s = Math.min(w, h);
            float u = s / 2f;
            paint.setShader(new LinearGradient(0, cy - u * 0.5f, 0, cy + u * 0.5f,
                    held ? 0xFFFFFFFF : 0xFF2A3A52,
                    held ? 0xFFDCE6FF : TEXT, Shader.TileMode.CLAMP));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if (isVolume) {
                // Speaker body + plus / minus.
                paint.setStyle(Paint.Style.FILL);
                Path speaker = new Path();
                speaker.moveTo(cx - u * 0.55f, cy - u * 0.10f);
                speaker.lineTo(cx - u * 0.28f, cy - u * 0.10f);
                speaker.lineTo(cx - u * 0.02f, cy - u * 0.34f);
                speaker.lineTo(cx - u * 0.02f, cy + u * 0.34f);
                speaker.lineTo(cx - u * 0.28f, cy + u * 0.10f);
                speaker.lineTo(cx - u * 0.55f, cy + u * 0.10f);
                speaker.close();
                canvas.drawPath(speaker, paint);
                paint.setStyle(Paint.Style.STROKE);
                if (up) {
                    canvas.drawLine(cx + u * 0.22f, cy - u * 0.28f,
                            cx + u * 0.22f, cy + u * 0.28f, paint);
                }
                canvas.drawLine(cx + u * 0.02f, cy,
                        cx + u * 0.42f, cy, paint);
            } else {
                // v2.1.6: "+" / "−" inside the channel circles
                // (24sp, per the synthesis) — the channel pair
                // reads as up/down at a glance, and the CH/VOL
                // captions above the stacks name them.
                float cs = u * 0.42f;
                if (up) {
                    canvas.drawLine(cx, cy - cs, cx, cy + cs, paint);
                }
                canvas.drawLine(cx - cs, cy, cx + cs, cy, paint);
            }
            paint.setShader(null);
        }
    }

    /** v2.1.5: a bottom-nav icon (52dp touch target). The glyph is
     * drawn in code with a gradient (dark idle, white selected);
     * the selected state is a 44dp gradient disc drawn centered
     * through the depth system (shadow + sheen), so the disc is
     * smaller than the touch target. The long-press Remote/Mirror
     * toggle lives on these icons (existing behaviour); long-press
     * labels are skipped here for that reason. */
    private final class NavIconView extends View {
        static final int ICON_DPAD = 0;
        static final int ICON_LIST = 1;
        static final int ICON_MIRROR = 2;
        static final int ICON_TILT = 3;
        static final int ICON_GEAR = 4;

        private final int kind;
        private boolean selected;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final DepthDrawable discDrawable;

        NavIconView(int kind, String description) {
            super(MainActivity.this);
            this.kind = kind;
            setContentDescription(description);
            setClickable(true);
            setFocusable(true);
            discDrawable = DepthDrawable.gradient(LightGlassTheme.gradientStops(),
                    dp(LightGlassTheme.NAV_DISC_DP / 2), density(),
                    DepthDrawable.STATE_SELECTED);
        }

        void setSelectedState(boolean value) {
            if (selected != value) {
                selected = value;
                invalidate();
            }
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float s = dp(26);
            if (selected) {
                float r = dp(LightGlassTheme.NAV_DISC_DP / 2);
                discDrawable.setBounds((int) (cx - r), (int) (cy - r),
                        (int) (cx + r), (int) (cy + r));
                discDrawable.setState(getDrawableState());
                discDrawable.draw(canvas);
            }
            paint.setShader(new LinearGradient(0, cy - s / 2f, 0, cy + s / 2f,
                    selected ? 0xFFFFFFFF : 0xFF2A3A52,
                    selected ? 0xFFDCE6FF : TEXT, Shader.TileMode.CLAMP));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if (kind == ICON_DPAD) {
                Path diamond = new Path();
                diamond.moveTo(cx, cy - s * 0.42f);
                diamond.lineTo(cx + s * 0.42f, cy);
                diamond.lineTo(cx, cy + s * 0.42f);
                diamond.lineTo(cx - s * 0.42f, cy);
                diamond.close();
                canvas.drawPath(diamond, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, s * 0.10f, paint);
            } else if (kind == ICON_LIST) {
                paint.setStyle(Paint.Style.FILL);
                for (int row = -1; row <= 1; row++) {
                    float y = cy + row * s * 0.30f;
                    canvas.drawCircle(cx - s * 0.38f, y, s * 0.07f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawLine(cx - s * 0.18f, y, cx + s * 0.42f, y, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            } else if (kind == ICON_MIRROR) {
                canvas.drawRoundRect(new RectF(cx - s * 0.44f, cy - s * 0.38f,
                        cx + s * 0.44f, cy + s * 0.18f), dp(4), dp(4), paint);
                canvas.drawArc(new RectF(cx - s * 0.28f, cy + s * 0.02f,
                        cx + s * 0.28f, cy + s * 0.58f), 20, 140, false, paint);
            } else if (kind == ICON_TILT) {
                canvas.save();
                canvas.rotate(18, cx, cy);
                canvas.drawRoundRect(new RectF(cx - s * 0.26f, cy - s * 0.44f,
                        cx + s * 0.26f, cy + s * 0.44f), dp(5), dp(5), paint);
                canvas.restore();
                canvas.drawArc(new RectF(cx - s * 0.52f, cy - s * 0.52f,
                        cx + s * 0.52f, cy + s * 0.52f), -120, 70, false, paint);
            } else { // ICON_GEAR: circle + spokes.
                canvas.drawCircle(cx, cy, s * 0.30f, paint);
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4.0;
                    float x1 = cx + (float) Math.cos(angle) * s * 0.38f;
                    float y1 = cy + (float) Math.sin(angle) * s * 0.38f;
                    float x2 = cx + (float) Math.cos(angle) * s * 0.54f;
                    float y2 = cy + (float) Math.sin(angle) * s * 0.54f;
                    canvas.drawLine(x1, y1, x2, y2, paint);
                }
            }
            paint.setShader(null);
        }
    }

    /** The v1.5.0 Remote page: one fixed screen, no scroll.
     * Slim top bar (one-tap connection symbol + gear), one
     * status line, mode row, the big diamond pad flanked by the
     * channel/volume edge sliders, one playback row, one
     * Home/Back/Menu row, and five rectangular tiles. No
     * how-to paragraphs anywhere on this page. */
    // ---- Now Playing Level 1 card (v2.0.7) ----

    /** Sends one playback key over the active Wi-Fi session; the
     * send is dropped with a plain log line when not connected —
     * the keys must never leak to the wrong TV. */
    private void sendPlaybackKey(int keyCode, String label) {
        if (client == null || !client.isConnected()) {
            appendLog("Playback: not connected — tap the dot to connect first.");
            return;
        }
        client.sendKey(keyCode, label);
    }


    private LinearLayout buildRemotePage() {
        LinearLayout root = vertical();
        // v2.0.0: no flat background — the shell gradient shows
        // through, so the whole page reads as one glass surface.
        root.setPadding(dp(16), 0, dp(16), dp(12));
        // v2.2.0: WRAP_CONTENT height — the page lives inside a
        // ScrollView now (its D-pad area is a fixed height), so
        // on short windows / enlarged text the page scrolls
        // instead of clipping or shrinking the targets.
        root.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // v2.1.6: the responsive layout — one budget for the
        // whole page (Perplexity's 640dp table, labels counted):
        // pill 56 + mode 48 + centre + playback 48 + label 16
        // + nav 56 + shortcuts 64 + 5 x gap. The centre takes
        // the surplus (the D-pad is the hero); once the dish
        // hits its width cap the gaps grow to 20dp. The stack
        // height is the screen minus the status bar and the
        // shell footprint: 8dp shell top padding + 56dp bottom
        // nav + 12dp nav bottom margin + 12dp root bottom
        // padding = 88dp (the synthesis table's 24dp nav inset
        // is the 12 + 12 at the bottom).
        DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
        int screenHeightDp = (int) (displayMetrics.heightPixels / displayMetrics.density);
        int screenWidthDp = (int) (displayMetrics.widthPixels / displayMetrics.density);
        int statusBarDp = (int) (statusBarHeightPx() / displayMetrics.density);
        int pageHeightDp = screenHeightDp - statusBarDp - 88;
        LightGlassTheme.Layout remoteLayout = LightGlassTheme.layoutForUsable(
                pageHeightDp, true, screenWidthDp);
        // The numbers keypad shrinks its buttons to fit a short
        // centre (4 rows + 3 gaps inside the centre's inner
        // height); on a normal phone it stays 48dp.
        numberButtonDp = Math.min(LightGlassTheme.NUMBER_DP,
                (remoteLayout.centreDp - 2 * LightGlassTheme.CENTRE_PADDING_DP
                        - 3 * LightGlassTheme.NUMBER_GAP_DP) / 4);

        // Slim top bar: connection symbol (one tap) + gear.
        // v2.0.0: a glass pill, so the TV name + status read as
        // the page header instead of plain text on navy.
        // v2.2.0: the status line is a 13sp second line INSIDE
        // the pill, under the TV name (not a loose line below
        // it), and the Halo-Dial logo sits at the left — one
        // header element instead of a pill + a line, so the page
        // reads slimmer and the D-pad gets the room.
        LinearLayout topBar = horizontal();
        LinearLayout.LayoutParams topParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topBar.setLayoutParams(topParams);
        topBar.setBackground(depthElevated(GLASS_FILL, 20,
                LightGlassTheme.TOP_PILL_ELEVATION_DP));
        topBar.setPadding(dp(12), dp(4), dp(8), dp(4));
        topBar.setMinimumHeight(dp(LightGlassTheme.TOP_PILL_DP));
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        HaloDialView logoView = new HaloDialView(this);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(
                dp(32), dp(32));
        logoParams.rightMargin = dp(8);
        logoView.setLayoutParams(logoParams);
        logoView.setContentDescription("My TV Remote");
        topBar.addView(logoView);
        connectionTapView = vertical();
        connectionTapView.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tapParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        connectionTapView.setLayoutParams(tapParams);
        connectionTapView.setClickable(true);
        connectionTapView.setFocusable(true);
        connectionTapView.setContentDescription(
                "Connection status. Tap to connect or reconnect.");
        LinearLayout nameRow = horizontal();
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        connDot = new View(this);
        connDot.setLayoutParams(new LinearLayout.LayoutParams(dp(8), dp(8)));
        connDot.setBackground(beadDrawable(SECONDARY));
        nameRow.addView(connDot);
        connLabel = new TextView(this);
        connLabel.setText("Not paired");
        connLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        connLabel.setTypeface(Typeface.DEFAULT_BOLD);
        connLabel.setTextColor(TEXT);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.leftMargin = dp(8);
        connLabel.setLayoutParams(labelParams);
        nameRow.addView(connLabel);
        connectionTapView.addView(nameRow);
        // Status line, second line inside the pill, aligned under
        // the TV name (dot width + gap).
        statusLineView = new TextView(this);
        statusLineView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusLineView.setTextColor(SECONDARY);
        statusLineView.setMaxLines(1);
        statusLineView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.leftMargin = dp(16);
        statusLineView.setLayoutParams(statusParams);
        connectionTapView.addView(statusLineView);
        // v2.0.8: amber host-mismatch line (Wi-Fi vs Bluetooth on
        // different TVs) — hidden unless there is a mismatch.
        mismatchLineView = new TextView(this);
        mismatchLineView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        mismatchLineView.setTextColor(AMBER);
        mismatchLineView.setMaxLines(2);
        mismatchLineView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mismatchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mismatchParams.leftMargin = dp(16);
        mismatchLineView.setLayoutParams(mismatchParams);
        mismatchLineView.setVisibility(View.GONE);
        connectionTapView.addView(mismatchLineView);
        connectionTapView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onConnectionSymbolTapped();
            }
        });
        topBar.addView(connectionTapView);
        // Voice mic (v1.7.0, S3): right end of the slim top bar,
        // same 48dp size as the gear. Licensed mic glyph from the
        // supplied icon pack (tile_mic.png, white PNG, tinted at
        // draw time); a missing resource falls back to a disc
        // with "M" — the button still works, never a crash.
        micView = new ImageView(this);
        micView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        micView.setContentDescription("Voice search. Tap and say a channel name or a title.");
        micView.setClickable(true);
        micView.setFocusable(true);
        try {
            micBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.tile_mic);
        } catch (Exception ignored) {
            micBitmap = null;
        }
        refreshMicView();
        micView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onMicClicked();
            }
        });
        // v2.1.5: the mic is a 48dp raised circular icon button —
        // icon-only, with a long-press label. The white mic PNG is
        // tinted dark (blue while listening) by refreshMicView.
        micView.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        micView.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams micParams = new LinearLayout.LayoutParams(
                dp(48), dp(48));
        micParams.rightMargin = dp(8);
        micView.setLayoutParams(micParams);
        attachLongPressLabel(micView, "Mic — voice search");
        topBar.addView(micView);
        // v2.1.5: gear (Quick controls + Routines sheet) and Power
        // are 48dp raised circular icon buttons — icon-only, with
        // long-press labels. Settings keeps its own tab.
        PlaybackGlyphView gearButton = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_GEAR, false, "Quick controls and routines");
        gearButton.setCircular(true);
        gearButton.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        gearButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                showGearSheet();
            }
        });
        LinearLayout.LayoutParams gearParams = new LinearLayout.LayoutParams(
                dp(48), dp(48));
        gearParams.rightMargin = dp(8);
        gearButton.setLayoutParams(gearParams);
        attachLongPressLabel(gearButton, "Quick controls and routines");
        topBar.addView(gearButton);
        PlaybackGlyphView powerButton = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_POWER, false, "Power");
        powerButton.setCircular(true);
        powerButton.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        powerButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                if (client != null && client.isConnected()) {
                    client.sendKey(RemoteMessages.KEY_POWER, "Power");
                } else {
                    showChannelHud("Not connected — connect first to send Power.");
                    appendLog("Power pressed while disconnected.");
                }
            }
        });
        powerButton.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        attachLongPressLabel(powerButton, "Power");
        topBar.addView(powerButton);
        root.addView(topBar);

        // The app line shows only when there is something honest
        // to say (see refreshAppLine). The status line moved
        // inside the header pill in v2.2.0.
        appLineView = new TextView(this);
        appLineView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        appLineView.setTextColor(SECONDARY);
        appLineView.setMaxLines(1);
        appLineView.setEllipsize(TextUtils.TruncateAt.END);
        appLineView.setVisibility(View.GONE);
        root.addView(appLineView);

        // Mode row: Remote / Numbers / Type. Numbers swaps the
        // centre; Type opens the dialog (no inline section).
        // v2.1.5: three 48dp raised circular buttons, centered,
        // 16dp apart — no segmented pill. Selected is the gradient
        // disc with a white glyph; labels show only in
        // Recognition mode.
        LinearLayout modeRow = horizontal();
        LinearLayout.LayoutParams modeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        modeParams.topMargin = dp(remoteLayout.gapDp);
        modeRow.setLayoutParams(modeParams);
        modeRow.setGravity(Gravity.CENTER);
        modeDpadToggle = new ModeToggleView(ModeToggleView.ICON_DPAD, "Remote");
        modeDpadToggle.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        modeDpadToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setPadMode(PadMode.DPAD);
            }
        });
        attachLongPressLabel(modeDpadToggle, "Remote — D-pad");
        modeRow.addView(modeDpadToggle);
        modeNumpadToggle = new ModeToggleView(ModeToggleView.ICON_GRID, "Numbers");
        LinearLayout.LayoutParams numParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        numParams.leftMargin = dp(16);
        modeNumpadToggle.setLayoutParams(numParams);
        modeNumpadToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setPadMode(PadMode.NUMPAD);
            }
        });
        attachLongPressLabel(modeNumpadToggle, "Numbers — keypad");
        modeRow.addView(modeNumpadToggle);
        modeTypeToggle = new ModeToggleView(ModeToggleView.ICON_KEYBOARD, "Type");
        LinearLayout.LayoutParams typeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        typeParams.leftMargin = dp(16);
        modeTypeToggle.setLayoutParams(typeParams);
        modeTypeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                showTypeDialog();
            }
        });
        attachLongPressLabel(modeTypeToggle, "Type on TV");
        modeRow.addView(modeTypeToggle);
        root.addView(modeRow);

        // Centre: pad (or numbers) + flanking sound stacks.
        // v2.1.6: the centre is the responsive height from the
        // layout pass — the D-pad is the hero, so the surplus
        // lives here. The card has 4dp vertical padding and no
        // horizontal padding: the sound columns (48dp) + 8dp
        // gaps + the dish (216dp) fill the width exactly.
        // No floating HUD or bubbles any more — transient
        // status goes in the connection pill's second line.
        centreWrap = new FrameLayout(this);
        centreWrap.setBackground(depth(GLASS_FILL_SOFT, 28));
        centreWrap.setPadding(0, dp(LightGlassTheme.CENTRE_PADDING_DP),
                0, dp(LightGlassTheme.CENTRE_PADDING_DP));
        LinearLayout.LayoutParams centreParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(remoteLayout.centreDp));
        centreParams.topMargin = dp(remoteLayout.gapDp);
        centreWrap.setLayoutParams(centreParams);
        // v2.1.5: the centre is one row — channel circles left,
        // pad (or numbers) in the middle, volume circles right.
        // The edge sliders are gone; the circles step one key per
        // tap and repeat while held, through onSliderKeys.
        LinearLayout centreRow = horizontal();
        centreRow.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        centreRow.setGravity(Gravity.CENTER_VERTICAL);
        centreRow.addView(soundColumn("CH",
                new CircleButton(CircleButton.KIND_CH_UP, "Channel up"),
                new CircleButton(CircleButton.KIND_CH_DOWN, "Channel down")));
        LinearLayout padCol = vertical();
        padCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        dpadView = new DpadView();
        dpadView.setDishDiameterDp(remoteLayout.dishDp);
        dpadView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        padCol.addView(dpadView);
        numbersWrap = vertical();
        numbersWrap.setVisibility(View.GONE);
        // v2.1.7: four columns — rows 1-3 are three digits plus an
        // action key (Clear, keyboard, Enter); row 4 centres 0
        // between two invisible placeholders. The keyboard key
        // opens the type-on-TV dialog (same action as the mode-row
        // Type toggle). Width is 4 x numberButtonDp + 3 x 8dp gaps
        // (216dp at 48dp buttons — exactly the dish width).
        addNumberRow(numbersWrap, new Object[][]{
                {"1", RemoteMessages.KEY_1, "1"}, {"2", RemoteMessages.KEY_2, "2"},
                {"3", RemoteMessages.KEY_3, "3"}, {"\u232B", RemoteMessages.KEY_DEL, "Clear"}
        });
        addNumberRow(numbersWrap, new Object[][]{
                {"4", RemoteMessages.KEY_4, "4"}, {"5", RemoteMessages.KEY_5, "5"},
                {"6", RemoteMessages.KEY_6, "6"}, {"\u2328", KEYPAD_KEYBOARD, "Type on TV — keyboard"}
        });
        addNumberRow(numbersWrap, new Object[][]{
                {"7", RemoteMessages.KEY_7, "7"}, {"8", RemoteMessages.KEY_8, "8"},
                {"9", RemoteMessages.KEY_9, "9"}, {"\u23CE", RemoteMessages.KEY_ENTER, "Enter"}
        });
        addNumberRow(numbersWrap, new Object[][]{
                {"", -1, ""}, {"0", RemoteMessages.KEY_0, "0"}, {"", -1, ""}
        });
        // v2.1.10: hidden numeric input for fast typing on the
        // numbers keypad — 0dp, focusable; its TextWatcher sends
        // each typed digit to the TV (same sendKey path as the
        // tap buttons) and clears the field, so typing stays
        // fast. Added AFTER the digit rows so addNumberRow's
        // first-row margin logic (childCount == 0) is unchanged.
        // The tap buttons are untouched — this is an additional
        // fast-typing path, not a replacement.
        numpadEdit = new EditText(this);
        numpadEdit.setInputType(InputType.TYPE_CLASS_NUMBER);
        numpadEdit.setFocusable(true);
        numpadEdit.setFocusableInTouchMode(true);
        numpadEdit.setLayoutParams(new LinearLayout.LayoutParams(0, 0));
        numpadEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (s == null || s.length() == 0) {
                    return;
                }
                String typed = s.toString();
                for (int i = 0; i < typed.length(); i++) {
                    int keyCode = RemoteMessages.digitKeyCode(typed.charAt(i));
                    if (keyCode >= 0) {
                        client.sendKey(keyCode, String.valueOf(typed.charAt(i)));
                    }
                }
                // Clearing re-fires afterTextChanged with an empty
                // Editable, which returns early above — no loop.
                numpadEdit.setText("");
            }
        });
        numbersWrap.addView(numpadEdit);
        padCol.addView(numbersWrap);
        centreRow.addView(padCol);
        centreRow.addView(soundColumn("VOL",
                new CircleButton(CircleButton.KIND_VOL_UP, "Volume up"),
                new CircleButton(CircleButton.KIND_VOL_DOWN, "Volume down")));
        centreWrap.addView(centreRow);
        root.addView(centreWrap);

        // v2.1.6: playback row — previous / rewind /
        // play-pause / fast-forward / next / mute as 48dp raised
        // circular buttons with always-visible labels below
        // (12sp, Mute 11sp). The Now Playing card is gone; its
        // transport actions live here. Sends go through
        // sendPlaybackKey (dropped with a plain log line when
        // not connected, never leaked to the wrong TV).
        // Labels are short on purpose — "Previous" at 12sp does
        // not fit a 48dp wrap; the double-chevron glyphs carry
        // the direction.
        LinearLayout playbackRow = horizontal();
        LinearLayout.LayoutParams playbackParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        playbackParams.topMargin = dp(remoteLayout.gapDp);
        playbackRow.setLayoutParams(playbackParams);
        playbackRow.setGravity(Gravity.CENTER);
        PlaybackGlyphView prevButton = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_PREV, false, "Previous");
        prevButton.setCircular(true);
        prevButton.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        prevButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                sendPlaybackKey(RemoteMessages.KEY_MEDIA_PREVIOUS, "Previous");
            }
        });
        attachLongPressLabel(prevButton, "Previous");
        playbackRow.addView(labelledControlAlways(prevButton, "Prev",
                playbackParams(8), 48, 48, 12, 0));
        PlaybackGlyphView rewindButton = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_REWIND, false, "Rewind");
        rewindButton.setCircular(true);
        rewindButton.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        rewindButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                sendPlaybackKey(RemoteMessages.KEY_MEDIA_REWIND, "Rewind");
            }
        });
        attachLongPressLabel(rewindButton, "Rewind");
        playbackRow.addView(labelledControlAlways(rewindButton, "Rew",
                playbackParams(8), 48, 48, 12, 0));
        playPauseView = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_PLAYPAUSE, false, "Play or pause");
        playPauseView.setCircular(true);
        playPauseView.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        playPauseView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                sendPlaybackKey(RemoteMessages.KEY_MEDIA_PLAY_PAUSE, "Play-pause");
                playPauseIsPlaying = !playPauseIsPlaying;
                playPauseView.animateMorphTo(playPauseIsPlaying ? 1f : 0f);
            }
        });
        attachLongPressLabel(playPauseView, "Play or pause");
        playbackRow.addView(labelledControlAlways(playPauseView, "Play",
                playbackParams(8), 48, 48, 12, 0));
        PlaybackGlyphView ffButton = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_FAST_FORWARD, false, "Fast-forward");
        ffButton.setCircular(true);
        ffButton.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        ffButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                sendPlaybackKey(RemoteMessages.KEY_MEDIA_FAST_FORWARD, "Fast-forward");
            }
        });
        attachLongPressLabel(ffButton, "Fast-forward");
        playbackRow.addView(labelledControlAlways(ffButton, "Fwd",
                playbackParams(8), 48, 48, 12, 0));
        PlaybackGlyphView nextButton = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_NEXT, false, "Next");
        nextButton.setCircular(true);
        nextButton.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        nextButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                sendPlaybackKey(RemoteMessages.KEY_MEDIA_NEXT, "Next");
            }
        });
        attachLongPressLabel(nextButton, "Next");
        playbackRow.addView(labelledControlAlways(nextButton, "Next",
                playbackParams(8), 48, 48, 12, 0));
        muteView = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_MUTE, false, "Mute");
        muteView.setCircular(true);
        muteView.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
        muteView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                sendPlaybackKey(RemoteMessages.KEY_VOLUME_MUTE, "Mute");
                volumeState.toggleMute();
                refreshMuteButton();
            }
        });
        attachLongPressLabel(muteView, "Mute");
        playbackRow.addView(labelledControlAlways(muteView, "Mute",
                playbackParams(0), 48, 48, 11, 0));
        root.addView(playbackRow);

        // v2.1.5: nav row — Back / Home / Menu as 52dp raised
        // circular buttons, centered and equal (no "Home biggest").
        // Labels show only in Recognition mode. v2.1.6: 5dp
        // elevation (synthesis) and the layout gap between rows.
        LinearLayout navRow = horizontal();
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        navParams.topMargin = dp(remoteLayout.gapDp);
        navRow.setLayoutParams(navParams);
        navRow.setGravity(Gravity.CENTER);
        PlaybackGlyphView back = new PlaybackGlyphView(PlaybackGlyphView.KIND_BACK,
                false, "Back");
        back.setCircular(true);
        back.setBackground(glassDisc(26, LightGlassTheme.BUTTON_ELEVATION_DP));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                client.sendKey(RemoteMessages.KEY_BACK, "Back");
                clearImeWarningAfterBack();
            }
        });
        LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        attachLongPressLabel(back, "Back");
        navRow.addView(remoteControl(back, "Back", backParams, 52, 52));
        PlaybackGlyphView home = new PlaybackGlyphView(PlaybackGlyphView.KIND_HOME,
                false, "Home");
        home.setCircular(true);
        home.setBackground(glassDisc(26, LightGlassTheme.BUTTON_ELEVATION_DP));
        home.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                client.sendKey(RemoteMessages.KEY_HOME, "Home");
            }
        });
        LinearLayout.LayoutParams homeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        homeParams.leftMargin = dp(12);
        attachLongPressLabel(home, "Home");
        navRow.addView(remoteControl(home, "Home", homeParams, 52, 52));
        PlaybackGlyphView menu = new PlaybackGlyphView(PlaybackGlyphView.KIND_MENU,
                false, "Menu");
        menu.setCircular(true);
        menu.setBackground(glassDisc(26, LightGlassTheme.BUTTON_ELEVATION_DP));
        menu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                client.sendKey(RemoteMessages.KEY_MENU, "Menu");
            }
        });
        LinearLayout.LayoutParams menuParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        menuParams.leftMargin = dp(12);
        attachLongPressLabel(menu, "Menu");
        navRow.addView(remoteControl(menu, "Menu", menuParams, 52, 52));
        root.addView(navRow);

        // v2.1.6: the five app-shortcut tiles on the Remote page
        // (they stay in Settings too). Always shown — the row
        // is part of the 640dp budget, so there is no 680dp
        // drop rule any more. 48dp tiles with always-visible
        // 11sp labels in 60dp wraps, so "SmartTube" is never
        // truncated to "Smar" again. Long-press opens the
        // Settings editor for that tile.
        remoteShortcutsRow = horizontal();
        remoteShortcutsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams scParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scParams.topMargin = dp(remoteLayout.gapDp);
        remoteShortcutsRow.setLayoutParams(scParams);
        for (final ShortcutSlots.Slot slot : ShortcutSlots.tiles()) {
            final GlyphView tile = new GlyphView(slot);
            tile.setCircular(true);
            tile.setBackground(glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pressFeedback(v);
                    onShortcutTileClicked(slot);
                }
            });
            tile.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    showChannelHud(slot.name + " — opens its Settings editor.");
                    showPage(NavState.PAGE_SETTINGS);
                    return true;
                }
            });
            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tileParams.rightMargin = dp(6);
            remoteShortcutsRow.addView(labelledControlAlways(tile, slot.name,
                    tileParams, 48, 48, 11,
                    LightGlassTheme.SHORTCUT_LABEL_WIDTH_DP));
        }
        // No trailing gap on the last tile.
        View lastRemoteShortcut = remoteShortcutsRow.getChildAt(
                remoteShortcutsRow.getChildCount() - 1);
        if (lastRemoteShortcut != null) {
            LinearLayout.LayoutParams lastParams =
                    (LinearLayout.LayoutParams) lastRemoteShortcut.getLayoutParams();
            lastParams.rightMargin = 0;
            lastRemoteShortcut.setLayoutParams(lastParams);
        }
        root.addView(remoteShortcutsRow);

        refreshStatusCard();
        refreshMuteButton();
        setPadMode(PadMode.DPAD);
        return root;
    }

    /** Mode switcher: a raised 3D circular button (48dp) with a
     * gradient icon — idle is the white-glass disc, selected is
     * the blue-to-violet gradient disc with a white glyph. The
     * text label under the circle is shown only in Recognition
     * mode (Settings toggle); icon-only by default. */
    private final class ModeToggleView extends LinearLayout {
        static final int ICON_DPAD = 0;
        static final int ICON_GRID = 1;
        static final int ICON_KEYBOARD = 2;

        private final ModeIconView iconView;
        private final TextView labelView;
        private boolean selected;

        ModeToggleView(int iconKind, String labelText) {
            super(MainActivity.this);
            setOrientation(LinearLayout.VERTICAL);
            setGravity(Gravity.CENTER);
            setClickable(true);
            setFocusable(true);
            iconView = new ModeIconView(iconKind);
            iconView.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
            // The disc dips when the toggle is pressed.
            iconView.setDuplicateParentStateEnabled(true);
            addView(iconView);
            labelView = new TextView(MainActivity.this);
            labelView.setText(labelText);
            labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            labelView.setTextColor(TEXT);
            labelView.setGravity(Gravity.CENTER);
            labelView.setVisibility(recognitionMode ? View.VISIBLE : View.GONE);
            recognitionLabels.add(labelView);
            addView(labelView);
            setContentDescription(labelText);
            setSelectedState(false);
        }

        void setSelectedState(boolean value) {
            selected = value;
            iconView.setBackground(value
                    ? gradientDisc(24, DepthDrawable.STATE_SELECTED,
                            LightGlassTheme.BUTTON_ELEVATION_DP)
                    : glassDisc(24, LightGlassTheme.BUTTON_ELEVATION_DP));
            labelView.setTextColor(value ? TEXT : SECONDARY);
            labelView.setTypeface(value ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            iconView.setToggleSelected(value);
        }
    }

    /** Small mode icon: diamond, 3x3 dots, or keyboard — drawn
     * with the same dp(3) stroke as the tiles, and a subtle
     * vertical gradient (not a flat colour) so the glyph itself
     * carries depth: white-to-pale when selected, dark-to-darker
     * idle. The glyph is a fixed 28dp inside the 48dp disc. */
    private final class ModeIconView extends View {
        private final int kind;
        private boolean selected;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ModeIconView(int kind) {
            super(MainActivity.this);
            this.kind = kind;
        }

        void setToggleSelected(boolean value) {
            selected = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float s = dp(28);
            paint.setShader(new LinearGradient(0, cy - s / 2f, 0, cy + s / 2f,
                    selected ? 0xFFFFFFFF : 0xFF2A3A52,
                    selected ? 0xFFDCE6FF : TEXT, Shader.TileMode.CLAMP));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if (kind == ModeToggleView.ICON_DPAD) {
                Path diamond = new Path();
                diamond.moveTo(cx, cy - s * 0.42f);
                diamond.lineTo(cx + s * 0.42f, cy);
                diamond.lineTo(cx, cy + s * 0.42f);
                diamond.lineTo(cx - s * 0.42f, cy);
                diamond.close();
                canvas.drawPath(diamond, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, s * 0.10f, paint);
            } else if (kind == ModeToggleView.ICON_GRID) {
                paint.setStyle(Paint.Style.FILL);
                float step = s * 0.30f;
                float r = s * 0.08f;
                for (int row = -1; row <= 1; row++) {
                    for (int col = -1; col <= 1; col++) {
                        canvas.drawCircle(cx + col * step, cy + row * step, r, paint);
                    }
                }
            } else { // Keyboard: outline + two rows of key dots.
                canvas.drawRoundRect(new RectF(cx - s * 0.44f, cy - s * 0.32f,
                        cx + s * 0.44f, cy + s * 0.32f), dp(5), dp(5), paint);
                paint.setStyle(Paint.Style.FILL);
                float r = s * 0.06f;
                for (int row = -1; row <= 1; row += 2) {
                    for (int col = -2; col <= 2; col++) {
                        canvas.drawCircle(cx + col * s * 0.16f, cy + row * s * 0.14f, r, paint);
                    }
                }
            }
            paint.setShader(null);
        }
    }

    /** Decodes a supplied Material Symbol PNG once and caches it
     * (control glyphs: back/home/menu/gear/skip). Returns null
     * when the resource is missing — callers fall back to their
     * drawn glyph, never a crash. */
    private Bitmap controlBitmap(String drawableName) {
        Bitmap cached = controlBitmaps.get(drawableName);
        if (cached != null) {
            return cached;
        }
        try {
            int resId = getResources().getIdentifier(drawableName, "drawable", getPackageName());
            if (resId != 0) {
                Bitmap bitmap = BitmapFactory.decodeResource(getResources(), resId);
                if (bitmap != null) {
                    controlBitmaps.put(drawableName, bitmap);
                    return bitmap;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** Glyph-only control (playback row, Home/Back/Menu, gear).
     * Bold glyphs, one consistent stroke weight; play/pause
     * and mute morph between states with a 150ms cross-fade.
     * v2.1.5: circular mode — the view draws only the glyph and
     * the caller supplies a raised 3D disc background (DepthDrawable,
     * radius half the size), so the button reads as a raised circle
     * with shadow + top sheen. The glyph itself carries depth too:
     * a subtle vertical gradient (dark-to-darker idle, white-to-pale
     * on an accent disc) instead of a flat colour. */
    private final class PlaybackGlyphView extends View {
        static final int KIND_PREV = 0;
        static final int KIND_PLAYPAUSE = 1;
        static final int KIND_NEXT = 2;
        static final int KIND_MUTE = 3;
        static final int KIND_BACK = 4;
        static final int KIND_HOME = 5;
        static final int KIND_MENU = 6;
        static final int KIND_GEAR = 7;
        static final int KIND_POWER = 8;
        static final int KIND_SEND = 9;
        /** v2.1.6: the playback row's rewind / fast-forward
         * circles — double chevrons, drawn in code. */
        static final int KIND_REWIND = 10;
        static final int KIND_FAST_FORWARD = 11;

        private final int kind;
        private final boolean emphasized;
        private boolean circular;
        private boolean muted;
        private float morph;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap tintedIcon;
        private int tintedForWhite = -1;

        /** Circular mode: no drawn background (the caller sets a
         * DepthDrawable disc) and no pressed overlay (the disc
         * dips itself). Default is the old rectangular tile. */
        void setCircular(boolean value) {
            circular = value;
            invalidate();
        }

        /** Mute-on state (KIND_MUTE only): the caller swaps the
         * background to the rose disc; the glyph turns white. */
        void setMuted(boolean value) {
            if (muted != value) {
                muted = value;
                tintedForWhite = -1;
                invalidate();
            }
        }

        PlaybackGlyphView(int kind, boolean emphasized, String description) {
            super(MainActivity.this);
            this.kind = kind;
            this.emphasized = emphasized;
            setContentDescription(description);
            setClickable(true);
            setFocusable(true);
            // Static control glyphs use the supplied Material
            // Symbols PNGs (S6/S12); play/pause and mute keep
            // their drawn morph animations (functional, generic).
            String drawableName = null;
            if (kind == KIND_PREV) {
                drawableName = "ctrl_skip_previous";
            } else if (kind == KIND_NEXT) {
                drawableName = "ctrl_skip_next";
            } else if (kind == KIND_BACK) {
                drawableName = "ctrl_arrow_back";
            } else if (kind == KIND_HOME) {
                drawableName = "ctrl_home";
            } else if (kind == KIND_MENU) {
                drawableName = "ctrl_menu";
            } else if (kind == KIND_GEAR) {
                drawableName = "ctrl_settings";
            }
            controlIcon = drawableName == null ? null : controlBitmap(drawableName);
        }

        private Bitmap controlIcon;

        /** v2.1.5: the Material Symbol PNG tinted with a subtle
         * vertical gradient (dark-to-darker idle, white-to-pale on
         * an accent disc) instead of a flat colour, so the glyph
         * itself carries depth. The gradient is painted first and
         * the white symbol masks it (DST_IN); the result is cached
         * per colour scheme. */
        private Bitmap gradientTintedIcon(boolean white) {
            if (controlIcon == null) {
                return null;
            }
            int key = white ? 1 : 0;
            if (tintedIcon != null && tintedForWhite == key) {
                return tintedIcon;
            }
            Bitmap out = Bitmap.createBitmap(controlIcon.getWidth(),
                    controlIcon.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
            g.setShader(new LinearGradient(0, 0, 0, out.getHeight(),
                    white ? 0xFFFFFFFF : 0xFF2A3A52,
                    white ? 0xFFDCE6FF : TEXT, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, out.getWidth(), out.getHeight(), g);
            Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
            mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            c.drawBitmap(controlIcon, 0, 0, mask);
            tintedIcon = out;
            tintedForWhite = key;
            return out;
        }

        void animateMorphTo(float target) {
            if (reducedMotion()) {
                morph = target;
                invalidate();
                return;
            }
            ValueAnimator animator = ValueAnimator.ofFloat(morph, target);
            animator.setDuration(150);
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    morph = (Float) animation.getAnimatedValue();
                    invalidate();
                }
            });
            animator.start();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            // v2.1.5: circular mode draws no background — the
            // caller's DepthDrawable disc is the surface (shadow +
            // sheen + pressed dip). Rectangular mode keeps the old
            // drawn tile.
            if (!circular) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(emphasized ? PRIMARY_CONTAINER : GLASS_FILL);
                canvas.drawRoundRect(new RectF(0, 0, w, h), dp(16), dp(16), paint);
                if (!emphasized) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(1));
                    paint.setColor(GLASS_STROKE);
                    canvas.drawRoundRect(new RectF(dp(1), dp(1), w - dp(1), h - dp(1)),
                            dp(16), dp(16), paint);
                }
            }
            float cx = w / 2f;
            float cy = h / 2f;
            float s = Math.min(w, h);
            float u = s / 2f;
            // Glyph depth: a subtle vertical gradient, not a flat
            // colour — white-to-pale on an accent disc (emphasized
            // or muted), dark-to-darker on white glass.
            boolean onAccent = emphasized || muted;
            paint.setShader(new LinearGradient(0, cy - u * 0.5f, 0, cy + u * 0.5f,
                    onAccent ? 0xFFFFFFFF : 0xFF2A3A52,
                    onAccent ? 0xFFDCE6FF : TEXT, Shader.TileMode.CLAMP));
            paint.setStrokeWidth(dp(3));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            if (controlIcon != null) {
                // Static Material Symbol glyph, gradient-tinted.
                float size = s * 0.58f;
                RectF dst = new RectF(cx - size / 2f, cy - size / 2f,
                        cx + size / 2f, cy + size / 2f);
                Bitmap icon = gradientTintedIcon(onAccent);
                Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                if (isPressed()) {
                    drawPaint.setAlpha(160);
                }
                canvas.drawBitmap(icon, null, dst, drawPaint);
                paint.setShader(null);
                return;
            }
            switch (kind) {
                case KIND_PREV: {
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawRect(cx - u * 0.52f, cy - u * 0.30f,
                            cx - u * 0.34f, cy + u * 0.30f, paint);
                    Path tri = new Path();
                    tri.moveTo(cx + u * 0.50f, cy - u * 0.30f);
                    tri.lineTo(cx + u * 0.50f, cy + u * 0.30f);
                    tri.lineTo(cx - u * 0.24f, cy);
                    tri.close();
                    canvas.drawPath(tri, paint);
                    break;
                }
                case KIND_NEXT: {
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawRect(cx + u * 0.34f, cy - u * 0.30f,
                            cx + u * 0.52f, cy + u * 0.30f, paint);
                    Path tri = new Path();
                    tri.moveTo(cx - u * 0.50f, cy - u * 0.30f);
                    tri.lineTo(cx - u * 0.50f, cy + u * 0.30f);
                    tri.lineTo(cx + u * 0.24f, cy);
                    tri.close();
                    canvas.drawPath(tri, paint);
                    break;
                }
                case KIND_REWIND: {
                    // Double chevron pointing left.
                    paint.setStyle(Paint.Style.STROKE);
                    Path p = new Path();
                    p.moveTo(cx + u * 0.10f, cy - u * 0.32f);
                    p.lineTo(cx - u * 0.22f, cy);
                    p.lineTo(cx + u * 0.10f, cy + u * 0.32f);
                    canvas.drawPath(p, paint);
                    p = new Path();
                    p.moveTo(cx + u * 0.44f, cy - u * 0.32f);
                    p.lineTo(cx + u * 0.12f, cy);
                    p.lineTo(cx + u * 0.44f, cy + u * 0.32f);
                    canvas.drawPath(p, paint);
                    break;
                }
                case KIND_FAST_FORWARD: {
                    // Double chevron pointing right.
                    paint.setStyle(Paint.Style.STROKE);
                    Path p = new Path();
                    p.moveTo(cx - u * 0.10f, cy - u * 0.32f);
                    p.lineTo(cx + u * 0.22f, cy);
                    p.lineTo(cx - u * 0.10f, cy + u * 0.32f);
                    canvas.drawPath(p, paint);
                    p = new Path();
                    p.moveTo(cx - u * 0.44f, cy - u * 0.32f);
                    p.lineTo(cx - u * 0.12f, cy);
                    p.lineTo(cx - u * 0.44f, cy + u * 0.32f);
                    canvas.drawPath(p, paint);
                    break;
                }
                case KIND_PLAYPAUSE: {
                    paint.setStyle(Paint.Style.FILL);
                    int playAlpha = (int) ((1f - morph) * 255);
                    int pauseAlpha = (int) (morph * 255);
                    paint.setAlpha(playAlpha);
                    Path tri = new Path();
                    tri.moveTo(cx - u * 0.22f, cy - u * 0.32f);
                    tri.lineTo(cx - u * 0.22f, cy + u * 0.32f);
                    tri.lineTo(cx + u * 0.34f, cy);
                    tri.close();
                    canvas.drawPath(tri, paint);
                    paint.setAlpha(pauseAlpha);
                    canvas.drawRect(cx - u * 0.30f, cy - u * 0.32f,
                            cx - u * 0.06f, cy + u * 0.32f, paint);
                    canvas.drawRect(cx + u * 0.06f, cy - u * 0.32f,
                            cx + u * 0.30f, cy + u * 0.32f, paint);
                    paint.setAlpha(255);
                    break;
                }
                case KIND_MUTE: {
                    paint.setStyle(Paint.Style.FILL);
                    Path speaker = new Path();
                    speaker.moveTo(cx - u * 0.55f, cy - u * 0.14f);
                    speaker.lineTo(cx - u * 0.30f, cy - u * 0.14f);
                    speaker.lineTo(cx - u * 0.02f, cy - u * 0.40f);
                    speaker.lineTo(cx - u * 0.02f, cy + u * 0.40f);
                    speaker.lineTo(cx - u * 0.30f, cy + u * 0.14f);
                    speaker.lineTo(cx - u * 0.55f, cy + u * 0.14f);
                    speaker.close();
                    canvas.drawPath(speaker, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setAlpha((int) ((1f - morph) * 255));
                    canvas.drawArc(new RectF(cx - u * 0.05f, cy - u * 0.30f,
                            cx + u * 0.45f, cy + u * 0.30f), -45, 90, false, paint);
                    canvas.drawArc(new RectF(cx - u * 0.05f, cy - u * 0.48f,
                            cx + u * 0.63f, cy + u * 0.48f), -45, 90, false, paint);
                    paint.setAlpha((int) (morph * 255));
                    canvas.drawLine(cx + u * 0.12f, cy - u * 0.30f,
                            cx + u * 0.50f, cy + u * 0.30f, paint);
                    canvas.drawLine(cx + u * 0.50f, cy - u * 0.30f,
                            cx + u * 0.12f, cy + u * 0.30f, paint);
                    paint.setAlpha(255);
                    break;
                }
                case KIND_BACK: {
                    paint.setStyle(Paint.Style.STROKE);
                    Path p = new Path();
                    p.moveTo(cx + u * 0.30f, cy - u * 0.34f);
                    p.lineTo(cx - u * 0.18f, cy);
                    p.lineTo(cx + u * 0.30f, cy + u * 0.34f);
                    canvas.drawPath(p, paint);
                    canvas.drawLine(cx - u * 0.18f, cy, cx + u * 0.42f, cy, paint);
                    break;
                }
                case KIND_HOME: {
                    paint.setStyle(Paint.Style.STROKE);
                    Path roof = new Path();
                    roof.moveTo(cx - u * 0.52f, cy + u * 0.02f);
                    roof.lineTo(cx, cy - u * 0.44f);
                    roof.lineTo(cx + u * 0.52f, cy + u * 0.02f);
                    canvas.drawPath(roof, paint);
                    canvas.drawRect(cx - u * 0.34f, cy - u * 0.02f,
                            cx + u * 0.34f, cy + u * 0.42f, paint);
                    break;
                }
                case KIND_MENU: {
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawLine(cx - u * 0.40f, cy - u * 0.28f,
                            cx + u * 0.40f, cy - u * 0.28f, paint);
                    canvas.drawLine(cx - u * 0.40f, cy, cx + u * 0.40f, cy, paint);
                    canvas.drawLine(cx - u * 0.40f, cy + u * 0.28f,
                            cx + u * 0.40f, cy + u * 0.28f, paint);
                    break;
                }
                case KIND_POWER: {
                    // Power symbol, drawn in code (no PNG exists):
                    // a circle arc open at the top + a vertical line.
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawArc(new RectF(cx - u * 0.38f, cy - u * 0.34f,
                            cx + u * 0.38f, cy + u * 0.42f), -60, 300, false, paint);
                    canvas.drawLine(cx, cy - u * 0.52f, cx, cy - u * 0.08f, paint);
                    break;
                }
                case KIND_SEND: {
                    // Paper plane, drawn in code: a folded triangle.
                    paint.setStyle(Paint.Style.FILL);
                    Path plane = new Path();
                    plane.moveTo(cx - u * 0.42f, cy - u * 0.05f);
                    plane.lineTo(cx + u * 0.50f, cy - u * 0.42f);
                    plane.lineTo(cx + u * 0.05f, cy + u * 0.10f);
                    plane.lineTo(cx - u * 0.08f, cy + u * 0.48f);
                    plane.close();
                    canvas.drawPath(plane, paint);
                    break;
                }
                default: { // KIND_GEAR: circle + spokes.
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx, cy, u * 0.30f, paint);
                    for (int i = 0; i < 8; i++) {
                        double angle = i * Math.PI / 4.0;
                        float x1 = cx + (float) Math.cos(angle) * u * 0.38f;
                        float y1 = cy + (float) Math.sin(angle) * u * 0.38f;
                        float x2 = cx + (float) Math.cos(angle) * u * 0.54f;
                        float y2 = cy + (float) Math.sin(angle) * u * 0.54f;
                        canvas.drawLine(x1, y1, x2, y2, paint);
                    }
                    break;
                }
            }
            // The gradient shader must not leak into the pressed
            // overlay below. Circular buttons skip the overlay —
            // their DepthDrawable disc dips itself on press.
            paint.setShader(null);
            if (isPressed() && !circular) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x22FFFFFF);
                canvas.drawRoundRect(new RectF(0, 0, w, h), dp(16), dp(16), paint);
            }
        }
    }

    /** Open-player action, honouring the OwnTV launch-off default. */
    private void onOpenPlayerClicked() {
        if (CertStore.PLAYER_OWNTV.equals(certStore.player())
                && !certStore.owntvLaunchEnabled()) {
            appendLog("OwnTV launch is off — open OwnTV by hand on the TV first. "
                    + "Its bare-package launch value reset the connection on 30 Oct 2026. "
                    + "Turn its launch on in Settings only with a value that works on your TV.");
            return;
        }
        String link = CertStore.PLAYER_OWNTV.equals(certStore.player())
                ? certStore.owntvLaunchValue() : certStore.appLink();
        warnIfImeFieldOpen("Then try opening the player again.");
        setOpenedApp(certStore.playerDisplayName());
        client.sendAppLink(link);
    }

    /** One shortcut tile tap: sends its editable link value, or says
     * plainly why nothing was sent. Launch values are links; a bare
     * package name typed into the link field is sent as-is (the
     * user's explicit choice) and the client logs the risk. */
    private void onShortcutTileClicked(ShortcutSlots.Slot slot) {
        if (ShortcutSlots.OWNTV.equals(slot.id) && !certStore.owntvLaunchEnabled()) {
            appendLog("OwnTV launch is off — open OwnTV by hand on the TV first. "
                    + "See Settings → OwnTV launch.");
            return;
        }
        String link;
        if (ShortcutSlots.OWNTV.equals(slot.id)) {
            link = certStore.owntvLaunchValue();
        } else {
            link = certStore.shortcutLink(slot.id, slot.defaultLink);
        }
        if (link == null || link.trim().isEmpty()) {
            if (ShortcutSlots.COCOFLIX.equals(slot.id)) {
                appendLog("CocoFlix shortcut is empty — fill in its launch link in Settings. "
                        + "Read the exact package on the stick: Settings → Apps → CocoFlix. "
                        + "No package value is guessed for it.");
            } else {
                appendLog(slot.name + ": no launch link is set in Settings — nothing was sent.");
            }
            return;
        }
        warnIfImeFieldOpen("Then try the tile again.");
        setOpenedApp(slot.name);
        // S5: per-tile launch logging — the exact value sent, the
        // slot's verification status, and the honest caveat that a
        // successful send is not launch confirmation. The value
        // itself is unchanged from v1.5.1.
        appendLog("Tile tap: " + slot.name + " — sending app-link \"" + link.trim() + "\" ("
                + (slot.homeVerified ? "home-verified as opening on this TV"
                        : "NOT verified on this TV")
                + "). Watch what actually opens on the TV; a successful send "
                + "is not launch confirmation.");
        client.sendAppLink(link.trim());
    }

    /** v2.1.7: sentinel key code for the keyboard key in the numbers
     * keypad — not a TV key. A key carrying this code opens the
     * type-on-TV dialog instead of sending a key. Any other
     * negative code is still an invisible placeholder. */
    private static final int KEYPAD_KEYBOARD = -2;

    /** v2.1.7: one numbers-keypad row — up to four 48dp raised circular
     * buttons, 8dp gaps, centered. Rows 1–3 hold three digits plus an
     * action key (Clear, keyboard, Enter); row 4 centres 0 between two
     * invisible placeholders. Four rows fill the 216dp centre exactly
     * (4 x 48 + 3 x 8), so switching between D-pad and numbers never
     * moves the rows below. Pressed = gradient disc + white glyph
     * (swapped on touch-down, restored on lift); digits send once per
     * tap (no key here repeats). The keyboard key opens the type-on-TV
     * dialog — no drawn QWERTY; typing uses the dialog's text field +
     * the system keyboard, exactly as the mode-row Type toggle does. */
    private void addNumberRow(LinearLayout root, Object[][] keys) {
        LinearLayout row = horizontal();
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(numberButtonDp));
        if (root.getChildCount() > 0) {
            rowParams.topMargin = dp(LightGlassTheme.NUMBER_GAP_DP);
        }
        row.setLayoutParams(rowParams);
        for (final Object[] key : keys) {
            final Button button = new Button(this);
            button.setText((String) key[0]);
            button.setAllCaps(false);
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
            button.setTypeface(Typeface.DEFAULT_BOLD);
            button.setTextColor(TEXT);
            button.setBackground(glassDisc(numberButtonDp / 2,
                    LightGlassTheme.BUTTON_ELEVATION_DP));
            button.setMinHeight(0);
            button.setMinimumHeight(0);
            button.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(numberButtonDp), dp(numberButtonDp));
            params.rightMargin = dp(LightGlassTheme.NUMBER_GAP_DP);
            button.setLayoutParams(params);
            final int keyCode = (key[1] instanceof Integer) ? ((Integer) key[1]).intValue() : -1;
            final String label = (String) key[2];
            button.setContentDescription(label);
            if (keyCode == KEYPAD_KEYBOARD) {
                // Keyboard key: same HD 3D press feedback as the
                // digits, but opens the type-on-TV dialog instead
                // of sending a TV key.
                applyNumberPressFeedback(button);
                button.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        showTypeDialog();
                    }
                });
                attachLongPressLabel(button, "Type on TV — keyboard");
            } else if (keyCode < 0) {
                button.setEnabled(false);
                button.setVisibility(View.INVISIBLE);
            } else {
                applyNumberPressFeedback(button);
                button.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        client.sendKey(keyCode, label);
                    }
                });
            }
            row.addView(button);
        }
        // No trailing gap on the last button.
        View last = row.getChildAt(row.getChildCount() - 1);
        if (last != null) {
            LinearLayout.LayoutParams lastParams =
                    (LinearLayout.LayoutParams) last.getLayoutParams();
            lastParams.rightMargin = 0;
            last.setLayoutParams(lastParams);
        }
        root.addView(row);
    }

    /** v2.1.7: the HD 3D press feedback shared by every visible
     * keypad key — digits and the keyboard key alike. Touch-down
     * swaps in the gradient disc + white glyph (the dip); lift
     * restores the glass disc + navy glyph. */
    private void applyNumberPressFeedback(final Button button) {
        button.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    button.setBackground(gradientDisc(
                            numberButtonDp / 2,
                            DepthDrawable.STATE_SELECTED,
                            LightGlassTheme.BUTTON_ELEVATION_DP));
                    button.setTextColor(Color.WHITE);
                } else if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    button.setBackground(glassDisc(numberButtonDp / 2,
                            LightGlassTheme.BUTTON_ELEVATION_DP));
                    button.setTextColor(TEXT);
                }
                return false;
            }
        });
    }

    /** v2.1.6: a vertical sound stack — the CH / VOL caption
     * (11sp semibold deep navy) above the up/down pair of
     * 48dp circles, centered in the centre card. The caption
     * names the stack; the "+" / "−" inside the channel
     * circles (and the speaker +/− in the volume circles)
     * name the direction. */
    private LinearLayout soundColumn(String caption, View up, View down) {
        LinearLayout col = vertical();
        col.setLayoutParams(new LinearLayout.LayoutParams(
                dp(LightGlassTheme.SOUND_DP), ViewGroup.LayoutParams.MATCH_PARENT));
        col.setGravity(Gravity.CENTER);
        TextView captionView = new TextView(this);
        captionView.setText(caption);
        captionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        captionView.setTypeface(Typeface.DEFAULT_BOLD);
        captionView.setTextColor(LightGlassTheme.LABEL_NAVY);
        captionView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        captionParams.bottomMargin = dp(4);
        captionView.setLayoutParams(captionParams);
        col.addView(captionView);
        up.setLayoutParams(new LinearLayout.LayoutParams(
                dp(LightGlassTheme.SOUND_DP), dp(LightGlassTheme.SOUND_DP)));
        col.addView(up);
        LinearLayout.LayoutParams downParams = new LinearLayout.LayoutParams(
                dp(LightGlassTheme.SOUND_DP), dp(LightGlassTheme.SOUND_DP));
        downParams.topMargin = dp(8);
        down.setLayoutParams(downParams);
        col.addView(down);
        return col;
    }

    // ------------------------------------------------------------------
    // Channels screen (v2.1.0)
    // ------------------------------------------------------------------

    /** Decides the gated Back-first experiment (S1) for one tap:
     * one Back only for a fresh, unconsumed TiviMate report in the
     * current session, with the toggle on. The report is consumed
     * here, at decision time, so no later tap can re-fire it. */
    private boolean decideBackFirst() {
        backGate.setEnabled(certStore.backFirstEnabled());
        if (!backGate.shouldSendBack()) {
            return false;
        }
        long gen = backGate.reportGeneration();
        backGate.consume();
        appendLog("Back-first (gated experiment): fresh TiviMate text-field report "
                + "(report gen " + gen + ") — ONE Back will go before the digits. "
                + "Home test decides whether Back leaves All Channels.");
        return true;
    }

    /** Sends a channel sequence now, or — for a paired-but-
     * disconnected tap (S9) — tries ONE auto-connect and queues
     * the request behind it, explaining in plain words instead of
     * refusing outright. */
    private void sendChannelRequest(String name, String appLink, String digits,
                                    int submitKey, boolean skipLaunch) {
        boolean backFirst = decideBackFirst();
        long imeGen = backGate.reportGeneration();
        if (connected && keysReady) {
            sendChannelNow(name, appLink, digits, submitKey, skipLaunch, backFirst, imeGen);
            return;
        }
        if (certStore.isPaired() && !certStore.lastIp().isEmpty()
                && !connecting && !reconnectLoopActive && !pairingInProgress) {
            pendingChannelName = name;
            pendingChannelAppLink = appLink;
            pendingChannelDigits = digits;
            pendingChannelSubmitKey = submitKey;
            pendingChannelSkipLaunch = skipLaunch;
            pendingChannelBackFirst = backFirst;
            pendingChannelImeGen = imeGen;
            pendingChannelQueued = true;
            appendLog("Not connected — connecting once for \"" + name
                    + "\" (paired, no re-pairing). If it connects, the channel "
                    + "goes then; if not, check the phone is on the same Wi-Fi "
                    + "as the TV (VPN off) and tap the channel again.");
            if (channelHeaderView != null) {
                channelHeaderView.setText("Not connected — connecting once for " + name + "…");
            }
            client.connectCommand(certStore.lastIp(), certStore.commandPort(),
                    certStore.pinnedFingerprint());
            refreshStatusCard();
            return;
        }
        appendLog("Not connected — \"" + name + "\" was not sent. "
                + (certStore.isPaired()
                        ? "Tap the dot to connect, then tap the channel again."
                        : "Pair with the TV first (Settings)."));
        if (channelHeaderView != null) {
            channelHeaderView.setText("Not connected — \"" + name + "\" was not sent. "
                    + (certStore.isPaired() ? "Tap the dot to connect first." : "Pair first."));
        }
    }

    private void sendChannelNow(String name, String appLink, String digits,
                                int submitKey, boolean skipLaunch,
                                boolean backFirst, long imeGen) {
        pendingSequenceName = name;
        client.sendChannelSequence(appLink, digits,
                currentLaunchDelayMs, currentDigitGapMs,
                submitKey, skipLaunch, backFirst, imeGen);
    }

    /** Sends a channel request queued behind one auto-connect
     * attempt, now that the session is live (S9). */
    private void dispatchQueuedChannel() {
        if (!pendingChannelQueued) {
            return;
        }
        pendingChannelQueued = false;
        appendLog("Connected — sending the queued channel \"" + pendingChannelName + "\".");
        sendChannelNow(pendingChannelName, pendingChannelAppLink, pendingChannelDigits,
                pendingChannelSubmitKey, pendingChannelSkipLaunch,
                pendingChannelBackFirst, pendingChannelImeGen);
    }

    /** Highlights only the tapped row (S2). Rows are never rebuilt
     * for a tap, so logos and loaded drawables stay intact. */
    /** v2.0.8: the selected channel is unmistakable — the old
     * row is un-highlighted (border + checkmark removed) and
     * the new one gets both. setChannelRowSelected reads the
     * checkmark off the row's RowHolder tag. */
    private void updateChannelSelection(View row, Channel channel) {
        if (selectedChannelRow != null && selectedChannelRow != row) {
            setChannelRowSelected(selectedChannelRow, false);
        }
        selectedChannelRow = row;
        selectedChannelKey = channel.overrideKey();
        if (row != null) {
            setChannelRowSelected(row, true);
        }
    }


    /** v2.1.1: the channels screen — one short header line and
     * the list filling the ENTIRE rest of the screen. v2.1.0
     * kept a title, a Now-on card, a result line, a search box,
     * a list-switcher line and a bottom note above the list
     * (~330dp of chrome) — and, worse, the screen was laid out
     * BELOW the still-visible Remote page in the content
     * LinearLayout, so it never showed at all (8 Nov 2026,
     * 2.1.0 installed and tested: "whole screen covered with
     * other things"). The list switcher moved to Settings
     * ("Channel list", Playback & Shortcuts); search went with
     * it (the curated list is 65 rows). The header line doubles
     * as the result line: "Switching to…"/"Switched to…"/
     * "Last tapped:…" replace the "Now on" text until the
     * screen is reopened. Fixed chrome is ~92dp (12 top + ~48
     * header + 8 margin + 24 bottom), so on his phone (~876dp)
     * the list gets ~784dp — about ten 72dp rows without
     * scrolling. */
    private void buildChannelsScreen(LinearLayout content) {
        channelsScreen = vertical();
        channelsScreen.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        channelsScreen.setPadding(dp(16), dp(12), dp(16), dp(24));
        channelsScreen.setVisibility(View.GONE);
        content.addView(channelsScreen);

        // One short header line: "Channels — Now on: <name>".
        // The Back button shares the line (no extra height).
        LinearLayout headerRow = horizontal();
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        channelHeaderView = new TextView(this);
        channelHeaderView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        channelHeaderView.setTypeface(Typeface.DEFAULT_BOLD);
        channelHeaderView.setTextColor(TEXT);
        channelHeaderView.setMaxLines(1);
        channelHeaderView.setEllipsize(TextUtils.TruncateAt.END);
        channelHeaderView.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        headerRow.addView(channelHeaderView);
        // v2.1.5: 48dp gear — player, list source and numbering
        // tools live behind it in a labelled sheet.
        PlaybackGlyphView configButton = new PlaybackGlyphView(
                PlaybackGlyphView.KIND_GEAR, false, "Channels settings");
        configButton.setCircular(true);
        configButton.setBackground(glassDisc(24));
        LinearLayout.LayoutParams configParams = new LinearLayout.LayoutParams(
                dp(48), dp(48));
        configParams.rightMargin = dp(8);
        configButton.setLayoutParams(configParams);
        configButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                showChannelsConfigSheet();
            }
        });
        attachLongPressLabel(configButton,
                "Channels settings — player, list, numbers");
        headerRow.addView(configButton);
        Button backButton = makeButton("Back", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                showChannelsScreen(false);
            }
        });
        headerRow.addView(backButton);
        channelsScreen.addView(headerRow);

        // v2.1.5: search field (48dp) — filters by name as he
        // types. The query is lowercased to match ChannelFilters.matches.
        channelSearchEdit = makeEdit("Search channels…", InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchParams.topMargin = dp(8);
        channelSearchEdit.setLayoutParams(searchParams);
        channelSearchEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s.toString().toLowerCase();
                rebuildChannelList();
            }
        });
        channelsScreen.addView(channelSearchEdit);

        // v2.1.8: filter chip rows — language, genre, saved — below
        // the search field, above the list. Each row scrolls
        // horizontally so every chip stays tappable; a selected chip
        // is the blue-violet gradient (styleQuickChip), the rest
        // stay glass. Tapping a selected chip returns it to All.
        // Language and genre persist across relaunch (CertStore);
        // Favourites / Recent are a transient view, like today.
        // Chip labels carry live counts from the loaded list
        // ("Hindi (33)"), refreshed by refreshFilterChips.
        channelsScreen.addView(filterChipRow(languageChips,
                ChannelFilters.LANGUAGES, true));
        channelsScreen.addView(filterChipRow(genreChips,
                ChannelFilters.GENRES, false));
        channelsScreen.addView(savedChipRow());
        channelCountView = note("");
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countParams.topMargin = dp(8);
        channelCountView.setLayoutParams(countParams);
        channelsScreen.addView(channelCountView);

        // The list itself, weight 1: everything else on this
        // screen is the header line above.
        channelListScroll = new ScrollView(this);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollParams.topMargin = dp(8);
        channelListScroll.setLayoutParams(scrollParams);
        channelListView = vertical();
        channelListScroll.addView(channelListView);
        channelsScreen.addView(channelListScroll);

        refreshNowOnHeader();
        rebuildChannelList();
    }

    /** v2.1.8: one filter chip — glass by default, ~40dp tall
     * with roomy side padding. Selected state is applied by
     * refreshFilterChips (styleQuickChip: blue-violet gradient +
     * white bold text). Chips carry text labels, so they need no
     * long-press label. */
    private Button makeFilterChip(String label, View.OnClickListener listener) {
        Button chip = new Button(this);
        chip.setText(label);
        chip.setAllCaps(false);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        chip.setTextColor(TEXT);
        chip.setBackground(depth(GLASS_FILL, 16));
        chip.setPadding(dp(14), dp(8), dp(14), dp(8));
        chip.setMinHeight(0);
        chip.setMinimumHeight(0);
        chip.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = dp(8);
        chip.setLayoutParams(params);
        return chip;
    }

    /** v2.1.8: one horizontally scrolling chip row. Tapping a
     * chip selects its value; tapping the selected chip returns
     * to All (toggle). Language taps persist immediately via
     * CertStore; genre taps do the same. */
    private HorizontalScrollView filterChipRow(final java.util.List<Button> chips,
            String[] values, final boolean languageRow) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollParams.topMargin = dp(8);
        scroll.setLayoutParams(scrollParams);
        LinearLayout row = horizontal();
        scroll.addView(row);
        for (final String value : values) {
            final Button chip = makeFilterChip(value, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pressFeedback(v);
                    if (languageRow) {
                        String next = value.equals(channelLanguageFilter)
                                ? ChannelFilters.LANGUAGE_ALL : value;
                        channelLanguageFilter = next;
                        certStore.setChannelLanguageFilter(next);
                    } else {
                        String next = value.equals(channelGenreFilter)
                                ? ChannelFilters.GENRE_ALL : value;
                        channelGenreFilter = next;
                        certStore.setChannelGenreFilter(next);
                    }
                    rebuildChannelList();
                }
            });
            chip.setTag(value);
            chip.setContentDescription(value);
            chips.add(chip);
            row.addView(chip);
        }
        // No trailing gap on the last chip.
        View last = row.getChildAt(row.getChildCount() - 1);
        if (last != null) {
            LinearLayout.LayoutParams lastParams =
                    (LinearLayout.LayoutParams) last.getLayoutParams();
            lastParams.rightMargin = 0;
            last.setLayoutParams(lastParams);
        }
        return scroll;
    }

    /** v2.1.8: the saved row — Favourites and Recent. Same toggle
     * rule as the other rows: tapping the selected one returns to
     * All. Wired to the existing filterMode values; long-press on
     * a channel row still toggles its favourite. */
    private HorizontalScrollView savedChipRow() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollParams.topMargin = dp(8);
        scroll.setLayoutParams(scrollParams);
        LinearLayout row = horizontal();
        scroll.addView(row);
        addSavedChip(row, "\u2605 Favourites", "Favourites");
        addSavedChip(row, "Recent", "Recent");
        // No trailing gap on the last chip.
        View last = row.getChildAt(row.getChildCount() - 1);
        if (last != null) {
            LinearLayout.LayoutParams lastParams =
                    (LinearLayout.LayoutParams) last.getLayoutParams();
            lastParams.rightMargin = 0;
            last.setLayoutParams(lastParams);
        }
        return scroll;
    }

    private void addSavedChip(LinearLayout row, String label, final String mode) {
        final Button chip = makeFilterChip(label, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                filterMode = mode.equals(filterMode) ? "All" : mode;
                rebuildChannelList();
            }
        });
        chip.setTag(mode);
        chip.setContentDescription(label);
        savedChips.add(chip);
        row.addView(chip);
    }

    /** v2.1.8: chip labels carry live counts from the loaded list
     * ("Hindi (33)", "News (33)", "Favourites (3)"), and the
     * selected chip reads as the blue-violet gradient while the
     * rest stay glass. Runs on every list rebuild, so counts
     * follow imports, stars and recents. */
    private void refreshFilterChips() {
        for (Button chip : languageChips) {
            String value = (String) chip.getTag();
            chip.setText(filterChipLabel(value,
                    ChannelFilters.countLanguage(channels, value)));
            styleQuickChip(chip, value.equals(channelLanguageFilter));
        }
        for (Button chip : genreChips) {
            String value = (String) chip.getTag();
            chip.setText(filterChipLabel(value,
                    ChannelFilters.countGenre(channels, value)));
            styleQuickChip(chip, value.equals(channelGenreFilter));
        }
        for (Button chip : savedChips) {
            String mode = (String) chip.getTag();
            int count = mode.equals("Favourites")
                    ? certStore.favourites().size() : certStore.recents().size();
            String base = mode.equals("Favourites") ? "\u2605 Favourites" : "Recent";
            chip.setText(base + " (" + count + ")");
            styleQuickChip(chip, mode.equals(filterMode));
        }
    }

    private String filterChipLabel(String value, int count) {
        return value + " (" + count + ")";
    }

    /** Shows or hides the channels screen. Opening rebuilds
     * the list fresh (recents/favourites may have moved) and
     * hides the bottom nav and every tab page — the screen is
     * full-screen. Closing restores the nav and the current
     * tab; the tab underneath is untouched. */
    private void showChannelsScreen(boolean open) {
        channelsScreenOpen = open;
        if (channelsScreen != null) {
            channelsScreen.setVisibility(open ? View.VISIBLE : View.GONE);
        }
        if (navView != null) {
            navView.setVisibility(open ? View.GONE : View.VISIBLE);
        }
        // v2.1.1: the screen shares the content LinearLayout
        // with the tab pages, and a visible tab page
        // (MATCH_PARENT) fills the whole content area — so the
        // screen was laid out below the fold and never seen
        // (2.1.0 tested: "whole screen covered with other
        // things"). Hide every tab page while the screen is
        // open and restore the current one on close.
        int current = navState.current();
        if (remotePage != null) {
            remotePage.setVisibility(open ? View.GONE
                    : (current == NavState.PAGE_REMOTE ? View.VISIBLE : View.GONE));
        }
        if (mirrorPage != null) {
            mirrorPage.setVisibility(open ? View.GONE
                    : (current == NavState.PAGE_MIRROR ? View.VISIBLE : View.GONE));
        }
        if (tiltPage != null) {
            tiltPage.setVisibility(open ? View.GONE
                    : (current == NavState.PAGE_TILT ? View.VISIBLE : View.GONE));
        }
        if (settingsPage != null) {
            settingsPage.setVisibility(open ? View.GONE
                    : (current == NavState.PAGE_SETTINGS ? View.VISIBLE : View.GONE));
        }
        if (open) {
            rebuildChannelList();
            refreshNowOnHeader();
        }
    }

    /** v2.1.5: the channels configuration sheet — player choice,
     * list source and numbering tools, behind the 48dp gear on
     * the channels screen (synthesis). The buttons reuse the
     * existing handlers (selectPlayer, cycleChannelList); the
     * numbering entry jumps to Settings → Channels with the
     * numbering panel expanded. */
    private void showChannelsConfigSheet() {
        LinearLayout wrap = vertical();
        wrap.setPadding(dp(20), dp(12), dp(20), dp(8));
        wrap.addView(section("Player"));
        LinearLayout playerRow = horizontal();
        LinearLayout.LayoutParams playerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        playerParams.topMargin = dp(6);
        playerRow.setLayoutParams(playerParams);
        final Button sheetTivimateButton = optionButton("TiviMate",
                CertStore.PLAYER_TIVIMATE.equals(certStore.player()),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        selectPlayer(CertStore.PLAYER_TIVIMATE);
                        refreshChannelsConfigPlayerButtons();
                    }
                });
        this.sheetTivimateButton = sheetTivimateButton;
        sheetTivimateButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        playerRow.addView(sheetTivimateButton);
        final Button sheetOwntvButton = optionButton("OwnTV",
                CertStore.PLAYER_OWNTV.equals(certStore.player()),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        selectPlayer(CertStore.PLAYER_OWNTV);
                        refreshChannelsConfigPlayerButtons();
                    }
                });
        this.sheetOwntvButton = sheetOwntvButton;
        LinearLayout.LayoutParams owntvParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        owntvParams.leftMargin = dp(8);
        sheetOwntvButton.setLayoutParams(owntvParams);
        playerRow.addView(sheetOwntvButton);
        wrap.addView(playerRow);
        wrap.addView(section("Channel list"));
        final Button listButton = makeButton("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                cycleChannelList();
                ((Button) v).setText(channelsConfigListLabel());
            }
        });
        listButton.setText(channelsConfigListLabel());
        wrap.addView(listButton);
        wrap.addView(section("Channel numbers"));
        Button numberingButton = makeButton("Manage numbering", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                configSheetDialog.dismiss();
                showChannelsScreen(false);
                showPage(NavState.PAGE_SETTINGS);
                expandSettingsSection("Channels");
                setNumberingExpanded(true);
            }
        });
        wrap.addView(numberingButton);
        configSheetDialog = new AlertDialog.Builder(this)
                .setTitle("Channels settings")
                .setView(wrap)
                .setPositiveButton("Done", null)
                .create();
        configSheetDialog.show();
        if (configSheetDialog.getWindow() != null) {
            configSheetDialog.getWindow().setBackgroundDrawable(glass(0xFFFFFFFF, 24));
        }
    }

    /** Label for the config sheet's list-source button — the
     * same label the Settings "Channel list" button shows. */
    private String channelsConfigListLabel() {
        String label = currentListLabel == null || currentListLabel.isEmpty()
                ? channels.size() + " channels" : currentListLabel;
        return "Channel list: " + label + " — tap to change";
    }

    /** Refreshes the config sheet's player buttons from the live
     * player choice (same pattern as refreshPlayerButtons). */
    private void refreshChannelsConfigPlayerButtons() {
        if (sheetTivimateButton == null || sheetOwntvButton == null) {
            return;
        }
        boolean owntv = CertStore.PLAYER_OWNTV.equals(certStore.player());
        setToggleBackground(sheetTivimateButton, !owntv);
        sheetTivimateButton.setTextColor(!owntv ? Color.WHITE : TEXT);
        sheetTivimateButton.setTypeface(!owntv ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        setToggleBackground(sheetOwntvButton, owntv);
        sheetOwntvButton.setTextColor(owntv ? Color.WHITE : TEXT);
        sheetOwntvButton.setTypeface(owntv ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** Cycles the channel list: Curated 65 → India full →
     * Imported (only when one exists) → Curated 65. */
    private void cycleChannelList() {
        String source = certStore.listSource();
        if (CertStore.LIST_CURATED.equals(source)) {
            certStore.setListSource(CertStore.LIST_INDIA);
        } else if (CertStore.LIST_INDIA.equals(source)) {
            if (certStore.hasImportedChannels()) {
                certStore.setListSource(CertStore.LIST_IMPORTED);
            } else {
                certStore.setListSource(CertStore.LIST_CURATED);
            }
        } else {
            certStore.setListSource(CertStore.LIST_CURATED);
        }
        reloadChannels();
        appendLog("Channel list: " + currentListLabel + " (" + channels.size() + " channels).");
    }



    /** v2.2.0: the filtered channel set for the current filter
     * mode + search — the single source of truth for both the
     * list's filtered view and the grid. All + no search returns
     * the whole list; Favourites / Recent read the stored keys;
     * a group name filters by group. v2.1.8: every branch also
     * applies the language + genre chip filters and the search
     * text, through the one tested predicate
     * ChannelFilters.matches (language AND genre AND name) —
     * filters combine with search, never replace it. */
    private List<Channel> filteredChannels() {
        List<Channel> shown = new ArrayList<Channel>();
        if (filterMode.equals("Favourites")) {
            for (String key : certStore.favourites()) {
                Channel channel = findChannel(key);
                if (channel != null && ChannelFilters.matches(channel,
                        channelLanguageFilter, channelGenreFilter, searchQuery)) {
                    shown.add(channel);
                }
            }
        } else if (filterMode.equals("Recent")) {
            for (String key : certStore.recents()) {
                Channel channel = findChannel(key);
                if (channel != null && ChannelFilters.matches(channel,
                        channelLanguageFilter, channelGenreFilter, searchQuery)) {
                    shown.add(channel);
                }
            }
        } else if (filterMode.equals("All")) {
            for (Channel channel : channels) {
                if (ChannelFilters.matches(channel,
                        channelLanguageFilter, channelGenreFilter, searchQuery)) {
                    shown.add(channel);
                }
            }
        } else {
            for (Channel channel : channels) {
                if (!channel.group.equals(filterMode)) {
                    continue;
                }
                if (ChannelFilters.matches(channel,
                        channelLanguageFilter, channelGenreFilter, searchQuery)) {
                    shown.add(channel);
                }
            }
        }
        return shown;
    }

    /** v2.2.0: rebuilds the Channels grid from the filtered set
     * and shows the view for the current mode (grid or list).
     * The grid recycles its tiles, so there is no render cap —
     * a search that matches 400 channels shows all 400 tiles. */

    /** v2.2.0: switches the Channels view between the 3-column
     * grid (default) and the list fallback. The list keeps its
     * 200-row render cap; the grid has none. */

    /** v2.2.0: expands / collapses the Catalogue panel (player +
     * list source). The summary row always shows the current
     * player and list; the body holds the controls. */

    /** v2.2.0: expands / collapses the Manage-numbering panel. */
    private void setNumberingExpanded(boolean expanded) {
        numberingExpanded = expanded;
        if (numberingBody != null) {
            numberingBody.setVisibility(expanded ? View.VISIBLE : View.GONE);
        }
        if (numberingSummaryView != null) {
            numberingSummaryView.setText("Manage numbering "
                    + (expanded ? "\u25BE" : "\u25B8"));
        }
    }

    /** v2.1.1: the channel screen lost its count/switcher line
     * (the screen is header + list only now), so this only
     * refreshes the numbering status and the Settings "Channel
     * list" button label. Kept as one call site because list
     * changes (load / import / restore) all funnel here. */
    private void refreshChannelHeader() {
        refreshNumberingStatus();
        refreshChannelListButton();
    }

    /** v2.1.1: the Settings "Channel list" button label — the
     * list switcher moved here from the channel screen. */
    private void refreshChannelListButton() {
        if (channelListButton == null) {
            return;
        }
        String label = currentListLabel == null || currentListLabel.isEmpty()
                ? channels.size() + " channels" : currentListLabel;
        channelListButton.setText("Channel list: " + label + " — tap to change");
    }

    private void rebuildChannelList() {
        if (channelListView == null) {
            return;
        }
        // The row views below are destroyed by this rebuild (a real
        // list change: filter, search, list switch, import). The
        // selection highlight is restored from the stable key in
        // channelRow(). Taps never call this (S2).
        selectedChannelRow = null;
        channelListView.removeAllViews();
        boolean searching = !searchQuery.isEmpty();
        // v2.1.8: the filtered set is computed once and shared by
        // the count line and the flat view below. The sectioned
        // view (Favourites / Recent / All) only applies when
        // NOTHING is filtering — no search, no saved mode, and the
        // language + genre chips all on All. Any active filter
        // shows the flat filtered list instead.
        List<Channel> shown = filteredChannels();
        boolean sectioned = !searching && filterMode.equals("All")
                && channelLanguageFilter.equals(ChannelFilters.LANGUAGE_ALL)
                && channelGenreFilter.equals(ChannelFilters.GENRE_ALL);
        if (sectioned) {
            // Favourites first, then Recent, then the full list.
            List<Channel> favs = new ArrayList<Channel>();
            for (String key : certStore.favourites()) {
                Channel channel = findChannel(key);
                if (channel != null) {
                    favs.add(channel);
                }
            }
            channelListView.addView(sectionHeader("Favourites (" + favs.size() + ")"));
            if (favs.isEmpty()) {
                channelListView.addView(note("Star a channel to pin it here"));
            } else {
                addCappedRows(favs);
            }
            List<Channel> recents = new ArrayList<Channel>();
            for (String key : certStore.recents()) {
                Channel channel = findChannel(key);
                if (channel != null) {
                    recents.add(channel);
                }
            }
            if (!recents.isEmpty()) {
                channelListView.addView(sectionHeader("Recent (" + recents.size() + ")"));
                addCappedRows(recents);
            }
            channelListView.addView(sectionHeader("All channels (" + channels.size() + ")"));
            addCappedRows(channels);
        } else {
            // Filtered view: Favourites / Recent / one group /
            // language / genre, optionally searched. The set comes
            // from filteredChannels() — the same set the grid shows.
            String header = filterMode.equals("All") ? "Results" : filterMode;
            channelListView.addView(sectionHeader(header + " (" + shown.size() + ")"));
            if (shown.isEmpty()) {
                if (filterMode.equals("Favourites") && !searching) {
                    channelListView.addView(note("Star a channel to pin it here"));
                } else {
                    channelListView.addView(note("No channels match — try another name"));
                }
            } else {
                addCappedRows(shown);
            }
        }
        // v2.1.0: the grid is gone — the list is the only view,
        // and the count line refreshes with it.
        refreshChannelHeader();
        // v2.1.8: chip labels + selected states and the "N of 65"
        // count line refresh with every list rebuild.
        refreshFilterChips();
        refreshChannelCount(shown.size());
    }

    /** v2.1.8: "N of 65 channels" for the current view — the
     * filtered count against the loaded list, updating with
     * filters and search ("65 of 65 channels" unfiltered). */
    private void refreshChannelCount(int shownCount) {
        if (channelCountView == null) {
            return;
        }
        channelCountView.setText(shownCount + " of " + channels.size() + " channels");
    }

    /** Renders at most RENDER_LIMIT rows (v1.5.0 crash fix): inflating
     * 11,379 rows at once killed the app. The section header above
     * keeps the TRUE total, search/group filtering still scans the
     * full list, and the footer says so plainly — nothing is
     * silently truncated. Favourites/recents are unaffected in
     * practice (far under the limit). */
    private void addCappedRows(List<Channel> list) {
        int shown = Math.min(list.size(), RENDER_LIMIT);
        for (int i = 0; i < shown; i++) {
            channelListView.addView(channelRow(list.get(i)));
        }
        if (list.size() > RENDER_LIMIT) {
            channelListView.addView(note("Showing first " + RENDER_LIMIT + " of "
                    + list.size() + " — use search to find the rest. "
                    + "All " + list.size() + " stay imported."));
        }
    }

    private TextView sectionHeader(String text) {
        TextView view = section(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        return view;
    }

    /** Sends the channel-change sequence for a tap — shared by
     * the list row and the grid tile, so both do exactly the
     * same thing. (Extracted verbatim from channelRow's tap
     * handler in v2.2.0; the row now calls this, and the tile
     * calls it with its own number view.) */
    private void startChannelSequence(Channel channel, View rowOrTile, TextView numberView) {
        saveSettings();
        certStore.recordRecent(channel.overrideKey());
        String digits = String.valueOf(effectiveNumber(channel));
        lastTappedChannel = channel;
        String displayName = channel.name + " (" + certStore.playerDisplayName()
                + " " + digits + ")";
        boolean owntv = CertStore.PLAYER_OWNTV.equals(certStore.player());
        int submitKey = owntv ? RemoteMessages.KEY_DPAD_CENTER : RemoteMessages.KEY_ENTER;
        String submitName = owntv ? "OK" : "Enter";
        boolean launchOff = owntv && !certStore.owntvLaunchEnabled();
        boolean openBefore = certStore.openPlayerBeforeSwitch(certStore.player());
        boolean skipLaunch = launchOff || !openBefore;
        if (channelHeaderView != null) {
            // v2.0.8: immediate feedback at tap time — the switch
            // is announced before the keys go out; the result line
            // (onChannelSequenceResult) confirms or corrects it.
            channelHeaderView.setText("Switching to " + channel.name
                    + " — sending " + digits + " + " + submitName + "…");
        }
        // S2: update only this row's / tile's highlight. The list
        // is NEVER rebuilt for a tap — rebuilding destroyed every
        // logo view and reloaded every logo (the flicker /
        // vanishing-logos symptom). Recents are recorded above and
        // shown on the next list build.
        updateChannelSelection(rowOrTile, channel);
        String appLink = "";
        if (launchOff) {
            appendLog("Going to " + channel.name + " (OwnTV number " + digits
                    + ", digits + OK — OwnTV must already be open, full-screen; "
                    + "launch is off by default).");
            setOpenedApp("OwnTV (opened by hand)");
        } else if (!openBefore) {
            // Per-player toggle OFF (v1.6.0 default for BOTH
            // players, S11): digits + submit only, no launch
            // — a launch value that drops the session can
            // never swallow this tap.
            appendLog("Going to " + channel.name + " (" + certStore.playerDisplayName()
                    + " number " + digits + ", digits + " + submitName + " only — "
                    + "\"open before switching\" is OFF for "
                    + certStore.playerDisplayName()
                    + ", so no launch is sent. The player must already be open.)");
            setOpenedApp(owntv ? "OwnTV (opened by hand)"
                    : certStore.playerDisplayName());
        } else if (owntv) {
            appendLog("Going to " + channel.name + " (OwnTV number " + digits
                    + ", launch value from Settings, digits + OK).");
            appLink = certStore.owntvLaunchValue();
        } else {
            appendLog("Going to " + channel.name + " (" + certStore.playerDisplayName()
                    + " number " + digits + ")");
            setOpenedApp(certStore.playerDisplayName());
            appLink = certStore.appLink();
        }
        warnIfImeFieldOpen("The gated Back goes first when the experiment is on.");
        // S1/S9: Back decision + one auto-connect attempt
        // live inside sendChannelRequest; the sequence
        // result replaces the "Last tapped" line above.
        sendChannelRequest(displayName, appLink, digits, submitKey, skipLaunch);
        animateChannelSend(rowOrTile, numberView, digits);
    }

    private View channelRow(final Channel channel) {
        channelRowsCreated++;
        LinearLayout row = horizontal();
        // S2: a rebuilt row restores the selection highlight from
        // the stable channel key — selection is state, not a
        // side effect of rebuilding. v2.0.8: the highlight is a
        // strong border + checkmark (setChannelRowSelected),
        // not just a shade change.
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(72));
        row.setPadding(dp(8), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(4);
        row.setLayoutParams(rowParams);

        // v2.1.5: the 4dp gradient selection bar at the row's left
        // edge — visible only on the selected row (toggled with
        // the checkmark in setChannelRowSelected).
        final View selectedBar = new View(this);
        GradientDrawable barBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, LightGlassTheme.gradientStops());
        barBg.setCornerRadius(dp(2));
        selectedBar.setBackground(barBg);
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                dp(4), ViewGroup.LayoutParams.MATCH_PARENT);
        barParams.rightMargin = dp(8);
        selectedBar.setLayoutParams(barParams);
        selectedBar.setVisibility(channel.overrideKey().equals(selectedChannelKey)
                ? View.VISIBLE : View.GONE);
        row.addView(selectedBar);

        // Immediate press feedback (v1.5.0): the row flashes and
        // shrinks subtly the instant the finger lands, BEFORE the
        // switch sequence runs — the tap is always seen, even if
        // the TV then ignores it. Returning false keeps the click
        // and long-press (number edit) working.
        row.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    v.animate().cancel();
                    if (reducedMotion()) {
                        v.setScaleX(1f);
                        v.setScaleY(1f);
                        v.setAlpha(0.6f);
                    } else {
                        v.setScaleX(0.98f);
                        v.setScaleY(0.98f);
                        v.setAlpha(0.65f);
                    }
                } else if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    v.animate().cancel();
                    if (reducedMotion()) {
                        v.setScaleX(1f);
                        v.setScaleY(1f);
                        v.setAlpha(1f);
                    } else {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                                .setDuration(150).start();
                    }
                }
                return false;
            }
        });

        ImageView logoView = new ImageView(this);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(64), dp(40));
        logoParams.rightMargin = dp(10);
        logoView.setLayoutParams(logoParams);
        logoView.setBackground(glass(GLASS_FILL, 8));
        logoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(logoView);
        loadLogo(logoView, channel.logo);

        LinearLayout textCol = vertical();
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nameView = new TextView(this);
        nameView.setText(channel.name);
        nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        nameView.setTypeface(Typeface.DEFAULT_BOLD);
        nameView.setTextColor(TEXT);
        nameView.setMaxLines(2);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(nameView);
        TextView groupView = new TextView(this);
        groupView.setText(channel.group);
        groupView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        groupView.setTextColor(SECONDARY);
        textCol.addView(groupView);
        row.addView(textCol);

        TextView numberView = new TextView(this);
        numberView.setText(String.valueOf(effectiveNumber(channel)));
        numberView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        numberView.setTypeface(Typeface.DEFAULT_BOLD);
        numberView.setTextColor(PRIMARY);
        numberView.setBackground(glass(GLASS_FILL, 12));
        numberView.setGravity(Gravity.CENTER);
        numberView.setPadding(dp(10), dp(8), dp(10), dp(8));
        numberView.setMinWidth(dp(44));
        row.addView(numberView);

        // v2.0.8: the selection checkmark sits before the number
        // — visible only on the selected row. v2.1.0: a "NOW ON"
        // tag beside it, visible only on the row whose switch
        // was CONFIRMED ("Switched to"). The row tags both in a
        // RowHolder so the selection helpers can find them.
        TextView checkView = new TextView(this);
        checkView.setText("\u2713");
        checkView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        checkView.setTypeface(Typeface.DEFAULT_BOLD);
        checkView.setTextColor(PRIMARY);
        checkView.setGravity(Gravity.CENTER);
        checkView.setMinWidth(dp(32));
        checkView.setVisibility(channel.overrideKey().equals(selectedChannelKey)
                ? View.VISIBLE : View.GONE);
        row.addView(checkView);
        TextView nowOnTagView = new TextView(this);
        nowOnTagView.setText("NOW ON");
        nowOnTagView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        nowOnTagView.setTypeface(Typeface.DEFAULT_BOLD);
        nowOnTagView.setTextColor(PRIMARY);
        nowOnTagView.setBackground(glass(GLASS_FILL, 12));
        nowOnTagView.setGravity(Gravity.CENTER);
        nowOnTagView.setPadding(dp(8), dp(4), dp(8), dp(4));
        nowOnTagView.setVisibility(channel.overrideKey().equals(confirmedChannelKey)
                ? View.VISIBLE : View.GONE);
        row.addView(nowOnTagView);
        row.setTag(new RowHolder(checkView, nowOnTagView, selectedBar));

        final Button starButton = new Button(this);
        starButton.setMinHeight(dp(48));
        starButton.setMinWidth(dp(48));
        starButton.setBackgroundColor(Color.TRANSPARENT);
        starButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        refreshStarButton(starButton, channel);
        starButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                boolean nowFav = !certStore.isFavourite(channel.overrideKey());
                certStore.setFavourite(channel.overrideKey(), nowFav);
                appendLog(channel.name + (nowFav ? " starred." : " unstarred."));
                rebuildChannelList();
            }
        });
        row.addView(starButton);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                startChannelSequence(channel, v, numberView);
            }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showNumberEditDialog(channel);
                return true;
            }
        });
        // v2.0.8: restore the selection state on a rebuilt row.
        if (channel.overrideKey().equals(selectedChannelKey)) {
            selectedChannelRow = row;
        }
        setChannelRowSelected(row, channel.overrideKey().equals(selectedChannelKey));
        setChannelRowNowOn(row, channel.overrideKey().equals(confirmedChannelKey));
        return row;
    }

    private void refreshStarButton(Button starButton, Channel channel) {
        boolean fav = certStore.isFavourite(channel.overrideKey());
        starButton.setText(fav ? "\u2605" : "\u2606");
        starButton.setTextColor(fav ? PRIMARY : SECONDARY);
    }

    /** Mic button tint by state: idle (text), listening
     * (primary), processing (amber). A missing glyph resource
     * falls back to the platform speak icon — never a crash. */
    private void refreshMicView() {
        if (micView == null) {
            return;
        }
        if (micBitmap != null) {
            micView.setImageBitmap(micBitmap);
            micView.setColorFilter(voiceListening ? PRIMARY : TEXT);
        } else {
            micView.setImageResource(android.R.drawable.ic_btn_speak_now);
            micView.clearColorFilter();
        }
        micView.setContentDescription(voiceListening
                ? "Listening — tap to stop."
                : "Voice search. Tap and say a channel name or a title.");
    }

    // ------------------------------------------------------------------
    // Voice v1 (S3): phone-side SpeechRecognizer, English-first.
    // Audio may leave the phone to Google's speech service; the
    // app stores no audio and never sends voice through the TV
    // protocol. The gated Back experiment is untouched: the
    // voice sheet is a plain dialog and never touches the gate.
    // ------------------------------------------------------------------

    private void onMicClicked() {
        if (voiceListening) {
            destroyVoiceRecognizer();
            appendLog("Voice: stopped listening.");
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            appendLog("Voice recognition is not available on this phone — "
                    + "the rest of the remote still works.");
            new AlertDialog.Builder(this)
                    .setTitle("Voice not available")
                    .setMessage("This phone has no speech recognition service. "
                            + "Use the number pad, the channel list, or Type instead.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            new AlertDialog.Builder(this)
                    .setTitle("Enable voice search")
                    .setMessage("My TV Remote uses your microphone to recognise spoken "
                            + "channel and programme names. Speech recognition may send "
                            + "audio to Google's speech-recognition service over the "
                            + "internet. Audio is not sent to your TV through the remote "
                            + "protocol, and no recording is kept. You can use the remote "
                            + "without enabling voice search, and you can revoke microphone "
                            + "permission at any time in Android settings.")
                    .setPositiveButton("Enable microphone", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            requestPermissions(
                                    new String[]{Manifest.permission.RECORD_AUDIO},
                                    VOICE_PERMISSION_REQUEST_CODE);
                        }
                    })
                    .setNegativeButton("Not now", null)
                    .show();
            return;
        }
        startListening();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == BLUETOOTH_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startHidFlow();
            } else {
                appendLog("Bluetooth permission denied — the Bluetooth mouse/gamepad stays off; "
                        + "the Wi-Fi remote still works.");
            }
            return;
        }
        if (requestCode == VOICE_MIC_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceMic();
            } else {
                appendLog("Microphone permission denied — mic-to-TV stays off; "
                        + "the voice-search (STT) button needs it too.");
            }
            return;
        }
        if (requestCode != VOICE_PERMISSION_REQUEST_CODE) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else {
            appendLog("Microphone permission denied — voice search stays off; "
                    + "the rest of the remote still works.");
            new AlertDialog.Builder(this)
                    .setTitle("Microphone is off")
                    .setMessage("Voice search needs microphone permission. The rest of "
                            + "the remote still works. Turn it on in Android settings "
                            + "if you change your mind.")
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    private void startListening() {
        if (voiceListening) {
            return;
        }
        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
                speechRecognizer.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle params) {
                        if (voiceListeningStatus != null) {
                            voiceListeningStatus.setText(
                                    "Listening… say a channel name or a title.");
                        }
                    }
                    @Override public void onBeginningOfSpeech() { }
                    @Override public void onRmsChanged(float rmsdB) { }
                    @Override public void onBufferReceived(byte[] buffer) { }
                    @Override public void onEndOfSpeech() {
                        if (voiceListeningStatus != null) {
                            voiceListeningStatus.setText("Heard you — working it out…");
                        }
                    }
                    @Override public void onError(int error) {
                        String words;
                        if (error == SpeechRecognizer.ERROR_NO_MATCH) {
                            words = "Didn't catch that.";
                        } else if (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            words = "No speech heard.";
                        } else if (error == SpeechRecognizer.ERROR_NETWORK
                                || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
                            words = "Voice needs internet right now.";
                        } else if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            words = "Microphone permission is off.";
                        } else {
                            words = "Voice error (" + error + ").";
                        }
                        destroyVoiceRecognizer();
                        showVoiceErrorDialog(words, "");
                    }
                    @Override public void onResults(Bundle results) {
                        ArrayList<String> heard = results.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION);
                        String transcript = (heard != null && !heard.isEmpty())
                                ? heard.get(0) : "";
                        destroyVoiceRecognizer();
                        if (transcript == null || transcript.trim().isEmpty()) {
                            showVoiceErrorDialog("Didn't catch that.", "");
                        } else {
                            showVoiceSheet(transcript.trim());
                        }
                    }
                    @Override public void onPartialResults(Bundle partialResults) {
                        ArrayList<String> heard = partialResults.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION);
                        if (heard != null && !heard.isEmpty()
                                && voiceListeningStatus != null) {
                            voiceListeningStatus.setText("Heard: " + heard.get(0));
                        }
                    }
                    @Override public void onEvent(int eventType, Bundle params) { }
                });
            }
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, certStore.voiceLanguage());
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
            LinearLayout view = vertical();
            view.setPadding(dp(8), dp(8), dp(8), dp(8));
            voiceListeningStatus = new TextView(this);
            voiceListeningStatus.setText("Listening… say a channel name or a title.");
            voiceListeningStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            voiceListeningStatus.setTextColor(TEXT);
            view.addView(voiceListeningStatus);
            voiceListening = true;
            refreshMicView();
            voiceListeningDialog = new AlertDialog.Builder(this)
                    .setTitle("Voice search (" + certStore.voiceLanguage() + ")")
                    .setView(view)
                    .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            destroyVoiceRecognizer();
                        }
                    })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        @Override
                        public void onCancel(DialogInterface dialog) {
                            destroyVoiceRecognizer();
                        }
                    })
                    .show();
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            destroyVoiceRecognizer();
            appendLog("Voice could not start: " + e.getMessage());
            new AlertDialog.Builder(this)
                    .setTitle("Voice could not start")
                    .setMessage("Speech recognition failed to start (" + e.getMessage()
                            + "). The rest of the remote still works.")
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    private void destroyVoiceRecognizer() {
        voiceListening = false;
        if (voiceListeningDialog != null) {
            try {
                if (voiceListeningDialog.isShowing()) {
                    voiceListeningDialog.dismiss();
                }
            } catch (Exception ignored) {
            }
            voiceListeningDialog = null;
        }
        voiceListeningStatus = null;
        if (speechRecognizer != null) {
            try {
                speechRecognizer.stopListening();
            } catch (Exception ignored) {
            }
            try {
                speechRecognizer.cancel();
            } catch (Exception ignored) {
            }
            try {
                speechRecognizer.destroy();
            } catch (Exception ignored) {
            }
            speechRecognizer = null;
        }
        refreshMicView();
    }

    private void showVoiceErrorDialog(String message, String partial) {
        final EditText input = new EditText(this);
        input.setText(partial);
        input.setTextColor(TEXT);
        input.setBackground(glass(GLASS_FILL, 16));
        input.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout view = vertical();
        view.setPadding(dp(8), dp(8), dp(8), dp(8));
        TextView noteView = note(message + " You can type the channel name or title instead.");
        view.addView(noteView);
        view.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("Voice search")
                .setView(view)
                .setPositiveButton("Use this text", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String text = input.getText().toString().trim();
                        if (!text.isEmpty()) {
                            showVoiceSheet(text);
                        }
                    }
                })
                .setNeutralButton("Try again", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startListening();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Source-choice sheet for a heard (or typed) transcript. The
     * channel actions reuse the existing digits+Enter path; the
     * search actions attempt unverified links with honest
     * fallbacks and never claim success. */
    private void showVoiceSheet(String transcript) {
        final EditText input = new EditText(this);
        input.setText(transcript);
        input.setTextColor(TEXT);
        input.setBackground(glass(GLASS_FILL, 16));
        input.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout view = vertical();
        view.setPadding(dp(8), dp(8), dp(8), dp(8));
        view.addView(note("Heard — correct it if wrong, then pick where it goes. "
                + "Audio is not stored."));
        view.addView(input);
        final TextView matchNote = note("");
        view.addView(matchNote);
        final AlertDialog sheet = new AlertDialog.Builder(this)
                .setTitle("Voice search")
                .setView(view)
                .setNegativeButton("Cancel", null)
                .create();
        // Channel action, resolved from the CURRENT text at tap time.
        Button channelButton = makeButton("Go to channel…", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = input.getText().toString().trim();
                sheet.dismiss();
                Integer numeric = VoiceMatch.parseNumericRequest(text);
                if (numeric != null) {
                    sendVoiceChannel(String.valueOf(numeric.intValue()),
                            "Voice channel " + numeric);
                    return;
                }
                Channel match = VoiceMatch.bestMatch(channels, text);
                if (match != null) {
                    sendVoiceChannel(String.valueOf(effectiveNumber(match)),
                            "Voice: " + match.name);
                } else {
                    appendLog("Voice: no single channel matched \"" + text
                            + "\" — try the full channel name.");
                    showVoiceErrorDialog("No single channel matched that.", text);
                }
            }
        });
        view.addView(channelButton);
        Button youtubeButton = makeButton("Search on YouTube", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = input.getText().toString().trim();
                sheet.dismiss();
                sendVoiceSearch(text);
            }
        });
        view.addView(youtubeButton);
        Button primeButton = makeButton("Open Prime Video", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sheet.dismiss();
                sendVoicePrime();
            }
        });
        view.addView(primeButton);
        Button smarttubeButton = makeButton("Open SmartTube", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sheet.dismiss();
                sendVoiceSmartTube();
            }
        });
        view.addView(smarttubeButton);
        if (certStore.nuvioConfigured()) {
            Button nuvioButton = makeButton("Open Nuvio (unverified)", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sheet.dismiss();
                    warnIfImeFieldOpen("Then try Nuvio again.");
                    setOpenedApp("Nuvio");
                    client.sendAppLink(NUVIO_PACKAGE);
                    appendLog("Voice → Nuvio: sent the package name as a launch value "
                            + "(NOT verified on this TV — a bare package may be rejected, "
                            + "as OwnTV's was). Watch what actually opens.");
                }
            });
            view.addView(nuvioButton);
        }
        // Describe what the channel button will do, from the
        // transcript as first heard.
        Integer numeric = VoiceMatch.parseNumericRequest(transcript);
        if (numeric != null) {
            matchNote.setText("“Go to channel” will send number " + numeric + ".");
        } else {
            Channel match = VoiceMatch.bestMatch(channels, transcript);
            if (match != null) {
                matchNote.setText("“Go to channel” will open " + match.name
                        + " (" + certStore.playerDisplayName() + " "
                        + effectiveNumber(match) + ").");
            } else {
                matchNote.setText("No single channel matched that yet — correct the text "
                        + "above, or use a search below.");
            }
        }
        sheet.show();
    }

    /** Sends a voice channel request through the exact same
     * digits+Enter path a channel-row tap uses (same launch /
     * submit-key decisions, same Back gate, same auto-connect). */
    private void sendVoiceChannel(String digits, String displayName) {
        // v2.0.8: the "Now on" header follows a voice switch too —
        // resolve the channel from its number when we have it.
        try {
            int n = Integer.parseInt(digits);
            for (Channel c : channels) {
                if (effectiveNumber(c) == n) {
                    lastTappedChannel = c;
                    refreshNowOnHeader();
                    break;
                }
            }
        } catch (NumberFormatException ignored) {
            // Non-numeric voice input never reaches here (the
            // caller only sends digits); the header stays put.
        }
        boolean owntv = CertStore.PLAYER_OWNTV.equals(certStore.player());
        int submitKey = owntv ? RemoteMessages.KEY_DPAD_CENTER : RemoteMessages.KEY_ENTER;
        String submitName = owntv ? "OK" : "Enter";
        boolean launchOff = owntv && !certStore.owntvLaunchEnabled();
        boolean openBefore = certStore.openPlayerBeforeSwitch(certStore.player());
        boolean skipLaunch = launchOff || !openBefore;
        String appLink = "";
        if (launchOff) {
            appendLog("Voice → channel " + digits + " (OwnTV, digits + OK — OwnTV must "
                    + "already be open, full-screen; launch is off by default).");
            setOpenedApp("OwnTV (opened by hand)");
        } else if (!openBefore) {
            appendLog("Voice → channel " + digits + " (" + certStore.playerDisplayName()
                    + " number " + digits + ", digits + " + submitName + " only — "
                    + "\"open before switching\" is OFF).");
            setOpenedApp(owntv ? "OwnTV (opened by hand)" : certStore.playerDisplayName());
        } else if (owntv) {
            appendLog("Voice → channel " + digits + " (OwnTV, launch value from Settings, "
                    + "digits + OK).");
            appLink = certStore.owntvLaunchValue();
        } else {
            appendLog("Voice → channel " + digits + " (" + certStore.playerDisplayName()
                    + " number " + digits + ").");
            setOpenedApp(certStore.playerDisplayName());
            appLink = certStore.appLink();
        }
        warnIfImeFieldOpen("The gated Back goes first when the experiment is on.");
        sendChannelRequest(displayName, appLink, digits, submitKey, skipLaunch);
    }

    private void sendVoiceSearch(String query) {
        String text = query == null ? "" : query.trim();
        if (text.isEmpty()) {
            appendLog("Voice: nothing to search — say or type a title first.");
            return;
        }
        String encoded;
        try {
            encoded = URLEncoder.encode(text, "UTF-8");
        } catch (Exception e) {
            encoded = text.replace(" ", "+");
        }
        String link = "https://www.youtube.com/results?search_query=" + encoded;
        warnIfImeFieldOpen("Then try the voice search again.");
        setOpenedApp("YouTube");
        client.sendAppLink(link);
        appendLog("Voice → YouTube search for \"" + text + "\" (search link is UNVERIFIED "
                + "on this TV — if YouTube opens without searching, search by hand there).");
    }

    private void sendVoicePrime() {
        ShortcutSlots.Slot slot = ShortcutSlots.find(ShortcutSlots.PRIME);
        String link = certStore.shortcutLink(ShortcutSlots.PRIME,
                slot == null ? "" : slot.defaultLink);
        if (link == null || link.trim().isEmpty()) {
            appendLog("Prime Video: no launch link is set in Settings — nothing was sent.");
            return;
        }
        warnIfImeFieldOpen("Then try Prime Video again.");
        setOpenedApp("Prime Video");
        client.sendAppLink(link.trim());
        appendLog("Voice → Prime Video opened (title search is UNVERIFIED — "
                + "“Prime opened — search it manually” if no search appears).");
    }

    private void sendVoiceSmartTube() {
        ShortcutSlots.Slot slot = ShortcutSlots.find(ShortcutSlots.SMARTTUBE_BETA);
        String link = certStore.shortcutLink(ShortcutSlots.SMARTTUBE_BETA,
                slot == null ? "" : slot.defaultLink);
        if (link == null || link.trim().isEmpty()) {
            appendLog("SmartTube: no launch link is set in Settings — nothing was sent.");
            return;
        }
        warnIfImeFieldOpen("Then try SmartTube again.");
        setOpenedApp("SmartTube Beta");
        client.sendAppLink(link.trim());
        appendLog("Voice → SmartTube opened (launch only — its own voice search needs "
                + "root and is not used). Search by hand inside SmartTube.");
    }

    // ------------------------------------------------------------------
    // Channel numbering (v1.7.0, S1): import / bulk / anchor over a
    // separate per-profile layer. The bundled list is never
    // rewritten, and stream URLs from an import are never kept.
    // ------------------------------------------------------------------

    /** v2.1.0: the Manage-numbering panel (summary + body).
     * Moved to Settings when the Channels tab went — the
     * numbering tools are not daily controls. */
    private void buildNumberingPanel(LinearLayout parent) {
        numberingSummaryView = new TextView(this);
        numberingSummaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        numberingSummaryView.setTypeface(Typeface.DEFAULT_BOLD);
        numberingSummaryView.setTextColor(TEXT);
        numberingSummaryView.setBackground(depth(GLASS_FILL, 12));
        numberingSummaryView.setPadding(dp(10), dp(8), dp(10), dp(8));
        numberingSummaryView.setMinHeight(dp(48));
        numberingSummaryView.setGravity(Gravity.CENTER_VERTICAL);
        numberingSummaryView.setClickable(true);
        numberingSummaryView.setFocusable(true);
        numberingSummaryView.setContentDescription(
                "Manage numbering. Tap to expand or collapse.");
        LinearLayout.LayoutParams numberingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        numberingParams.topMargin = dp(6);
        numberingSummaryView.setLayoutParams(numberingParams);
        numberingSummaryView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setNumberingExpanded(!numberingExpanded);
            }
        });
        parent.addView(numberingSummaryView);
        numberingBody = vertical();
        numberingBody.setVisibility(View.GONE);
        buildNumberingSection(numberingBody);
        parent.addView(numberingBody);
        setNumberingExpanded(false);
    }

    private void buildNumberingSection(LinearLayout card) {
        card.addView(section("Channel numbers"));
        numberingStatusView = note("");
        card.addView(numberingStatusView);
        LinearLayout row1 = horizontal();
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(6);
        row1.setLayoutParams(rowParams);
        Button importButton = makeButton("Import TV numbers", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, NUMBERING_IMPORT_REQUEST_CODE);
            }
        });
        importButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row1.addView(importButton);
        Button bulkButton = makeButton("Bulk renumber", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                showBulkRenumberDialog();
            }
        });
        LinearLayout.LayoutParams bulkParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bulkParams.leftMargin = dp(8);
        bulkButton.setLayoutParams(bulkParams);
        row1.addView(bulkButton);
        Button anchorButton = makeButton("Anchor to TV", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                showAnchorDialog();
            }
        });
        LinearLayout.LayoutParams anchorParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        anchorParams.leftMargin = dp(8);
        anchorButton.setLayoutParams(anchorParams);
        row1.addView(anchorButton);
        card.addView(row1);
        LinearLayout row2 = horizontal();
        LinearLayout.LayoutParams row2Params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row2Params.topMargin = dp(8);
        row2.setLayoutParams(row2Params);
        Button undoButton = makeButton("Undo last import", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onUndoNumberingClicked();
            }
        });
        undoButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row2.addView(undoButton);
        Button resetButton = makeButton("Reset all numbers", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onResetAllNumbersClicked();
            }
        });
        LinearLayout.LayoutParams resetParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        resetParams.leftMargin = dp(8);
        resetButton.setLayoutParams(resetParams);
        row2.addView(resetButton);
        card.addView(row2);
        refreshNumberingStatus();
    }

    private String activeProfileId() {
        TvProfiles.Profile active = certStore.activeProfile();
        return active == null ? "" : active.id;
    }

    /** Snapshots the imported layer for Undo, then applies a new
     * imported layer. Manual overrides are never touched. */
    private void applyImportedNumbers(Map<String, Integer> numbers, String what) {
        NumberingMap map = numberingMap();
        certStore.saveNumberingUndo(activeProfileId(), map.encodeImported());
        map.applyImported(numbers);
        saveNumberingMap();
        rebuildChannelList();
        refreshNumberingStatus();
        appendLog(what + " applied (" + numbers.size() + " numbers). "
                + "Manual numbers still win. Undo restores the previous imported numbers.");
    }

    private void handleNumberingFilePicked(final Uri uri) {
        numberingStatusView.setText("Reading the playlist file…");
        background.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    InputStream in = getContentResolver().openInputStream(uri);
                    ChannelStore.CappedInputStream capped =
                            new ChannelStore.CappedInputStream(in, MAX_PLAYLIST_BYTES);
                    List<NumberingImport.Entry> entries;
                    try {
                        entries = NumberingImport.parse(capped);
                    } finally {
                        capped.close();
                    }
                    onNumberingParsed(entries);
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            numberingStatusView.setText("Could not read that file: "
                                    + e.getMessage() + ". Numbers are unchanged.");
                            appendLog("TV-number import failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private void onNumberingParsed(final List<NumberingImport.Entry> entries) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                final NumberingImport.MatchResult result =
                        NumberingImport.match(entries, channels);
                if (entries.isEmpty() || result.applied.isEmpty()) {
                    numberingStatusView.setText("That file had no channels matching "
                            + "this list (" + result.unmatchedCount + " unmatched). "
                            + "Numbers are unchanged. Export the playlist "
                            + certStore.playerDisplayName() + " itself uses.");
                    appendLog("TV-number import: no matches; numbers unchanged.");
                    return;
                }
                StringBuilder preview = new StringBuilder();
                preview.append(result.applied.size()).append(" channels matched, ")
                        .append(result.unmatchedCount).append(" in the file did not match "
                                + "this list, ").append(result.ambiguousNames.size())
                        .append(" ambiguous (left unchanged).");
                if (!result.duplicateNumbers.isEmpty()) {
                    preview.append(" Duplicate numbers in the file: ");
                    for (int i = 0; i < result.duplicateNumbers.size() && i < 5; i++) {
                        if (i > 0) {
                            preview.append(", ");
                        }
                        preview.append(result.duplicateNumbers.get(i));
                    }
                    preview.append(" — applying them as the file says; check the "
                            + "channels that share a number.");
                }
                if (!result.duplicateKeys.isEmpty()) {
                    preview.append(" ").append(result.duplicateKeys.size())
                            .append(" channel(s) appear more than once in the file — "
                            + "the first number wins for each.");
                }
                preview.append("\nExamples: ");
                for (int i = 0; i < result.applied.size() && i < 6; i++) {
                    NumberingImport.Applied a = result.applied.get(i);
                    Channel c = findChannel(a.key);
                    if (c != null) {
                        if (i > 0) {
                            preview.append("; ");
                        }
                        preview.append(c.name).append(" → ").append(a.number);
                    }
                }
                if (!result.ambiguousNames.isEmpty()) {
                    preview.append("\nAmbiguous (not applied): ");
                    for (int i = 0; i < result.ambiguousNames.size() && i < 5; i++) {
                        if (i > 0) {
                            preview.append(", ");
                        }
                        preview.append(result.ambiguousNames.get(i));
                    }
                    preview.append(". Long-press those rows to set numbers by hand.");
                }
                preview.append("\nThis only changes NUMBERS on this TV — the channel "
                        + "list itself is untouched, and your manual numbers still win. "
                        + "Whether the exported file matches the TV guide is unproven "
                        + "until you tap channels 1, 7 and 14.");
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Apply TV numbers?")
                        .setMessage(preview.toString())
                        .setPositiveButton("Apply numbers", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                Map<String, Integer> numbers =
                                        new LinkedHashMap<String, Integer>();
                                for (NumberingImport.Applied a : result.applied) {
                                    numbers.put(a.key, Integer.valueOf(a.number));
                                }
                                applyImportedNumbers(numbers, "Imported TV numbers");
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
    }

    private void showBulkRenumberDialog() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText("1");
        input.setTextColor(TEXT);
        input.setBackground(glass(GLASS_FILL, 16));
        input.setPadding(dp(14), dp(8), dp(14), dp(8));
        new AlertDialog.Builder(this)
                .setTitle("Bulk renumber")
                .setMessage("Numbers the whole " + currentListLabel + " list in order, "
                        + "starting at the number below, into the imported layer. "
                        + "Manual numbers still win. Undo restores the previous numbers.")
                .setView(input)
                .setPositiveButton("Apply", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int start = parseInt(input.getText().toString(), 1);
                        if (start < 1) {
                            start = 1;
                        }
                        Map<String, Integer> numbers = new LinkedHashMap<String, Integer>();
                        int assigned = 0;
                        for (Channel c : channels) {
                            int number = start + assigned;
                            if (number > NumberingMap.MAX_NUMBER) {
                                break;
                            }
                            numbers.put(c.overrideKey(), Integer.valueOf(number));
                            assigned++;
                        }
                        applyImportedNumbers(numbers, "Bulk renumber from " + start);
                        if (assigned < channels.size()) {
                            appendLog("Bulk renumber stopped at 9999 — "
                                    + (channels.size() - assigned)
                                    + " channels keep their old numbers.");
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Finds one channel by name: exact normalised match first,
     * else the single channel whose normalised name contains the
     * input (or vice versa). Null when none or several match. */
    private Channel findChannelByName(String input) {
        String wanted = NumberingImport.normalize(input);
        if (wanted.isEmpty()) {
            return null;
        }
        for (Channel c : channels) {
            if (NumberingImport.normalize(c.name).equals(wanted)) {
                return c;
            }
        }
        Channel found = null;
        for (Channel c : channels) {
            String n = NumberingImport.normalize(c.name);
            if (n.contains(wanted) || wanted.contains(n)) {
                if (found != null) {
                    return null;
                }
                found = c;
            }
        }
        return found;
    }

    private void showAnchorDialog() {
        LinearLayout view = vertical();
        view.setPadding(dp(8), dp(8), dp(8), dp(8));
        final EditText nameInput = new EditText(this);
        nameInput.setHint("Channel name, e.g. 7S Music");
        nameInput.setTextColor(TEXT);
        nameInput.setBackground(glass(GLASS_FILL, 16));
        nameInput.setPadding(dp(14), dp(8), dp(14), dp(8));
        view.addView(nameInput);
        final EditText numberInput = new EditText(this);
        numberInput.setHint("Number TiviMate shows, e.g. 1");
        numberInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        numberInput.setTextColor(TEXT);
        numberInput.setBackground(glass(GLASS_FILL, 16));
        numberInput.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams numParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        numParams.topMargin = dp(8);
        numberInput.setLayoutParams(numParams);
        view.addView(numberInput);
        new AlertDialog.Builder(this)
                .setTitle("Anchor one channel to the TV")
                .setMessage("Pick one channel you can see on the TV guide and type "
                        + "the number the TV shows for it. One anchor proves ONE "
                        + "mapping only — it never guesses the rest of the list.")
                .setView(view)
                .setPositiveButton("Preview", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Channel channel = findChannelByName(nameInput.getText().toString());
                        int tvNumber = parseInt(numberInput.getText().toString(), -1);
                        if (channel == null) {
                            appendLog("Anchor: no single channel matched that name — "
                                    + "type the full name from the list.");
                            numberingStatusView.setText("Anchor: no single channel matched "
                                    + "that name. Type the full name from the list.");
                            return;
                        }
                        if (!NumberingMap.isValidNumber(tvNumber)) {
                            appendLog("Anchor: use a TV number from 1 to 9999.");
                            numberingStatusView.setText("Anchor: use a TV number from 1 to 9999.");
                            return;
                        }
                        showAnchorPreview(channel, tvNumber);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAnchorPreview(final Channel channel, final int tvNumber) {
        final int current = effectiveNumber(channel);
        final int offset = tvNumber - current;
        String message = channel.name + ": " + current + " → " + tvNumber + " on the TV.\n\n"
                + "Set this channel only, or shift EVERY channel by "
                + (offset >= 0 ? "+" : "") + offset + "? A shift is only a preview "
                + "until you confirm it, and manual numbers still win afterwards.";
        new AlertDialog.Builder(this)
                .setTitle("Anchor preview")
                .setMessage(message)
                .setPositiveButton("This channel only", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        NumberingMap map = numberingMap();
                        certStore.saveNumberingUndo(activeProfileId(), map.encodeImported());
                        map.setImported(channel.overrideKey(), tvNumber);
                        saveNumberingMap();
                        rebuildChannelList();
                        refreshNumberingStatus();
                        appendLog(channel.name + ": TV number set to " + tvNumber
                                + " (imported layer; manual numbers still win).");
                    }
                })
                .setNeutralButton("Shift all by " + (offset >= 0 ? "+" : "") + offset,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                applyAnchorShift(offset);
                            }
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyAnchorShift(int offset) {
        Map<String, Integer> current = new LinkedHashMap<String, Integer>();
        for (Channel c : channels) {
            current.put(c.overrideKey(), Integer.valueOf(effectiveNumber(c)));
        }
        NumberingMap.ShiftPreview preview = NumberingMap.previewShift(current, offset);
        if (preview.blockedBelowOne) {
            appendLog("Shift refused: it would push a channel below 1. "
                    + "Set channels one by one, or import the TV playlist.");
            numberingStatusView.setText("Shift refused: a channel would go below 1. "
                    + "Set numbers one by one, or import the TV playlist.");
            return;
        }
        final Map<String, Integer> shifted = preview.numbers;
        if (preview.duplicateCount > 0) {
            new AlertDialog.Builder(this)
                    .setTitle("Shift creates duplicates")
                    .setMessage("Shifting by " + offset + " gives " + preview.duplicateCount
                            + " channels the same number as another. Apply anyway and "
                            + "fix the clashes by long-pressing rows?")
                    .setPositiveButton("Apply anyway", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            applyImportedNumbers(shifted, "Anchor shift " + offset);
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        applyImportedNumbers(shifted, "Anchor shift " + offset);
    }

    private void onUndoNumberingClicked() {
        String snapshot = certStore.numberingUndoFor(activeProfileId());
        if (snapshot == null || snapshot.isEmpty()) {
            numberingStatusView.setText("Nothing to undo — no import, bulk renumber, "
                    + "or shift has been applied on this TV yet.");
            appendLog("Undo: nothing to undo on this TV.");
            return;
        }
        NumberingMap map = numberingMap();
        map.restoreImported(snapshot);
        saveNumberingMap();
        certStore.clearNumberingUndo(activeProfileId());
        rebuildChannelList();
        refreshNumberingStatus();
        appendLog("Undid the last numbering import — previous imported numbers restored. "
                + "Manual numbers were never touched.");
    }

    private void onResetAllNumbersClicked() {
        new AlertDialog.Builder(this)
                .setTitle("Reset all numbers?")
                .setMessage("Every channel on this TV goes back to playlist order. "
                        + "This clears manual AND imported numbers for this TV. "
                        + "The channel list itself is untouched.")
                .setPositiveButton("Reset all", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        NumberingMap map = numberingMap();
                        map.clearAll();
                        for (Channel c : channels) {
                            certStore.clearNumberOverride(c.overrideKey());
                        }
                        saveNumberingMap();
                        certStore.clearNumberingUndo(activeProfileId());
                        rebuildChannelList();
                        refreshNumberingStatus();
                        appendLog("All numbers reset to playlist order on this TV.");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------------
    // Update IP (S5): an address change is not a re-pair. The
    // pairing (pinned fingerprint) is preserved; only the stored
    // address moves, then the app reconnects.
    // ------------------------------------------------------------------

    private void showUpdateIpDialog(final TvProfiles.Profile profile) {
        final EditText input = new EditText(this);
        input.setText(profile.ip);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextColor(TEXT);
        input.setBackground(glass(GLASS_FILL, 16));
        input.setPadding(dp(14), dp(8), dp(14), dp(8));
        new AlertDialog.Builder(this)
                .setTitle("Update IP for " + profile.name)
                .setMessage("The TV moved to a new address. The pairing stays — "
                        + "only the address changes, and no TV code is needed. "
                        + "Find the new IP in the TV's Settings → Network.")
                .setView(input)
                .setPositiveButton("Update IP", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String ip = input.getText().toString().trim();
                        if (!isValidIpv4(ip)) {
                            appendLog("That doesn't look like an IP address (four numbers "
                                    + "with dots, e.g. 192.168.1.4) — nothing changed.");
                            return;
                        }
                        updateProfileIp(profile, ip);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static boolean isValidIpv4(String ip) {
        if (ip == null) {
            return false;
        }
        String[] parts = ip.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) {
                return false;
            }
            try {
                int v = Integer.parseInt(part);
                if (v < 0 || v > 255) {
                    return false;
                }
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return true;
    }

    private void updateProfileIp(TvProfiles.Profile profile, String ip) {
        boolean wasActive = certStore.activeProfile() != null
                && certStore.activeProfile().id.equals(profile.id);
        certStore.updateProfileAddress(profile.id, ip);
        if (wasActive) {
            if (ipEdit != null) {
                ipEdit.setText(ip);
            }
            userRequestedDisconnect = false;
            client.disconnect();
            connected = false;
            keysReady = false;
            client.connectCommand(ip, certStore.commandPort(), certStore.pinnedFingerprint());
            appendLog(profile.name + ": IP updated to " + ip + " — reconnecting with the "
                    + "saved pairing (no code needed).");
        } else {
            appendLog(profile.name + ": IP updated to " + ip + ". It will be used when "
                    + "you switch to this TV.");
        }
        refreshStatusCard();
    }

    // ------------------------------------------------------------------
    // v1.8.0: find the TV by name (mDNS auto-discovery)
    // ------------------------------------------------------------------

    /** Starts a bounded discovery run. autoResolve=true is the
     * launch / reconnect path: it only cares about the one stored
     * TV and falls back to the stored IP. autoResolve=false is the
     * manual "Find TVs" tap: every TV found is listed for the
     * user to pick. A run already in progress is left alone. */
    private void startTvDiscovery(final boolean autoResolve) {
        if (discovering) {
            return;
        }
        discovering = true;
        discoveryAutoResolve = autoResolve;
        discoveredTvs.clear();
        refreshDiscoveryList();
        if (tvDiscovery == null) {
            tvDiscovery = new TvDiscovery(this, new TvDiscovery.Listener() {
                @Override
                public void onTvFound(final String serviceName, final String ip,
                                      final int port) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            onDiscoveredTv(new DiscoveryMatch.Discovered(
                                    serviceName, ip, port));
                        }
                    });
                }

                @Override
                public void onTvLost(final String serviceName) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (discoveredTvs.remove(serviceName) != null) {
                                refreshDiscoveryList();
                            }
                        }
                    });
                }

                @Override
                public void onDiscoveryFailed(final String reason) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            stopTvDiscovery();
                            if (discoveryResolveOnly) {
                                // v2.0.9: the search could not run at
                                // all — fall back to the saved address.
                                appendLog("TV search failed: " + reason
                                        + " — trying the saved address.");
                                consumeResolveAction();
                                return;
                            }
                            if (discoveryNoteView != null) {
                                discoveryNoteView.setText(reason
                                        + " You can still type the IP below.");
                            }
                            appendLog("TV search failed: " + reason);
                            refreshStatusCard();
                        }
                    });
                }
            });
        }
        if (!autoResolve && discoveryNoteView != null) {
            discoveryNoteView.setText("Searching the Wi-Fi for TVs…");
        }
        if (findTvsButton != null) {
            findTvsButton.setEnabled(false);
        }
        tvDiscovery.start();
        final long timeoutMs = autoResolve ? AUTO_DISCOVERY_TIMEOUT_MS
                : MANUAL_DISCOVERY_TIMEOUT_MS;
        discoveryTimeoutRunnable = new Runnable() {
            @Override
            public void run() {
                onDiscoveryTimeout(autoResolve);
            }
        };
        mainHandler.postDelayed(discoveryTimeoutRunnable, timeoutMs);
    }

    /** Stops a discovery run and releases the multicast lock.
     * Safe to call twice or when never started. */
    private void stopTvDiscovery() {
        discovering = false;
        discoveryAutoResolve = false;
        if (discoveryTimeoutRunnable != null) {
            mainHandler.removeCallbacks(discoveryTimeoutRunnable);
            discoveryTimeoutRunnable = null;
        }
        if (tvDiscovery != null) {
            tvDiscovery.stop();
        }
        if (findTvsButton != null) {
            findTvsButton.setEnabled(true);
        }
    }

    /** v2.0.9: resolve the active TV by its announced name, then
     * run {@code after} — with the fresh address when the TV
     * answers from a new IP, with the saved address when the
     * name is not found in time. The Wi-Fi connect paths already
     * resolve first (launch auto-resolve, reconnect, Reconnect
     * button); the Mirror tab was the one connect that used the
     * saved IP directly, and the 8 Nov 2026 DHCP churn (stick
     * 192.168.1.4 → 192.168.1.8) broke it. This never connects
     * the Wi-Fi client itself — it only finds the address.
     * When no name is stored, or a search is already running,
     * the action runs at once with the saved address. */
    private void startAddressResolution(final Runnable after) {
        TvProfiles.Profile active = certStore.activeProfile();
        if (active == null || active.serviceName.isEmpty() || discovering) {
            after.run();
            return;
        }
        discoveryResolveOnly = true;
        pendingResolveAction = after;
        appendLog("Finding " + active.serviceName + " on the Wi-Fi…");
        startTvDiscovery(false);
    }

    /** Runs the pending resolve-only action once and clears it.
     * Called when the TV is found (address applied first) or on
     * timeout / discovery failure (saved address). Never throws
     * when nothing is pending. */
    private void consumeResolveAction() {
        if (!discoveryResolveOnly) {
            return;
        }
        discoveryResolveOnly = false;
        Runnable action = pendingResolveAction;
        pendingResolveAction = null;
        if (action != null) {
            action.run();
        }
    }

    private void onDiscoveryTimeout(boolean autoResolve) {
        if (!discovering) {
            return;
        }
        stopTvDiscovery();
        if (discoveryResolveOnly) {
            // v2.0.9: the TV did not answer by name in time — the
            // pending action runs with the saved address instead
            // of waiting any longer.
            TvProfiles.Profile active = certStore.activeProfile();
            appendLog("TV not found by name in time — trying the saved address "
                    + (active == null ? "" : active.ip) + ".");
            if (mirrorSessionWanted && mirrorStatusView != null && active != null) {
                String tvName = active.name != null && !active.name.isEmpty()
                        ? active.name : active.serviceName;
                mirrorStatusView.setText(MirrorDiagnosis.resolutionFallbackText(tvName, active.ip));
            }
            consumeResolveAction();
            return;
        }
        if (autoResolve) {
            // The stored TV did not answer by name in time — fall
            // back to the stored IP (the pre-v1.8.0 behaviour).
            appendLog("TV not found by name in time — using the saved address "
                    + certStore.lastIp() + ".");
            connectToStoredIp();
            return;
        }
        if (discoveredTvs.isEmpty()) {
            if (discoveryNoteView != null) {
                discoveryNoteView.setText("No TV found on this Wi-Fi. Check the TV is on "
                        + "and on the same Wi-Fi as the phone (not a guest network), "
                        + "then tap Find TVs again. You can still type the IP below.");
            }
            appendLog("TV search found nothing on this Wi-Fi.");
        } else if (discoveryNoteView != null) {
            discoveryNoteView.setText("Tap a TV name to connect. Only the TVs above were found.");
        }
        refreshDiscoveryList();
        refreshStatusCard();
    }

    /** One discovery hit. In auto-resolve mode only the stored
     * TV matters; in manual mode every hit is listed, and a
     * matched saved TV's address is updated right away (the
     * pairing is untouched — only the address moves). */
    private void onDiscoveredTv(DiscoveryMatch.Discovered found) {
        if (!discovering) {
            return;
        }
        discoveredTvs.put(found.serviceName, found);
        if (discoveryAutoResolve) {
            TvProfiles.Profile active = certStore.activeProfile();
            if (active != null && !active.serviceName.isEmpty()
                    && found.serviceName.equals(active.serviceName)) {
                stopTvDiscovery();
                DiscoveryMatch.Result result =
                        DiscoveryMatch.match(certStore.profiles(), found);
                if (result.outcome == DiscoveryMatch.Outcome.MATCHED_PAIRED) {
                    if (result.ipChanged) {
                        certStore.updateProfileAddress(active.id, found.ip);
                        appendLog("Found " + found.serviceName + " at " + found.ip
                                + " (it moved) — reconnecting with the saved pairing.");
                    } else {
                        appendLog("Found " + found.serviceName + " at " + found.ip + ".");
                    }
                    if (ipEdit != null) {
                        ipEdit.setText(found.ip);
                    }
                    userRequestedDisconnect = false;
                    client.connectCommand(found.ip, active.commandPort, active.fingerprint);
                } else {
                    // The stored name answered but the pairing
                    // state changed underneath — fall back honestly.
                    connectToStoredIp();
                }
            }
            return;
        }
        DiscoveryMatch.Result result = DiscoveryMatch.match(certStore.profiles(), found);
        if ((result.outcome == DiscoveryMatch.Outcome.MATCHED_PAIRED
                || result.outcome == DiscoveryMatch.Outcome.MATCHED_UNPAIRED)
                && result.ipChanged && result.profile != null) {
            certStore.updateProfileAddress(result.profile.id, found.ip);
            appendLog("Found " + found.serviceName + " at " + found.ip
                    + " (it moved) — address updated, pairing kept.");
        }
        // v2.0.9: resolve-only mode — the active TV answered, so
        // the address is fresh (updated above when it moved) and
        // the pending action runs now instead of waiting out the
        // search timeout.
        if (discoveryResolveOnly) {
            TvProfiles.Profile active = certStore.activeProfile();
            if (active != null && found.serviceName.equals(active.serviceName)
                    && (result.outcome == DiscoveryMatch.Outcome.MATCHED_PAIRED
                            || result.outcome == DiscoveryMatch.Outcome.MATCHED_UNPAIRED)) {
                stopTvDiscovery();
                appendLog("Found " + found.serviceName + " at " + found.ip + ".");
                consumeResolveAction();
                return;
            }
        }
        refreshDiscoveryList();
        refreshStatusCard();
    }

    /** Rebuilds the manual discovery list: one row per TV found,
     * name first, with a Connect / Use-this-TV button. Empty when
     * nothing is being searched and nothing was found. */
    private void refreshDiscoveryList() {
        if (discoveryListView == null) {
            return;
        }
        discoveryListView.removeAllViews();
        if (!discovering && discoveredTvs.isEmpty()) {
            return;
        }
        for (final DiscoveryMatch.Discovered found : discoveredTvs.values()) {
            DiscoveryMatch.Result result = DiscoveryMatch.match(certStore.profiles(), found);
            LinearLayout row = horizontal();
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = dp(8);
            row.setLayoutParams(rowParams);
            TextView info = new TextView(this);
            String state;
            if (result.outcome == DiscoveryMatch.Outcome.MATCHED_PAIRED) {
                state = "Paired · " + found.ip;
            } else if (result.outcome == DiscoveryMatch.Outcome.MATCHED_UNPAIRED) {
                state = "Found · " + found.ip + " · not paired yet";
            } else {
                state = "Found · " + found.ip + " · new TV";
            }
            info.setText(found.serviceName + "\n" + state);
            info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            info.setTextColor(TEXT);
            info.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(info);
            Button connectButton = makeButton(
                    result.outcome == DiscoveryMatch.Outcome.MATCHED_PAIRED
                            ? "Connect" : "Use this TV",
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            pressFeedback(v);
                            onDiscoveredTvTapped(found);
                        }
                    });
            row.addView(connectButton);
            discoveryListView.addView(row);
        }
    }

    /** The user tapped a discovered TV. A saved paired TV
     * connects with its pairing (address updated first when it
     * moved); a saved unpaired TV is made active for pairing; a
     * new TV is added for pairing. When exactly one saved TV
     * exists with no stored name and exactly one TV was found,
     * the user is asked whether the found name IS that TV, so a
     * v1.7.0 pairing can be linked by name instead of doubled.
     * v2.1.9: when that single-link offer cannot fire (several
     * TVs saved), any saved profile with no stored name is offered
     * instead — one candidate as a Yes/No dialog, several as a
     * pick list — so the stick is no longer forced into a fresh
     * pairing. */
    private void onDiscoveredTvTapped(final DiscoveryMatch.Discovered found) {
        DiscoveryMatch.Result result = DiscoveryMatch.match(certStore.profiles(), found);
        // v2.0.6 crash-capture: tap entry — if the app dies after
        // this line, the next launch's log shows exactly which tap.
        appendLog("Tap: " + found.serviceName + " (" + found.ip + ") — match " + result.outcome + ".");
        switch (result.outcome) {
            case MATCHED_PAIRED: {
                final TvProfiles.Profile profile = result.profile;
                if (result.ipChanged) {
                    certStore.updateProfileAddress(profile.id, found.ip);
                }
                if (ipEdit != null) {
                    ipEdit.setText(found.ip);
                }
                stopTvDiscovery();
                if (certStore.activeProfile() == null
                        || !certStore.activeProfile().id.equals(profile.id)) {
                    switchProfile(profile.id);
                } else {
                    userRequestedDisconnect = false;
                    // v2.0.6 (audit 2, Finding 5): this disconnect is
                    // part of the tap's reconnect, not a drop — the
                    // old session's onDisconnected must not arm a
                    // reconnect timer for it.
                    suppressNextReconnect = true;
                    client.disconnect();
                    connected = false;
                    keysReady = false;
                    client.connectCommand(found.ip, profile.commandPort, profile.fingerprint);
                    appendLog("Connecting to " + found.serviceName + " (" + found.ip
                            + ") with the saved pairing.");
                }
                refreshStatusCard();
                return;
            }
            case MATCHED_UNPAIRED: {
                final TvProfiles.Profile profile = result.profile;
                if (result.ipChanged) {
                    certStore.updateProfileAddress(profile.id, found.ip);
                }
                stopTvDiscovery();
                if (certStore.activeProfile() == null
                        || !certStore.activeProfile().id.equals(profile.id)) {
                    switchProfile(profile.id);
                }
                if (ipEdit != null) {
                    ipEdit.setText(found.ip);
                }
                appendLog("Found " + found.serviceName + " at " + found.ip
                        + " — pair with the 6-character code shown on the TV.");
                refreshStatusCard();
                return;
            }
            case NEW_TV: {
                if (DiscoveryMatch.canOfferSingleLink(certStore.profiles(),
                        discoveredTvs.size())) {
                    final TvProfiles.Profile only = certStore.profiles().all().get(0);
                    new AlertDialog.Builder(this)
                            .setTitle("Link this TV by name?")
                            .setMessage("Found \"" + found.serviceName + "\" at " + found.ip
                                    + ". Is this your saved TV (" + only.name + ")? "
                                    + "Linking it means the app will find this TV by name "
                                    + "from now on — no IP typing, and the pairing stays.")
                            .setPositiveButton("Yes, link it",
                                    new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            linkDiscoveredTvToProfile(found, only);
                                        }
                                    })
                            .setNegativeButton("No, it's a new TV",
                                    new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            addDiscoveredTv(found);
                                        }
                                    })
                            .show();
                    return;
                }
                // v2.1.9: the single-link offer above only fires with
                // exactly one saved TV AND exactly one discovered TV.
                // With two TVs saved it never fired, so the stick was
                // added as a NEW unpaired TV and a fresh pairing was
                // forced. Offer the link for any saved profile with no
                // stored name instead — the user picks, never the app.
                java.util.List<TvProfiles.Profile> candidates =
                        DiscoveryMatch.linkCandidates(certStore.profiles());
                if (!candidates.isEmpty()) {
                    if (candidates.size() == 1) {
                        final TvProfiles.Profile candidate = candidates.get(0);
                        new AlertDialog.Builder(this)
                                .setTitle("Link this TV by name?")
                                .setMessage("Found \"" + found.serviceName + "\" at " + found.ip
                                        + ". Is this your saved TV (" + candidate.name + ")? "
                                        + "Linking it means the app will find this TV by name "
                                        + "from now on — no IP typing, and the pairing stays.")
                                .setPositiveButton("Yes, link it",
                                        new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                linkDiscoveredTvToProfile(found, candidate);
                                            }
                                        })
                                .setNegativeButton("No, it's a new TV",
                                        new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                addDiscoveredTv(found);
                                            }
                                        })
                                .show();
                    } else {
                        final String[] names = new String[candidates.size()];
                        for (int i = 0; i < candidates.size(); i++) {
                            TvProfiles.Profile c = candidates.get(i);
                            names[i] = c.name + " (" + c.ip + ")";
                        }
                        new AlertDialog.Builder(this)
                                .setTitle("Is this one of your saved TVs?")
                                .setMessage("Found \"" + found.serviceName + "\" at " + found.ip
                                        + ". Pick the saved TV it is — or tap \"It's a new TV\" "
                                        + "to add it separately. Linking keeps the pairing.")
                                .setItems(names, new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        linkDiscoveredTvToProfile(found, candidates.get(which));
                                    }
                                })
                                .setNegativeButton("It's a new TV",
                                        new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                addDiscoveredTv(found);
                                            }
                                        })
                                .show();
                    }
                    return;
                }
                addDiscoveredTv(found);
                return;
            }
            default: {
                appendLog("That TV could not be used — its name or address was blank.");
                return;
            }
        }
    }

    /** v2.1.9: links a discovered TV to a saved profile that has
     * no stored service name (paired before v1.8.0). Records the
     * discovered name, moves the address when it changed, and
     * connects with the saved pairing when the profile is paired.
     * Called only from a dialog the user tapped — never automatic.
     * (The body is the v1.8.0 Yes-link branch, shared so the
     * single-link and the multi-candidate offers behave alike.) */
    private void linkDiscoveredTvToProfile(final DiscoveryMatch.Discovered found,
                                           final TvProfiles.Profile profile) {
        // v2.0.6 crash-capture: dialog result.
        appendLog("Tap: linking " + found.serviceName + " to the saved TV.");
        certStore.updateProfileServiceName(profile.id, found.serviceName);
        if (!found.ip.equals(profile.ip)) {
            certStore.updateProfileAddress(profile.id, found.ip);
        }
        stopTvDiscovery();
        if (ipEdit != null) {
            ipEdit.setText(found.ip);
        }
        appendLog("Linked " + profile.name + " to \"" + found.serviceName + "\" (" + found.ip + ").");
        if (profile.paired) {
            userRequestedDisconnect = false;
            // v2.0.6 (audit 2, Finding 5): this disconnect is part
            // of the link's reconnect, not a drop.
            suppressNextReconnect = true;
            client.disconnect();
            connected = false;
            keysReady = false;
            client.connectCommand(found.ip, profile.commandPort, profile.fingerprint);
        }
        refreshStatusCard();
    }

    /** Adds a newly discovered TV as an unpaired profile (its
     * announced name recorded) and makes it active for pairing. */
    private void addDiscoveredTv(DiscoveryMatch.Discovered found) {
        // v2.0.6 crash-capture: tap-path entry.
        appendLog("Tap: adding " + found.serviceName + " (" + found.ip + ") as a new TV.");
        stopTvDiscovery();
        TvProfiles.Profile added = certStore.addDiscoveredProfile(found.serviceName,
                found.serviceName, found.ip,
                TvDiscovery.PAIRING_PORT, TvDiscovery.REMOTE_PORT);
        // The new TV's numbering map must not inherit the old
        // TV's, same as a profile switch.
        numberingMap = null;
        numberingMapProfileId = null;
        pendingChannelQueued = false;
        rebuildChannelList();
        refreshNumberingStatus();
        if (ipEdit != null) {
            ipEdit.setText(found.ip);
        }
        if (pairPortEdit != null) {
            pairPortEdit.setText(String.valueOf(added.pairingPort));
        }
        if (cmdPortEdit != null) {
            cmdPortEdit.setText(String.valueOf(added.commandPort));
        }
        appendLog("Found \"" + found.serviceName + "\" at " + found.ip
                + " — added as a new TV. Pair with the 6-character code shown on the TV.");
        refreshStatusCard();
    }

    private void showNumberEditDialog(final Channel channel) {
        final String player = certStore.playerDisplayName();
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(effectiveNumber(channel)));
        input.setTextColor(TEXT);
        input.setBackground(glass(GLASS_FILL, 16));
        input.setPadding(dp(14), dp(8), dp(14), dp(8));
        new AlertDialog.Builder(this)
                .setTitle(player + " number for " + channel.name)
                .setMessage("This number is what " + player + " uses for the channel. "
                        + "It must match " + player + "'s playlist order. The number is "
                        + "kept on this TV only — use Import / Anchor on the Channels "
                        + "page to set many at once.")
                .setView(input)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            int number = Integer.parseInt(input.getText().toString().trim());
                            if (number < 1 || number > NumberingMap.MAX_NUMBER) {
                                throw new NumberFormatException();
                            }
                            numberingMap().setOverride(channel.overrideKey(), number);
                            saveNumberingMap();
                            appendLog(channel.name + ": " + player + " number set to " + number
                                    + " on this TV. It wins over imported numbers.");
                            rebuildChannelList();
                            refreshNumberingStatus();
                        } catch (NumberFormatException e) {
                            appendLog("Invalid number — use 1 to 9999.");
                        }
                    }
                })
                .setNeutralButton("Reset to playlist number", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        numberingMap().clearOverride(channel.overrideKey());
                        saveNumberingMap();
                        appendLog(channel.name + ": number reset to "
                                + channel.seedNumber);
                        rebuildChannelList();
                        refreshNumberingStatus();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------------
    // Settings card
    // ------------------------------------------------------------------

    private void buildSettingsCard(LinearLayout root) {
        LinearLayout card = card();
        card.addView(cardTitle("Settings"));

        // ---- Player choice ----
        card.addView(section("Player"));
        LinearLayout playerRow = horizontal();
        LinearLayout.LayoutParams playerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        playerParams.topMargin = dp(6);
        playerRow.setLayoutParams(playerParams);
        tivimateButton = optionButton("TiviMate", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                selectPlayer(CertStore.PLAYER_TIVIMATE);
            }
        });
        tivimateButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        playerRow.addView(tivimateButton);
        owntvButton = optionButton("OwnTV", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                selectPlayer(CertStore.PLAYER_OWNTV);
            }
        });
        LinearLayout.LayoutParams owntvParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        owntvParams.leftMargin = dp(8);
        owntvButton.setLayoutParams(owntvParams);
        playerRow.addView(owntvButton);
        card.addView(playerRow);
        playerNote = note("");
        card.addView(playerNote);
        openPlayerButton = primaryButton("Open " + certStore.playerDisplayName() + " now",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        saveSettings();
                        onOpenPlayerClicked();
                    }
                });
        LinearLayout.LayoutParams openNowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        openNowParams.topMargin = dp(6);
        openPlayerButton.setLayoutParams(openNowParams);
        card.addView(openPlayerButton);
        // Per-player "open before switching" (v1.5.0 audit fix):
        // one toggle, showing the CURRENT player's stored value.
        openBeforeSwitchButton = makeButton("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                String player = certStore.player();
                boolean nowOn = !certStore.openPlayerBeforeSwitch(player);
                certStore.setOpenPlayerBeforeSwitch(player, nowOn);
                refreshOpenBeforeSwitchButton();
                appendLog(certStore.playerDisplayName() + ": \"open before switching\" "
                        + (nowOn
                                ? "ON — channel taps open the player first, then send digits."
                                : "OFF — channel taps send digits only; open the player by hand first."));
            }
        });
        LinearLayout.LayoutParams openBeforeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        openBeforeParams.topMargin = dp(6);
        openBeforeSwitchButton.setLayoutParams(openBeforeParams);
        card.addView(openBeforeSwitchButton);
        refreshPlayerButtons();

        // v2.1.1: Channel list — the switcher moved here from
        // the channel screen (the screen is header + list only
        // now). Tap cycles Curated 65 → India full → Imported.
        card.addView(section("Channel list"));
        channelListButton = makeButton("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                cycleChannelList();
                refreshChannelListButton();
            }
        });
        LinearLayout.LayoutParams channelListParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        channelListParams.topMargin = dp(6);
        channelListButton.setLayoutParams(channelListParams);
        card.addView(channelListButton);
        refreshChannelListButton();

        // v2.0.8: App shortcuts — the five tiles moved here from
        // the Remote tab, each now with its NAME under it (the
        // Remote tiles were icon-only). Tap opens the app; long-
        // press edits the shortcut.
        card.addView(section("App shortcuts"));
        LinearLayout shortcutRow = horizontal();
        LinearLayout.LayoutParams shortcutRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shortcutRowParams.topMargin = dp(6);
        shortcutRow.setLayoutParams(shortcutRowParams);
        for (final ShortcutSlots.Slot slot : ShortcutSlots.tiles()) {
            final GlyphView tile = new GlyphView(slot);
            tile.setMinimumHeight(dp(52));
            rippleForeground(tile);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pressFeedback(v);
                    onShortcutTileClicked(slot);
                }
            });
            tile.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    // The tile is already in Settings — its link
                    // and package are edited in the "App shortcuts"
                    // fields just below this row.
                    appendLog(slot.name + ": long-press — edit its link and package below.");
                    showChannelHud(slot.name + ": edit the link and package below.");
                    return true;
                }
            });
            LinearLayout.LayoutParams tileWrapParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tileWrapParams.rightMargin = dp(6);
            shortcutRow.addView(labelledControl(tile, slot.name, tileWrapParams, -1, 52));
        }
        // No trailing margin on the last tile.
        View lastShortcut = shortcutRow.getChildAt(shortcutRow.getChildCount() - 1);
        if (lastShortcut != null) {
            LinearLayout.LayoutParams lastParams =
                    (LinearLayout.LayoutParams) lastShortcut.getLayoutParams();
            lastParams.rightMargin = 0;
            lastShortcut.setLayoutParams(lastParams);
        }
        card.addView(shortcutRow);

        // ---- Back-first experiment (v1.6.0, S1) ----
        card.addView(section("Text field"));
        backFirstToggleButton = makeButton("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                boolean nowOn = !certStore.backFirstEnabled();
                certStore.setBackFirstEnabled(nowOn);
                backGate.setEnabled(nowOn);
                refreshBackFirstToggle();
                appendLog("Back-first experiment " + (nowOn ? "ON" : "OFF")
                        + " — one Back before digits, only on a fresh TiviMate "
                        + "text-field report. Whether Back leaves All Channels "
                        + "is still the home-test question.");
            }
        });
        LinearLayout.LayoutParams backFirstParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        backFirstParams.topMargin = dp(6);
        backFirstToggleButton.setLayoutParams(backFirstParams);
        card.addView(backFirstToggleButton);
        card.addView(note("Experiment: when the TV reports a text box open in TiviMate, "
                + "one Back is sent before the channel digits — once per report, never "
                + "repeated. If Back leaves the channel list, turn this off and report it."));
        refreshBackFirstToggle();

        // ---- OwnTV launch (v1.4.2) ----
        card.addView(section("OwnTV launch"));
        card.addView(note("Launch stays OFF: the bare-package value reset the connection on 30 Oct 2026. See Help."));
        owntvLaunchToggleButton = makeButton("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                boolean nowOn = !certStore.owntvLaunchEnabled();
                certStore.setOwntvLaunchEnabled(nowOn);
                refreshOwntvLaunchToggle();
                appendLog("OwnTV launch " + (nowOn ? "turned ON (unproven value — test it)." : "turned OFF (open-by-hand mode)."));
            }
        });
        LinearLayout.LayoutParams owntvToggleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        owntvToggleParams.topMargin = dp(6);
        owntvLaunchToggleButton.setLayoutParams(owntvToggleParams);
        card.addView(owntvLaunchToggleButton);
        owntvLaunchValueEdit = makeEdit(ShortcutSlots.OWNTV_LAUNCH_CANDIDATE, InputType.TYPE_CLASS_TEXT);
        owntvLaunchValueEdit.setText(certStore.owntvLaunchValue());
        card.addView(owntvLaunchValueEdit);
        card.addView(note("UNPROVEN candidate value (intent: form, v2.1.7). The TV's remote service may or may not resolve intent: URIs — the home test decides. See Help."));
        refreshOwntvLaunchToggle();

        // ---- App shortcuts (editable slots, v1.4.2) ----
        card.addView(section("App shortcuts"));
        card.addView(note("Tiles are pictures only. Link = what the TV opens; package = reference only. "
                + "CocoFlix ships empty — see Help. Only YouTube and SmartTube Beta are "
                + "home-verified as opening on this TV; the rest are not verified on this TV "
                + "(see Details after tapping). A successful send is not launch confirmation."));
        for (final ShortcutSlots.Slot slot : ShortcutSlots.all()) {
            card.addView(label(slot.name + (slot.tile ? " (tile)" : "")));
            EditText linkEdit = makeEdit("Launch link", InputType.TYPE_CLASS_TEXT);
            linkEdit.setText(certStore.shortcutLink(slot.id, slot.defaultLink));
            card.addView(linkEdit);
            slotLinkEdits.put(slot.id, linkEdit);
            EditText pkgEdit = makeEdit("Package name (reference only)", InputType.TYPE_CLASS_TEXT);
            pkgEdit.setText(certStore.shortcutPackage(slot.id, slot.packageName));
            card.addView(pkgEdit);
            slotPackageEdits.put(slot.id, pkgEdit);
            if (ShortcutSlots.SMARTTUBE_BETA.equals(slot.id)) {
                Button stableButton = makeButton("Use SmartTube Stable package instead",
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                EditText pkg = slotPackageEdits.get(ShortcutSlots.SMARTTUBE_BETA);
                                if (pkg != null) {
                                    pkg.setText(ShortcutSlots.SMARTTUBE_STABLE_PACKAGE);
                                }
                                appendLog("SmartTube slot package set to Stable ("
                                        + ShortcutSlots.SMARTTUBE_STABLE_PACKAGE + "). Save settings to keep it.");
                            }
                        });
                card.addView(stableButton);
            }
        }

        // ---- Playlist import ----
        card.addView(section("Import playlist"));
        card.addView(note("Imported channels replace the list. Numbers are the playlist's "
                + "file order, 1-based. Favourites, recents, and number changes keep working."));
        playlistUrlEdit = makeEdit("Paste an M3U link, e.g. https://…/in.m3u",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        String savedUrl = certStore.playlistUrl();
        if (!savedUrl.isEmpty()) {
            playlistUrlEdit.setText(savedUrl);
        }
        card.addView(playlistUrlEdit);
        Button downloadButton = primaryButton("Download & import", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onImportUrlClicked();
            }
        });
        LinearLayout.LayoutParams downloadParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        downloadParams.topMargin = dp(8);
        downloadButton.setLayoutParams(downloadParams);
        card.addView(downloadButton);
        Button chooseFileButton = makeButton("Choose .m3u file on this phone",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("*/*");
                        startActivityForResult(intent, IMPORT_REQUEST_CODE);
                    }
                });
        LinearLayout.LayoutParams chooseParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chooseParams.topMargin = dp(8);
        chooseFileButton.setLayoutParams(chooseParams);
        card.addView(chooseFileButton);
        importCancelButton = makeButton("Cancel import", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                importCancelled = true;
                importStatusView.setText("Cancelling…");
            }
        });
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelParams.topMargin = dp(8);
        importCancelButton.setLayoutParams(cancelParams);
        importCancelButton.setVisibility(View.GONE);
        card.addView(importCancelButton);
        importStatusView = note("");
        LinearLayout.LayoutParams importStatusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        importStatusParams.topMargin = dp(8);
        importStatusView.setLayoutParams(importStatusParams);
        card.addView(importStatusView);
        Button restoreButton = makeButton("Restore curated 65 channels",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        certStore.clearImportedChannels();
                        certStore.setListSource(CertStore.LIST_CURATED);
                        reloadChannels();
                        importStatusView.setText("Back to the curated 65 channels.");
                        appendLog("Imported playlist cleared; restored the curated 65 channels.");
                    }
                });
        LinearLayout.LayoutParams restoreParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        restoreParams.topMargin = dp(8);
        restoreButton.setLayoutParams(restoreParams);
        card.addView(restoreButton);

        // ---- Timings ----
        card.addView(section("Timings"));
        launchDelayLabel = label("Launch wait: " + currentLaunchDelayMs + " ms");
        card.addView(launchDelayLabel);
        launchDelaySeek = new SeekBar(this);
        launchDelaySeek.setMax(55);
        launchDelaySeek.setProgress(launchProgress(currentLaunchDelayMs));
        tintSeekBar(launchDelaySeek);
        launchDelaySeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                currentLaunchDelayMs = 500L + (long) progress * 100L;
                launchDelayLabel.setText("Launch wait: " + currentLaunchDelayMs + " ms");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                certStore.setTimings(currentLaunchDelayMs, currentDigitGapMs);
            }
        });
        card.addView(launchDelaySeek);
        digitGapLabel = label("Digit gap: " + currentDigitGapMs + " ms");
        card.addView(digitGapLabel);
        digitGapSeek = new SeekBar(this);
        digitGapSeek.setMax(95);
        digitGapSeek.setProgress(digitProgress(currentDigitGapMs));
        tintSeekBar(digitGapSeek);
        digitGapSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                currentDigitGapMs = 50L + (long) progress * 10L;
                digitGapLabel.setText("Digit gap: " + currentDigitGapMs + " ms");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                certStore.setTimings(currentLaunchDelayMs, currentDigitGapMs);
            }
        });
        card.addView(digitGapSeek);
        card.addView(note("Tune both at home until switching is reliable."));
        Button resetButton = makeButton("Reset to defaults", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentLaunchDelayMs = DEFAULT_LAUNCH_DELAY_MS;
                currentDigitGapMs = DEFAULT_DIGIT_GAP_MS;
                certStore.setTimings(currentLaunchDelayMs, currentDigitGapMs);
                launchDelaySeek.setProgress(launchProgress(currentLaunchDelayMs));
                digitGapSeek.setProgress(digitProgress(currentDigitGapMs));
                launchDelayLabel.setText("Launch wait: " + currentLaunchDelayMs + " ms");
                digitGapLabel.setText("Digit gap: " + currentDigitGapMs + " ms");
                appendLog("Timings reset: launch wait 2500 ms, digit gap 200 ms.");
            }
        });
        card.addView(resetButton);

        // ---- TiviMate launch link (its own editable value, equal
        // to OwnTV's above) ----
        card.addView(section("TiviMate launch link"));
        appLinkEdit = makeEdit("ar.tvplayer.tv", InputType.TYPE_CLASS_TEXT);
        appLinkEdit.setText(certStore.appLink());
        card.addView(appLinkEdit);
        card.addView(note("Edited values are never reset by picking a player. If TiviMate won't open, open it by hand first (All Channels)."));

        // ---- Voice search (v1.7.0, S3) ----
        card.addView(section("Voice search"));
        card.addView(note("Tap the mic in the top bar and say a channel name or a title. "
                + "Speech recognition may send audio to Google's speech-recognition service; "
                + "no audio is stored, and voice never goes through the TV protocol. "
                + "The YouTube search link is unverified on this TV until home-tested."));
        LinearLayout langRow = horizontal();
        LinearLayout.LayoutParams langRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        langRowParams.topMargin = dp(8);
        langRow.setLayoutParams(langRowParams);
        voiceLangEnButton = optionButton("English (en-IN)",
                "en-IN".equals(certStore.voiceLanguage()),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        certStore.setVoiceLanguage("en-IN");
                        refreshVoiceLangButtons();
                        appendLog("Voice language: English (en-IN).");
                    }
                });
        voiceLangEnButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        langRow.addView(voiceLangEnButton);
        voiceLangHiButton = optionButton("Hindi (hi-IN)",
                "hi-IN".equals(certStore.voiceLanguage()),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        certStore.setVoiceLanguage("hi-IN");
                        refreshVoiceLangButtons();
                        appendLog("Voice language: Hindi (hi-IN).");
                    }
                });
        LinearLayout.LayoutParams hiParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hiParams.leftMargin = dp(8);
        voiceLangHiButton.setLayoutParams(hiParams);
        langRow.addView(voiceLangHiButton);
        card.addView(langRow);
        nuvioToggleButton = makeButton("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !certStore.nuvioConfigured();
                certStore.setNuvioConfigured(next);
                refreshNuvioToggleButton();
                appendLog("Nuvio in the voice sheet: " + (next ? "shown" : "hidden")
                        + ". Only turn it on if Nuvio is installed and configured on the TV.");
            }
        });
        LinearLayout.LayoutParams nuvioParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nuvioParams.topMargin = dp(8);
        nuvioToggleButton.setLayoutParams(nuvioParams);
        card.addView(nuvioToggleButton);
        refreshNuvioToggleButton();
        card.addView(note("Nuvio stays hidden from the voice sheet unless you turn it on — "
                + "its launch value is unverified, and it is only useful if Nuvio is "
                + "already installed and configured on the TV."));

        // ---- Link YouTube to the TV (v1.7.0, S6): a helper card
        // only. Linking happens between the two YouTube apps and
        // Google's servers; this remote cannot do it, and the code
        // is never stored, logged, or sent anywhere.
        card.addView(section("Link YouTube to the TV"));
        card.addView(note("This remote cannot link YouTube for you — linking happens "
                + "between the TV YouTube app and the phone YouTube app. The steps "
                + "below are the manual flow; the code is shown by the TV app and "
                + "typed in the PHONE's YouTube app, never here."));
        Button linkStepsButton = makeButton("Show the YouTube link steps",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showLinkYoutubeSteps();
                    }
                });
        LinearLayout.LayoutParams linkStepsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        linkStepsParams.topMargin = dp(8);
        linkStepsButton.setLayoutParams(linkStepsParams);
        card.addView(linkStepsButton);
        youtubeCodeEdit = makeEdit("TV code (12 digits, shown on the TV)",
                InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        codeParams.topMargin = dp(8);
        youtubeCodeEdit.setLayoutParams(codeParams);
        card.addView(youtubeCodeEdit);
        Button clearCodeButton = makeButton("Clear the code", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (youtubeCodeEdit != null) {
                    youtubeCodeEdit.setText("");
                }
            }
        });
        LinearLayout.LayoutParams clearCodeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clearCodeParams.topMargin = dp(8);
        clearCodeButton.setLayoutParams(clearCodeParams);
        card.addView(clearCodeButton);
        card.addView(note("The code above is held on screen only, for copying into the "
                + "phone's YouTube app. It is never stored, logged, or sent anywhere, "
                + "and it is cleared when the app pauses. Keep it private: anyone with "
                + "it can cast to your TV. Codes expire quickly — get a fresh one from "
                + "the TV app if linking fails."));
        Button saveButton = makeButton("Save settings", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveSettings();
                appendLog("Settings saved.");
            }
        });
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveParams.topMargin = dp(8);
        saveButton.setLayoutParams(saveParams);
        card.addView(saveButton);

        String version = "1.6.0";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            // Keep the fallback above.
        }
        TextView aboutView = note(appName() + " " + version + " — " + channels.size()
                + " channels, personal use");
        LinearLayout.LayoutParams aboutParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aboutParams.topMargin = dp(8);
        aboutView.setLayoutParams(aboutParams);
        card.addView(aboutView);

        Button forgetButton = makeButton("Forget TV", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onForgetConfirm();
            }
        });
        LinearLayout.LayoutParams forgetParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        forgetParams.topMargin = dp(8);
        forgetButton.setLayoutParams(forgetParams);
        card.addView(forgetButton);


        root.addView(card);
    }

    private void selectPlayer(String player) {
        certStore.setPlayer(player);
        // A player switch invalidates any IME report and any
        // pending slider work: they described the old player.
        backGate.invalidate();
        channelStepper.cancelPending();
        // Both players keep their own editable launch values
        // (TiviMate: the shared app-link field; OwnTV: its own
        // field below). Picking a player NEVER overwrites an
        // edited value with the default — the stored value is
        // simply shown again in its editor.
        if (CertStore.PLAYER_TIVIMATE.equals(player)) {
            if (appLinkEdit != null) {
                appLinkEdit.setText(certStore.appLink());
            }
        }
        // OwnTV: the shared app-link field is NOT overwritten with
        // the rejected bare-package value. OwnTV's launch value
        // lives in its own editable field (see OwnTV launch below)
        // and its launch stays off by default.
        if (openPlayerButton != null) {
            openPlayerButton.setText("Open " + certStore.playerDisplayName() + " now");
        }
        refreshPlayerButtons();
        refreshChannelHeader();
        appendLog("Player: " + certStore.playerDisplayName()
                + (CertStore.PLAYER_TIVIMATE.equals(player)
                        ? " (launch value " + certStore.appLink() + ")."
                        : " (launch off by default — open it by hand first)."));
    }

    private void refreshOpenBeforeSwitchButton() {
        if (openBeforeSwitchButton == null) {
            return;
        }
        boolean on = certStore.openPlayerBeforeSwitch(certStore.player());
        openBeforeSwitchButton.setText("Open " + certStore.playerDisplayName()
                + " before switching: " + (on ? "ON" : "OFF"));
        setToggleBackground(openBeforeSwitchButton, on);
        openBeforeSwitchButton.setTextColor(on ? Color.WHITE : TEXT);
        openBeforeSwitchButton.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** v1.7.0 (S3): restyle the two language option buttons to
     * match the stored voice language. */
    private void refreshVoiceLangButtons() {
        String lang = certStore.voiceLanguage();
        if (voiceLangEnButton != null) {
            boolean selected = "en-IN".equals(lang);
            setToggleBackground(voiceLangEnButton, selected);
            voiceLangEnButton.setTextColor(selected ? Color.WHITE : TEXT);
            voiceLangEnButton.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (voiceLangHiButton != null) {
            boolean selected = "hi-IN".equals(lang);
            setToggleBackground(voiceLangHiButton, selected);
            voiceLangHiButton.setTextColor(selected ? Color.WHITE : TEXT);
            voiceLangHiButton.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    /** v1.7.0 (S3): Nuvio toggle wording — off by default, and the
     * unverified launch value is named every time it is shown. */
    private void refreshNuvioToggleButton() {
        if (nuvioToggleButton == null) {
            return;
        }
        boolean on = certStore.nuvioConfigured();
        nuvioToggleButton.setText("Nuvio is set up on my TV: " + (on ? "ON" : "OFF")
                + " (launch value unverified)");
        setToggleBackground(nuvioToggleButton, on);
        nuvioToggleButton.setTextColor(on ? Color.WHITE : TEXT);
        nuvioToggleButton.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** v1.7.0 (S6): the verified manual YouTube-link flow, as a
     * helper only. The remote never performs the link and never
     * receives, stores, logs, or sends the code. */
    private void showLinkYoutubeSteps() {
        new AlertDialog.Builder(this)
                .setTitle("Link YouTube to the TV")
                .setMessage("1. On the TV, open YouTube → Settings → Link with TV code. "
                        + "The TV shows a 12-digit code.\n"
                        + "2. On THIS PHONE, open the YouTube app → your profile picture "
                        + "→ Settings → General → Watch on TV.\n"
                        + "3. Tap Enter TV code, type the code, tap Link.\n\n"
                        + "The code expires quickly — if it fails, get a fresh code from "
                        + "the TV app. Keep the code private: anyone with it can cast "
                        + "to your TV.\n"
                        + "Note: the phone YouTube app may ask for a different keyboard "
                        + "(Gboard) — that is the phone app's own requirement. This "
                        + "remote never types into it.")
                .setPositiveButton("Got it", null)
                .show();
    }

    private void refreshPlayerButtons() {
        if (tivimateButton == null) {
            return;
        }
        refreshOpenBeforeSwitchButton();
        boolean owntv = CertStore.PLAYER_OWNTV.equals(certStore.player());
        setToggleBackground(tivimateButton, !owntv);
        tivimateButton.setTextColor(!owntv ? Color.WHITE : TEXT);
        tivimateButton.setTypeface(!owntv ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        setToggleBackground(owntvButton, owntv);
        owntvButton.setTextColor(owntv ? Color.WHITE : TEXT);
        owntvButton.setTypeface(owntv ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        if (CertStore.PLAYER_OWNTV.equals(certStore.player())) {
            playerNote.setText("Channel taps type the number + OK into OwnTV, which must already be "
                    + "open full-screen (launch is off by default — see OwnTV launch below). "
                    + "Numbers must match OwnTV's own playlist/guide order.");
        } else {
            playerNote.setText("Channel taps open " + certStore.playerDisplayName()
                    + ", then press the channel's number keys + Enter. Numbers must match "
                    + certStore.playerDisplayName() + "'s own playlist order. "
                    + "If " + certStore.playerDisplayName() + " does not open, open it by hand "
                    + "first (All Channels), then tap channels — the same fallback as OwnTV.");
        }
    }

    /** OwnTV launch toggle label (v1.4.2): reflects the stored
     * on/off state. OFF is the default — open OwnTV by hand first. */
    private void refreshOwntvLaunchToggle() {
        if (owntvLaunchToggleButton == null) {
            return;
        }
        owntvLaunchToggleButton.setText(certStore.owntvLaunchEnabled()
                ? "OwnTV launch: ON (value below — unproven, test it)"
                : "OwnTV launch: OFF (open OwnTV by hand first)");
    }


    private int countImportedLines() {
        String text = certStore.importedChannelsText();
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------
    // v1.9.0: tile/widget note, protocol voice mic, tilt-to-D-pad,
    // ------------------------------------------------------------------
    // v2.0.8 Tilt tab + input-mode selector + host-mismatch fix.
    // ------------------------------------------------------------------

    /** Wraps a glyph-only control with a visible text label under
     * it. v2.0.8: no icon-only buttons anywhere — every button
     * names what it does in plain words, under or beside its icon.
     * The glyph keeps its own click listener; the wrapper only
     * carries the row's layout weight. glyphWidthDp is -1 for
     * MATCH_PARENT (weighted rows) or an exact width in dp. */
    private LinearLayout labelledControl(View glyph, String labelText,
                                         LinearLayout.LayoutParams rowParams,
                                         int glyphWidthDp, int glyphHeightDp) {
        LinearLayout wrap = vertical();
        wrap.setLayoutParams(rowParams);
        wrap.setGravity(Gravity.CENTER);
        glyph.setLayoutParams(new LinearLayout.LayoutParams(
                glyphWidthDp < 0 ? ViewGroup.LayoutParams.MATCH_PARENT : dp(glyphWidthDp),
                dp(glyphHeightDp)));
        wrap.addView(glyph);
        TextView labelView = new TextView(this);
        labelView.setText(labelText);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        labelView.setTextColor(TEXT);
        labelView.setGravity(Gravity.CENTER);
        labelView.setMaxLines(1);
        wrap.addView(labelView);
        return wrap;
    }

    /** v2.1.5: the Remote-page version of labelledControl — the
     * label is registered for Recognition mode and hidden unless
     * the mode is on (icon-only by default). Settings keeps the
     * always-visible labelledControl above. */
    private LinearLayout remoteControl(View glyph, String labelText,
                                       LinearLayout.LayoutParams rowParams,
                                       int glyphWidthDp, int glyphHeightDp) {
        LinearLayout wrap = labelledControl(glyph, labelText, rowParams,
                glyphWidthDp, glyphHeightDp);
        TextView labelView = (TextView) wrap.getChildAt(1);
        labelView.setVisibility(recognitionMode ? View.VISIBLE : View.GONE);
        recognitionLabels.add(labelView);
        return wrap;
    }

    /** v2.1.6: the always-visible-label version of
     * labelledControl — the playback row, and the shortcut
     * tiles, whose labels are always shown (12sp; Mute 11sp;
     * shortcuts 11sp in a 60dp wrap so "SmartTube" is never
     * truncated). The label is NOT registered in
     * recognitionLabels — Recognition mode only toggles the
     * labels that are hidden by default. wrapWidthDp is 0
     * for a label as wide as the glyph, or an exact width
     * in dp for the label alone. */
    private LinearLayout labelledControlAlways(View glyph, String labelText,
                                               LinearLayout.LayoutParams rowParams,
                                               int glyphWidthDp, int glyphHeightDp,
                                               int labelSp, int wrapWidthDp) {
        LinearLayout wrap = vertical();
        wrap.setLayoutParams(rowParams);
        wrap.setGravity(Gravity.CENTER);
        glyph.setLayoutParams(new LinearLayout.LayoutParams(
                glyphWidthDp < 0 ? ViewGroup.LayoutParams.MATCH_PARENT : dp(glyphWidthDp),
                dp(glyphHeightDp)));
        wrap.addView(glyph);
        TextView labelView = new TextView(this);
        labelView.setText(labelText);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp);
        labelView.setTextColor(TEXT);
        labelView.setGravity(Gravity.CENTER);
        labelView.setMaxLines(1);
        if (wrapWidthDp > 0) {
            labelView.setLayoutParams(new LinearLayout.LayoutParams(
                    dp(wrapWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT));
            labelView.setEllipsize(TextUtils.TruncateAt.END);
        }
        wrap.addView(labelView);
        return wrap;
    }

    /** v2.1.6: layout params for one playback-row control —
     * wrap content with a right gap (0 for the last control). */
    private LinearLayout.LayoutParams playbackParams(int rightMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = dp(rightMarginDp);
        return params;
    }

    /** v2.1.5: applies Recognition mode to every registered
     * Remote icon label at once (called from the Settings toggle
     * and after the Remote page is built). */
    private void applyRecognitionMode() {
        for (TextView labelView : recognitionLabels) {
            if (labelView != null) {
                labelView.setVisibility(recognitionMode ? View.VISIBLE : View.GONE);
            }
        }
    }

    /** v2.1.5: long-press on an icon-only Remote button shows its
     * name (white 13sp toast, ~1.2s) and sends no key — the
     * mitigation for the icon-only Remote page. Hold-to-repeat
     * buttons (sound circles, D-pad) are the exception: their
     * press IS the action, so they carry no long-press label. */
    private void attachLongPressLabel(View view, final String labelText) {
        view.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                Toast.makeText(MainActivity.this, labelText,
                        Toast.LENGTH_SHORT).show();
                return true;
            }
        });
    }

    /** v2.1.5: the playback-row mute button follows the TV's
     * reported mute state — rose disc + white glyph while muted,
     * white glass disc otherwise. */
    private void refreshMuteButton() {
        if (muteView == null) {
            return;
        }
        boolean muted = volumeState.isMuted();
        muteIsMuted = muted;
        muteView.setMuted(muted);
        muteView.setBackground(muted
                ? depthElevated(RED, LightGlassTheme.PLAYBACK_DP / 2,
                        LightGlassTheme.BUTTON_ELEVATION_DP)
                : glassDisc(LightGlassTheme.PLAYBACK_DP / 2,
                        LightGlassTheme.BUTTON_ELEVATION_DP));
    }

    /** v2.0.8: the Tilt tab — fourth page (Remote / Mirror /
     * Tilt / Settings). Holds everything that used to
     * crowd the Remote tab and Settings: the input-mode selector,
     * the host-mismatch warning + one-tap fix, Bluetooth/Wi-Fi
     * status, tilt controls, air-mouse + gamepad, the synthetic
     * mouse test, and the Bluetooth pairing tools. Reuses the
     * existing handlers — nothing here is rebuilt. */
    private void buildTiltPage(LinearLayout root) {
        // ---- Input mode: exactly one at a time ----
        LinearLayout modeCard = card();
        modeCard.addView(cardTitle("Input mode — only one at a time"));
        modeCard.addView(note("Pick how you control the TV. Picking one stops the others, "
                + "so moving the phone for the air-mouse can never fire D-pad keys, and "
                + "tilt can never fight the mouse. The on-screen D-pad buttons always "
                + "work; the mode picks which motion input is live."));
        LinearLayout modeRow1 = horizontal();
        LinearLayout.LayoutParams modeRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        modeRowParams.topMargin = dp(8);
        modeRow1.setLayoutParams(modeRowParams);
        tiltModeDpadButton = optionButton("D-pad", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(InputMode.DPAD);
            }
        });
        tiltModeDpadButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        modeRow1.addView(tiltModeDpadButton);
        tiltModeTiltButton = optionButton("Tilt", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(inputMode.isTilt() ? InputMode.DPAD : InputMode.TILT);
            }
        });
        LinearLayout.LayoutParams tiltBtnParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tiltBtnParams.leftMargin = dp(8);
        tiltModeTiltButton.setLayoutParams(tiltBtnParams);
        modeRow1.addView(tiltModeTiltButton);
        modeCard.addView(modeRow1);
        LinearLayout modeRow2 = horizontal();
        LinearLayout.LayoutParams modeRow2Params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        modeRow2Params.topMargin = dp(8);
        modeRow2.setLayoutParams(modeRow2Params);
        tiltModeMouseButton = optionButton("Air-mouse", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(inputMode.isMouse() ? InputMode.DPAD : InputMode.MOUSE);
            }
        });
        tiltModeMouseButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        modeRow2.addView(tiltModeMouseButton);
        tiltModeGamepadButton = optionButton("Gamepad", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(inputMode.isGamepad() ? InputMode.DPAD : InputMode.GAMEPAD);
            }
        });
        LinearLayout.LayoutParams gpBtnParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gpBtnParams.leftMargin = dp(8);
        tiltModeGamepadButton.setLayoutParams(gpBtnParams);
        modeRow2.addView(tiltModeGamepadButton);
        modeCard.addView(modeRow2);
        tiltExclusiveButton = optionButton("One at a time: ON", true,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        boolean nowOn = !inputMode.isExclusive();
                        inputMode.setExclusive(nowOn);
                        getSharedPreferences("tv_remote_direct", MODE_PRIVATE).edit()
                                .putBoolean("input_exclusive", nowOn).apply();
                        appendLog("One-at-a-time input " + (nowOn ? "ON — modes stop each other."
                                : "OFF — tilt and the mouse may run together again (v2.0.7 behaviour)."));
                        refreshInputModeViews();
                        refreshStatusCard();
                    }
                });
        LinearLayout.LayoutParams exclParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        exclParams.topMargin = dp(8);
        tiltExclusiveButton.setLayoutParams(exclParams);
        modeCard.addView(tiltExclusiveButton);
        tiltModeStatusView = new TextView(this);
        // v2.0.9: the active mode in plain words, bold and 16sp —
        // the 13sp grey note was easy to miss, and the 8 Nov 2026
        // home test ran tilt with the mode on D-pad without being
        // able to tell. Refreshed by refreshInputModeViews.
        tiltModeStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tiltModeStatusView.setTypeface(Typeface.DEFAULT_BOLD);
        tiltModeStatusView.setTextColor(TEXT);
        tiltModeStatusView.setText("Active now: D-pad — on-screen buttons.");
        modeCard.addView(tiltModeStatusView);
        root.addView(modeCard);

        // ---- Host mismatch: warning + one-tap fix ----
        mismatchCard = card();
        mismatchCard.addView(cardTitle("TV mismatch — Wi-Fi vs Bluetooth"));
        mismatchWarningView = note("Bluetooth and Wi-Fi agree on the TV.");
        mismatchCard.addView(mismatchWarningView);
        mismatchFixButton = primaryButton("Switch Wi-Fi to this TV", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onMismatchFixClicked();
            }
        });
        LinearLayout.LayoutParams fixParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fixParams.topMargin = dp(8);
        mismatchFixButton.setLayoutParams(fixParams);
        mismatchCard.addView(mismatchFixButton);
        root.addView(mismatchCard);

        // ---- Connection status: Bluetooth + Wi-Fi lines ----
        LinearLayout statusCard = card();
        statusCard.addView(cardTitle("Connected to"));
        tiltBtStatusView = note("Bluetooth: not connected.");
        statusCard.addView(tiltBtStatusView);
        tiltWifiStatusView = note("Wi-Fi: not connected.");
        statusCard.addView(tiltWifiStatusView);
        root.addView(statusCard);

        // ---- Tilt to D-pad (moved from Settings) ----
        LinearLayout tiltCard = card();
        tiltCard.addView(cardTitle("Tilt to D-pad — not a mouse"));
        tiltToggleButton = optionButton("Tilt: OFF", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setTiltEnabled(!tiltEnabled);
            }
        });
        tiltCard.addView(tiltToggleButton);
        tiltStatusView = note("Tilt the phone to send D-pad keys over Wi-Fi. This is NOT a mouse — "
                + "the remote protocol has no pointer message, so tilt can only press directions. "
                + "The real cursor is the Bluetooth air-mouse below.");
        tiltCard.addView(tiltStatusView);
        tiltCard.addView(note("Thresholds: "
                + Math.round(Math.toDegrees(TiltControl.ACTIVATION_RAD))
                + "° to fire, "
                + Math.round(Math.toDegrees(TiltControl.REARM_RAD))
                + "° to re-arm — the same up and down, from how you hold the phone."));
        // v2.0.9: live tilt readout — the angles as the phone
        // moves, the key that would fire, and the gate holding
        // keys back (if any). Updated by the readout listener
        // while this tab is open; it never sends keys.
        tiltReadoutView = new TextView(this);
        tiltReadoutView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tiltReadoutView.setTypeface(Typeface.DEFAULT_BOLD);
        tiltReadoutView.setTextColor(TEXT);
        tiltReadoutView.setText("Tilt readout — move the phone to see the angles.");
        tiltCard.addView(tiltReadoutView);
        // v2.1.2: the calibrated neutral in plain words, and the
        // per-direction counts. A roll neutral far from 0° is the
        // visible signature of a neutral taken while the phone was
        // twisted (8 Nov 2026: LEFT easy, RIGHT hard); the counts
        // turn the next home test into a measurement — tilt each
        // direction the same number of times and read the counts.
        tiltNeutralView = new TextView(this);
        tiltNeutralView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tiltNeutralView.setTextColor(TEXT);
        tiltNeutralView.setText("Neutral: none yet — tap Tilt, hold still a moment.");
        tiltCard.addView(tiltNeutralView);
        tiltCountsView = new TextView(this);
        tiltCountsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tiltCountsView.setTextColor(TEXT);
        tiltCountsView.setText("Sent by tilt — Up 0 · Down 0 · Left 0 · Right 0.");
        tiltCard.addView(tiltCountsView);
        // v2.0.7: Recenter re-runs calibration from the current
        // hold. UP and DOWN need equal travel from the grip, not
        // from a fixed zero — if DOWN ever feels harder than UP
        // again, hold the phone normally and tap this first.
        tiltRecenterButton = makeButton("Recenter tilt", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                recenterTilt();
            }
        });
        tiltCard.addView(tiltRecenterButton);
        // v2.0.7: rear double/triple-tap (experimental). Double = OK
        // (click in air-mouse, DPAD_CENTER in tilt), triple = Back.
        // Preferring missed taps over false ones; turn off here if
        // waving ever triggers an action on its own. v2.0.8: the
        // gates are tighter (both accel + jerk, jerk 200) after the
        // phantom OKs in the 7 Nov home test.
        rearTapToggleButton = optionButton(
                rearTapsEnabled ? "Rear double/triple-tap: ON (experimental)"
                        : "Rear double/triple-tap: OFF (experimental)",
                rearTapsEnabled, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        rearTapsEnabled = !rearTapsEnabled;
                        getSharedPreferences("tv_remote_direct", MODE_PRIVATE).edit()
                                .putBoolean("rear_taps_enabled", rearTapsEnabled).apply();
                        rearTapToggleButton.setText(rearTapsEnabled
                                ? "Rear double/triple-tap: ON (experimental)"
                                : "Rear double/triple-tap: OFF (experimental)");
                        updateRearTapListeners();
                        appendLog("Rear taps " + (rearTapsEnabled ? "ON" : "OFF") + ".");
                    }
                });
        tiltCard.addView(rearTapToggleButton);
        root.addView(tiltCard);

        // ---- Bluetooth HID mouse / gamepad (moved from Settings) ----
        LinearLayout hidCard = card();
        hidCard.addView(cardTitle("Bluetooth mouse + gamepad (home-test only)"));
        hidStatusView = note("Off. The phone can become a Bluetooth mouse and gamepad for the TV — "
                + "a separate Bluetooth pairing from the Wi-Fi remote. Whether the Mi TV Stick "
                + "accepts a phone as a Bluetooth mouse/gamepad is UNVERIFIED; this section is "
                + "the home test.");
        hidCard.addView(hidStatusView);
        hidCard.addView(note("TV Bluetooth address (optional): if the TV keeps searching and then "
                + "disconnects, type the TV's address here and save it — the app will connect "
                + "to that TV directly instead of waiting for the TV to find the phone. Find it "
                + "on the TV under Settings > Device Preferences > About > Status."));
        hidBtAddressEdit = makeEdit("AA:BB:CC:DD:EE:FF (optional)", InputType.TYPE_CLASS_TEXT);
        hidBtAddressEdit.setText(activeBluetoothAddress());
        hidCard.addView(hidBtAddressEdit);
        hidBtAddressSaveButton = makeButton("Save Bluetooth address", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onHidBtAddressSaveClicked();
            }
        });
        hidCard.addView(hidBtAddressSaveButton);
        hidBtAddressNote = note(activeBluetoothAddress().isEmpty()
                ? "No Bluetooth address saved — the app waits for the TV to connect as before."
                : "Saved — \"Start Bluetooth HID\" will connect directly to this TV.");
        hidCard.addView(hidBtAddressNote);
        hidStartButton = makeButton("Start Bluetooth HID", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                startHidFlow();
            }
        });
        hidCard.addView(hidStartButton);
        LinearLayout hidRow = horizontal();
        hidMouseButton = makeButton("Air-mouse: OFF", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(inputMode.isMouse() ? InputMode.DPAD : InputMode.MOUSE);
            }
        });
        hidMouseButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hidRow.addView(hidMouseButton);
        hidGamepadButton = makeButton("Gamepad: OFF", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                setInputMode(inputMode.isGamepad() ? InputMode.DPAD : InputMode.GAMEPAD);
            }
        });
        LinearLayout.LayoutParams hidGpParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hidGpParams.leftMargin = dp(8);
        hidGamepadButton.setLayoutParams(hidGpParams);
        hidRow.addView(hidGamepadButton);
        hidCard.addView(hidRow);
        hidStopButton = makeButton("Stop mouse / gamepad", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                if (hidService != null) {
                    hidService.stopMode();
                }
                if (inputMode.isMouse() || inputMode.isGamepad()) {
                    inputMode.select(InputMode.DPAD);
                    refreshInputModeViews();
                    refreshStatusCard();
                }
                refreshHidView();
            }
        });
        hidCard.addView(hidStopButton);
        // v2.0.7: mouse-only Bluetooth descriptor (diagnostic). The
        // composite mouse+gamepad descriptor is the prime suspect
        // for "connected but no cursor", so this registers the phone
        // as a mouse only. Takes effect on the NEXT registration —
        // after changing it, tap "Unregister / start over", make
        // the TV forget the phone's Bluetooth pairing, pair again,
        // then test the air-mouse. The gamepad returns only after
        // mouse-only passes.
        hidMouseOnlyButton = optionButton(
                hidMouseOnly ? "Mouse-only Bluetooth: ON (diagnostic)"
                        : "Mouse-only Bluetooth: OFF",
                hidMouseOnly, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        hidMouseOnly = !hidMouseOnly;
                        getSharedPreferences("tv_remote_direct", MODE_PRIVATE).edit()
                                .putBoolean("hid_mouse_only", hidMouseOnly).apply();
                        if (hidService != null) {
                            hidService.setMouseOnlyDescriptor(hidMouseOnly);
                        }
                        hidMouseOnlyButton.setText(hidMouseOnly
                                ? "Mouse-only Bluetooth: ON (diagnostic)"
                                : "Mouse-only Bluetooth: OFF");
                        appendLog("Mouse-only Bluetooth " + (hidMouseOnly ? "ON" : "OFF")
                                + " — takes effect after Unregister / start over + re-pair.");
                    }
                });
        hidCard.addView(hidMouseOnlyButton);
        // v2.0.7: synthetic-report test mode. Sends one fixed report
        // (+5 right, no buttons) every 100 ms with gyro, taps and
        // gamepad off. If the cursor moves, the gyro pipeline is the
        // problem; if it does not move even now, the descriptor /
        // binding is. Needs a connected TV first. v2.0.8: the result
        // is what YOU see on the TV — the app cannot detect the
        // cursor, so tap "Cursor moved" or "No cursor" below.
        hidSyntheticButton = optionButton("Mouse test: fixed reports OFF", false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        if (hidService == null) {
                            appendLog("Mouse test: the Bluetooth service is not ready yet.");
                            return;
                        }
                        boolean on = !hidService.isSyntheticTestMode();
                        hidService.setSyntheticTestMode(on);
                        hidSyntheticButton.setText(on
                                ? "Mouse test: fixed reports ON"
                                : "Mouse test: fixed reports OFF");
                        if (on) {
                            syntheticResultView.setText("Mouse test running — watch the TV. "
                                    + "Did the cursor move?");
                            syntheticMovedButton.setVisibility(View.VISIBLE);
                            syntheticNoCursorButton.setVisibility(View.VISIBLE);
                            // v2.1.2: auto-stop after 10 s — the test
                            // is a probe, not a mode to leave on.
                            if (syntheticAutoStopHandler == null) {
                                syntheticAutoStopHandler = new android.os.Handler(
                                        android.os.Looper.getMainLooper());
                            }
                            if (syntheticAutoStopRunnable == null) {
                                syntheticAutoStopRunnable = new Runnable() {
                                    @Override
                                    public void run() {
                                        if (hidService != null
                                                && hidService.isSyntheticTestMode()) {
                                            hidService.setSyntheticTestMode(false);
                                            if (hidSyntheticButton != null) {
                                                hidSyntheticButton.setText(
                                                        "Mouse test: fixed reports OFF");
                                            }
                                            if (syntheticResultView != null) {
                                                syntheticResultView.setText(
                                                        "Mouse test stopped after 10 s — "
                                                        + "tap what you saw.");
                                            }
                                            refreshHidView();
                                        }
                                    }
                                };
                            }
                            syntheticAutoStopHandler.removeCallbacks(syntheticAutoStopRunnable);
                            syntheticAutoStopHandler.postDelayed(syntheticAutoStopRunnable,
                                    SYNTHETIC_AUTO_STOP_MS);
                        } else {
                            if (syntheticAutoStopHandler != null
                                    && syntheticAutoStopRunnable != null) {
                                syntheticAutoStopHandler.removeCallbacks(syntheticAutoStopRunnable);
                            }
                        }
                        refreshHidView();
                    }
                });
        hidCard.addView(hidSyntheticButton);
        syntheticResultView = note("Mouse test: off. Start it, watch the TV, then tap what you saw.");
        hidCard.addView(syntheticResultView);
        // v2.1.2: reports actually sent — refreshed by
        // refreshHidView and on the Tilt tab's readout tick, so
        // the number moves while the mouse runs.
        mouseReportsView = note("Bluetooth mouse: service not ready.");
        hidCard.addView(mouseReportsView);
        LinearLayout synthRow = horizontal();
        syntheticMovedButton = makeButton("Cursor moved", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                recordSyntheticResult("moved");
            }
        });
        syntheticMovedButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        syntheticMovedButton.setVisibility(View.GONE);
        synthRow.addView(syntheticMovedButton);
        syntheticNoCursorButton = makeButton("No cursor", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                recordSyntheticResult("none");
            }
        });
        LinearLayout.LayoutParams synthNoParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        synthNoParams.leftMargin = dp(8);
        syntheticNoCursorButton.setLayoutParams(synthNoParams);
        syntheticNoCursorButton.setVisibility(View.GONE);
        synthRow.addView(syntheticNoCursorButton);
        hidCard.addView(synthRow);
        // v2.0.1: the 6 Nov home test showed the pairing chain
        // could not be re-triggered or reset — a lapsed 120 s
        // window needed an app restart, and a declined prompt
        // failed silently. Both buttons below fix that.
        LinearLayout hidResetRow = horizontal();
        hidDiscoverableButton = makeButton("Make discoverable again", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                launchDiscoverablePrompt();
                refreshHidView();
            }
        });
        hidDiscoverableButton.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hidResetRow.addView(hidDiscoverableButton);
        hidUnregisterButton = makeButton("Unregister / start over", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                if (hidService != null) {
                    hidService.stopHid();
                }
                hidDiscoverableUntilMs = 0;
                refreshHidView();
            }
        });
        LinearLayout.LayoutParams unregParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        unregParams.leftMargin = dp(8);
        hidUnregisterButton.setLayoutParams(unregParams);
        hidResetRow.addView(hidUnregisterButton);
        hidCard.addView(hidResetRow);
        gamepadRow = vertical();
        gamepadRow.addView(note("Gamepad buttons (live only in Gamepad mode):"));
        LinearLayout abRow = horizontal();
        abRow.addView(gamepadPressButton("A", HidReportDescriptor.GAMEPAD_BUTTON_A));
        abRow.addView(gamepadPressButton("B", HidReportDescriptor.GAMEPAD_BUTTON_B));
        abRow.addView(gamepadPressButton("X", HidReportDescriptor.GAMEPAD_BUTTON_X));
        abRow.addView(gamepadPressButton("Y", HidReportDescriptor.GAMEPAD_BUTTON_Y));
        gamepadRow.addView(abRow);
        LinearLayout hatRow = horizontal();
        hatRow.addView(gamepadHatButton("Up", GyroPointer.KEY_DPAD_UP));
        hatRow.addView(gamepadHatButton("Down", GyroPointer.KEY_DPAD_DOWN));
        hatRow.addView(gamepadHatButton("Left", GyroPointer.KEY_DPAD_LEFT));
        hatRow.addView(gamepadHatButton("Right", GyroPointer.KEY_DPAD_RIGHT));
        gamepadRow.addView(hatRow);
        hidCard.addView(gamepadRow);
        hidCard.addView(note("How to pair: 1) tap \"Start Bluetooth HID\" and grant Bluetooth "
                + "permission, then accept the discoverable prompt. 2) Within 120 seconds, on the "
                + "TV: Settings > Remotes & Accessories > Add accessory, and pair with "
                + "\"My TV Remote\" — you can leave this app while you do that; the Bluetooth "
                + "service keeps running (see its notification) until you tap \"Unregister / "
                + "start over\". 3) Pick Air-mouse or Gamepad above. If the 120 s window "
                + "lapses, tap \"Make discoverable again\". If pairing gets stuck, "
                + "\"Unregister / start over\" resets it without restarting the app. If the TV "
                + "never lists the phone, the stick does not accept phone HID — the Wi-Fi "
                + "remote is unaffected. If the TV keeps searching and then disconnects, type "
                + "the TV's Bluetooth address in the field above and save it — \"Start Bluetooth "
                + "HID\" will then connect to that TV directly instead of waiting for the TV "
                + "to find the phone. With an address saved, the phone pairs with the TV first "
                + "— accept the pairing request on the TV screen, then the link connects."));
        root.addView(hidCard);

        // ---- One-click connect (moved from the Remote extras card) ----
        LinearLayout connectCard = card();
        connectCard.addView(cardTitle("Connect everything at once"));
        connectAllButton = primaryButton("Connect", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onConnectAllClicked();
            }
        });
        connectCard.addView(connectAllButton);
        connectAllStatusView = note("Tap Connect to link the Wi-Fi remote and Bluetooth "
                + "together.");
        connectCard.addView(connectAllStatusView);
        connectCard.addView(note("Mic: voice to TV. Air-mouse / Gamepad: Bluetooth — pair in "
                + "Settings. Tilt: D-pad keys, not a mouse."));
        root.addView(connectCard);

        refreshInputModeViews();
        refreshMismatchViews();
        refreshHidView();
        String savedSynthetic = getSharedPreferences("tv_remote_direct", MODE_PRIVATE)
                .getString("synthetic_test_result", "");
        if (savedSynthetic.equals("moved")) {
            syntheticResultView.setText("Mouse test: last time the cursor MOVED — "
                    + "the gyro pipeline is the problem, not the Bluetooth link.");
        } else if (savedSynthetic.equals("none")) {
            syntheticResultView.setText("Mouse test: last time there was NO cursor — "
                    + "the descriptor / binding is the problem, not the gyro.");
        }
    }

    /** Records what the user saw during the synthetic mouse test.
     * The app cannot detect the TV cursor, so the outcome is the
     * user's tap, persisted so it survives leaving the tab. */
    private void recordSyntheticResult(String result) {
        // v2.1.2: answering stops the test — the answer is the
        // verdict, and the fixed reports stop going out.
        if (hidService != null && hidService.isSyntheticTestMode()) {
            hidService.setSyntheticTestMode(false);
        }
        if (syntheticAutoStopHandler != null && syntheticAutoStopRunnable != null) {
            syntheticAutoStopHandler.removeCallbacks(syntheticAutoStopRunnable);
        }
        if (hidSyntheticButton != null) {
            hidSyntheticButton.setText("Mouse test: fixed reports OFF");
        }
        getSharedPreferences("tv_remote_direct", MODE_PRIVATE).edit()
                .putString("synthetic_test_result", result).apply();
        if (syntheticResultView != null) {
            syntheticResultView.setText(result.equals("moved")
                    ? "Mouse test: cursor MOVED — the gyro pipeline is the problem, "
                            + "not the Bluetooth link. Use the air-mouse now."
                    : "Mouse test: NO cursor — the descriptor / binding is the problem, "
                            + "not the gyro. Try \"Mouse-only Bluetooth\" + re-pair.");
        }
        if (syntheticMovedButton != null) {
            syntheticMovedButton.setVisibility(View.GONE);
        }
        if (syntheticNoCursorButton != null) {
            syntheticNoCursorButton.setVisibility(View.GONE);
        }
        appendLog("Mouse test result: " + (result.equals("moved") ? "cursor moved." : "no cursor."));
    }

    /** v2.0.8: selects the one active input mode, stopping the
     * others. D-pad: nothing runs (buttons only). Tilt: starts the
     * tilt sensor feed. Air-mouse / Gamepad: start the Bluetooth
     * mode — refused when HID is not registered yet (pair first,
     * then pick again) or when the start itself fails; the mode
     * falls back to D-pad so the status line never claims a mode
     * that is not live. The mode itself is a per-launch choice
     * (motion inputs never auto-start); only the one-at-a-time
     * toggle persists. */
    private void setInputMode(int mode) {
        int previous = inputMode.select(mode);
        if (previous == mode) {
            refreshInputModeViews();
            refreshStatusCard();
            return;
        }
        if (previous == InputMode.TILT) {
            tiltEnabled = false;
            stopTilt();
        }
        if (previous == InputMode.MOUSE || previous == InputMode.GAMEPAD) {
            if (hidService != null) {
                hidService.stopMode();
            }
        }
        boolean ok = true;
        if (mode == InputMode.TILT) {
            tiltEnabled = true;
            startTilt();
            if (!tiltEnabled) {
                appendLog("Tilt did not start — this phone has no motion sensors.");
                ok = false;
            }
        } else if (mode == InputMode.MOUSE) {
            if (hidService == null || !hidService.isRegistered()) {
                appendLog("Air-mouse needs Bluetooth HID first — tap \"Start Bluetooth HID\", "
                        + "pair, then pick Air-mouse again.");
                startHidFlow();
                ok = false;
            } else if (!hidService.startMouse()) {
                appendLog("Air-mouse did not start — the Bluetooth link may be down.");
                ok = false;
            } else {
                appendLog("Air-mouse on — move the phone to move the TV cursor. Tilt is off.");
            }
        } else if (mode == InputMode.GAMEPAD) {
            if (hidService == null || !hidService.isRegistered()) {
                appendLog("Gamepad needs Bluetooth HID first — tap \"Start Bluetooth HID\", "
                        + "pair, then pick Gamepad again.");
                startHidFlow();
                ok = false;
            } else if (!hidService.startGamepad()) {
                appendLog("Gamepad did not start — the Bluetooth link may be down.");
                ok = false;
            } else {
                appendLog("Gamepad on — the buttons below send gamepad reports. Tilt is off.");
            }
        }
        if (!ok) {
            inputMode.select(InputMode.DPAD);
            tiltEnabled = false;
        }
        refreshInputModeViews();
        refreshHidView();
        refreshStatusCard();
    }

    /** Refreshes the Tilt tab's mode buttons, the exclusive toggle
     * and the mode status line from the live input mode. v2.0.9:
     * the selected mode button carries a "✓" prefix as well as
     * the accent background and bold text — the same display
     * discipline as the Channels selected tile — and the status
     * line reads "Active now: <mode>" in bold 16sp, so the live
     * mode is unmistakable at a glance. */
    private void refreshInputModeViews() {
        setToggleBackground(tiltModeDpadButton, inputMode.isDpad());
        setToggleBackground(tiltModeTiltButton, inputMode.isTilt());
        setToggleBackground(tiltModeMouseButton, inputMode.isMouse());
        setToggleBackground(tiltModeGamepadButton, inputMode.isGamepad());
        if (tiltModeDpadButton != null) {
            tiltModeDpadButton.setText(inputMode.isDpad() ? "\u2713 D-pad" : "D-pad");
            tiltModeDpadButton.setTextColor(inputMode.isDpad() ? Color.WHITE : TEXT);
            tiltModeDpadButton.setTypeface(inputMode.isDpad()
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (tiltModeTiltButton != null) {
            tiltModeTiltButton.setText(inputMode.isTilt() ? "\u2713 Tilt" : "Tilt");
            tiltModeTiltButton.setTextColor(inputMode.isTilt() ? Color.WHITE : TEXT);
            tiltModeTiltButton.setTypeface(inputMode.isTilt()
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (tiltModeMouseButton != null) {
            tiltModeMouseButton.setText(inputMode.isMouse() ? "\u2713 Air-mouse" : "Air-mouse");
            tiltModeMouseButton.setTextColor(inputMode.isMouse() ? Color.WHITE : TEXT);
            tiltModeMouseButton.setTypeface(inputMode.isMouse()
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (tiltModeGamepadButton != null) {
            tiltModeGamepadButton.setText(inputMode.isGamepad() ? "\u2713 Gamepad" : "Gamepad");
            tiltModeGamepadButton.setTextColor(inputMode.isGamepad() ? Color.WHITE : TEXT);
            tiltModeGamepadButton.setTypeface(inputMode.isGamepad()
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (tiltExclusiveButton != null) {
            boolean exclusive = inputMode.isExclusive();
            tiltExclusiveButton.setText(exclusive ? "One at a time: ON" : "One at a time: OFF");
            setToggleBackground(tiltExclusiveButton, exclusive);
            tiltExclusiveButton.setTextColor(exclusive ? Color.WHITE : TEXT);
        }
        if (tiltModeStatusView != null) {
            String detail;
            if (inputMode.isDpad()) {
                detail = "Active now: D-pad — on-screen buttons. Tilt is paused.";
            } else if (inputMode.isTilt()) {
                detail = "Active now: Tilt — tilt the phone for directions, tap the pad for OK.";
            } else if (inputMode.isMouse()) {
                detail = "Active now: Air-mouse — move the phone to move the cursor. "
                        + "Tilt is off, so no D-pad keys can fire.";
            } else {
                detail = "Active now: Gamepad — the gamepad buttons below are live. Tilt is off.";
            }
            tiltModeStatusView.setText(detail);
        }
        refreshTiltViews();
    }

    /** Refreshes the tilt toggle + status from tiltEnabled (the
     * mode selector owns starting/stopping; this only mirrors). */
    private void refreshTiltViews() {
        if (tiltToggleButton != null) {
            tiltToggleButton.setText(tiltEnabled ? "Tilt: ON" : "Tilt: OFF");
            setToggleBackground(tiltToggleButton, tiltEnabled);
        }
        if (tiltStatusView != null && !tiltControl.isCalibrating()) {
            tiltStatusView.setText(tiltEnabled
                    ? "Tilt ON — tilt to move, tap the pad for OK. (Not a mouse.)"
                    : "Tilt the phone to send D-pad keys over Wi-Fi. This is NOT a mouse — "
                    + "the remote protocol has no pointer message, so tilt can only press directions. "
                    + "The real cursor is the Bluetooth air-mouse below.");
        }
    }

    /** Adapts the stored profiles to the TiltTabModel view. */
    private List<TiltTabModel.ProfileView> tiltProfileViews() {
        List<TiltTabModel.ProfileView> views = new ArrayList<TiltTabModel.ProfileView>();
        if (certStore == null) {
            return views;
        }
        for (final TvProfiles.Profile profile : certStore.profiles().all()) {
            final TvProfiles.Profile p = profile;
            views.add(new TiltTabModel.ProfileView() {
                public String id() {
                    return p.id;
                }

                public String name() {
                    return p.name;
                }

                public String ip() {
                    return p.ip;
                }

                public String bluetoothAddress() {
                    return p.bluetoothAddress;
                }
            });
        }
        return views;
    }

    /** Refreshes every host-mismatch surface from the live link
     * state: the amber line under the Remote top bar, the Tilt
     * tab's mismatch card + fix button, and the Tilt tab's
     * Bluetooth/Wi-Fi status lines. Called whenever the link
     * state changes (status refresh, HID refresh, HID connect). */
    private void refreshMismatchViews() {
        String btName = hidConnectedBtName;
        String btAddress = hidService != null ? hidService.connectedDeviceAddress() : "";
        boolean btConnected = hidService != null && hidService.isConnected();
        TvProfiles.Profile active = certStore == null ? null : certStore.activeProfile();
        TiltTabModel.ProfileView activeView = null;
        if (active != null) {
            final TvProfiles.Profile p = active;
            activeView = new TiltTabModel.ProfileView() {
                public String id() {
                    return p.id;
                }

                public String name() {
                    return p.name;
                }

                public String ip() {
                    return p.ip;
                }

                public String bluetoothAddress() {
                    return p.bluetoothAddress;
                }
            };
        }
        boolean mismatch = btConnected
                && TiltTabModel.isMismatch(btName, btAddress, activeView);
        mismatchFixTarget = null;
        if (mismatch && active != null) {
            mismatchFixTarget = TiltTabModel.resolveFixTarget(
                    btName, btAddress, active.id, tiltProfileViews());
        }
        String warning = "";
        if (mismatch && active != null) {
            warning = BtHostMismatch.warning(btName, active.name);
        }
        if (mismatchLineView != null) {
            if (mismatch && !warning.isEmpty()) {
                mismatchLineView.setText("\u26a0 " + warning + " Fix on the Tilt tab.");
                mismatchLineView.setVisibility(View.VISIBLE);
            } else {
                mismatchLineView.setVisibility(View.GONE);
            }
        }
        if (mismatchWarningView != null) {
            if (mismatch && !warning.isEmpty()) {
                mismatchWarningView.setText("\u26a0 " + warning);
            } else if (btConnected) {
                mismatchWarningView.setText("Bluetooth and Wi-Fi agree on the TV.");
            } else {
                mismatchWarningView.setText("Bluetooth is not connected — connect it to check "
                        + "that Wi-Fi and Bluetooth point at the same TV.");
            }
        }
        if (mismatchFixButton != null) {
            if (mismatch && mismatchFixTarget != null) {
                mismatchFixButton.setText(TiltTabModel.fixButtonLabel(mismatchFixTarget));
                mismatchFixButton.setEnabled(true);
                mismatchFixButton.setVisibility(View.VISIBLE);
            } else if (mismatch) {
                mismatchFixButton.setText("No matching TV found — save the Bluetooth address "
                        + "on the right TV in Settings first.");
                mismatchFixButton.setVisibility(View.VISIBLE);
                mismatchFixButton.setEnabled(false);
            } else {
                mismatchFixButton.setVisibility(View.GONE);
                mismatchFixButton.setEnabled(true);
            }
        }
        if (tiltBtStatusView != null) {
            tiltBtStatusView.setText(btConnected
                    ? "Bluetooth: connected to " + (btName == null || btName.isEmpty()
                            ? "TV" : btName)
                            + (btAddress.isEmpty() ? "" : " (" + btAddress + ")")
                    : "Bluetooth: not connected.");
        }
        if (tiltWifiStatusView != null) {
            TvProfiles.Profile wifi = active;
            tiltWifiStatusView.setText(connected && keysReady
                    ? "Wi-Fi: connected to " + (wifi == null ? connectedIp : wifi.name)
                            + " (" + connectedIp + ")"
                    : "Wi-Fi: not connected"
                            + (wifi == null ? "." : " — last TV: " + wifi.name
                                    + " (" + wifi.ip + ")."));
        }
    }

    /** The mismatch fix: saves the connected Bluetooth address on
     * the target profile (so the next HID connect auto-switches)
     * and switches Wi-Fi to that profile. */
    private void onMismatchFixClicked() {
        if (mismatchFixTarget == null) {
            return;
        }
        String btAddress = hidService != null ? hidService.connectedDeviceAddress() : "";
        if (!btAddress.isEmpty()) {
            certStore.setProfileBluetoothAddress(mismatchFixTarget.profileId, btAddress);
        }
        appendLog("Switching Wi-Fi to " + mismatchFixTarget.profileName
                + " (" + mismatchFixTarget.profileIp + ") — that is the TV Bluetooth is on.");
        switchProfile(mismatchFixTarget.profileId);
        refreshMismatchViews();
    }

    /** Refreshes the channels screen's single header line from
     * the last tapped channel. v2.1.1: the Now-on card is gone
     * (its name + number now live in this one line), so this is
     * the only place the current channel is named outside the
     * rows themselves. Callers that set the header to a result
     * ("Switching to…", "Switched to…") must NOT call this
     * right after — it would clobber the result; reopening
     * the screen restores the "Now on" text. */
    private void refreshNowOnHeader() {
        if (channelHeaderView == null) {
            return;
        }
        if (lastTappedChannel == null) {
            channelHeaderView.setText("Channels — No channel selected yet");
            return;
        }
        channelHeaderView.setText("Channels — Now on: " + lastTappedChannel.name
                + " (" + effectiveNumber(lastTappedChannel) + ")");
    }

    /** The selected channel's background (v2.1.5, synthesis):
     * the #E8EEFF selected fill. The 4dp gradient bar is a
     * separate view at the row's left edge (see channelRow),
     * toggled with the checkmark in setChannelRowSelected. */
    private GradientDrawable channelSelectedBackground() {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(LightGlassTheme.SELECTED_ROW);
        drawable.setCornerRadius(dp(16));
        return drawable;
    }

    /** The checkmark view of a channel row, or null. Rows carry
     * their RowHolder as the tag (holder.checkView). */
    private TextView channelCheckView(View rowOrTile) {
        if (rowOrTile == null) {
            return null;
        }
        Object tag = rowOrTile.getTag();
        if (tag instanceof RowHolder) {
            return ((RowHolder) tag).checkView;
        }
        if (tag instanceof TextView) {
            return (TextView) tag;
        }
        return null;
    }

    /** Applies or clears the selected look on one channel row:
     * strong border + checkmark when selected, plain glass
     * + no checkmark otherwise. The NOW ON tag is separate
     * (setChannelRowNowOn) — it marks a confirmed switch. */
    private void setChannelRowSelected(View rowOrTile, boolean selected) {
        if (rowOrTile == null) {
            return;
        }
        rowOrTile.setBackground(selected
                ? channelSelectedBackground() : depth(GLASS_FILL, 16));
        TextView check = channelCheckView(rowOrTile);
        if (check != null) {
            check.setVisibility(selected ? View.VISIBLE : View.GONE);
        }
        Object tag = rowOrTile.getTag();
        if (tag instanceof RowHolder) {
            ((RowHolder) tag).selectedBar.setVisibility(
                    selected ? View.VISIBLE : View.GONE);
        }
    }

    /** v2.1.0: one list row's selection marks — the checkmark
     * (tap) and the NOW ON tag (confirmed switch). The row
     * tags its holder so the selection helpers can find both. */
    static final class RowHolder {
        final TextView checkView;
        final TextView nowOnTagView;
        final View selectedBar;

        RowHolder(TextView checkView, TextView nowOnTagView, View selectedBar) {
            this.checkView = checkView;
            this.nowOnTagView = nowOnTagView;
            this.selectedBar = selectedBar;
        }
    }

    /** v2.1.0: shows or hides the NOW ON tag on one row — the
     * tag marks the confirmed switch, independent of the
     * tap-time border + checkmark. */
    private void setChannelRowNowOn(View row, boolean on) {
        if (row == null) {
            return;
        }
        Object tag = row.getTag();
        if (tag instanceof RowHolder) {
            ((RowHolder) tag).nowOnTagView.setVisibility(on ? View.VISIBLE : View.GONE);
        }
    }

    // Bluetooth HID mouse/gamepad, daily routines.
    // ------------------------------------------------------------------

    private void buildV19Card(LinearLayout root) {
        LinearLayout card = card();
        card.addView(cardTitle("Voice & Bluetooth"));

        // ---- Quick Settings tile + home-screen widget ----
        card.addView(section("Quick Settings tile + widget"));
        card.addView(note("Tile: pull down Quick Settings, tap Edit, and add \"My TV Remote\" — "
                + "tapping the tile opens this app. Widget: long-press the home screen, add the "
                + "\"My TV Remote\" widget — its D-pad, power and volume buttons send keys without "
                + "opening the app (they use the same saved pairing). If a widget tap does nothing, "
                + "open the app and check Details — the TV may be unreachable."));
        card.addView(note("Hardware volume buttons: while this app is open and connected, the "
                + "phone's volume buttons change the TV volume instead of the phone's."));

    
    // ---- Protocol voice mic ----
        card.addView(section("Voice — mic to TV (protocol)"));
        voiceMicButton = primaryButton("Start mic to TV", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onVoiceMicButtonClicked();
            }
        });
        card.addView(voiceMicButton);
        voiceMicStatusView = note("Streams your voice to the TV over the remote protocol "
                + "(the TV does the speech recognition). Unverified on this stick — if speaking "
                + "does nothing on the TV, use the mic button on the Remote page instead "
                + "(phone speech recognition, then channel match). Tap again to stop.");
        card.addView(voiceMicStatusView);

        // ---- Recognition mode (v2.1.5) ----
        card.addView(section("Recognition mode"));
        card.addView(note("Shows the name under every Remote button — "
                + "for anyone who prefers labelled buttons to icons alone. "
                + "Off by default (icon-only)."));
        recognitionToggleButton = optionButton(
                recognitionMode ? "Labels: ON" : "Labels: OFF",
                recognitionMode, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pressFeedback(v);
                        recognitionMode = !recognitionMode;
                        getSharedPreferences("tv_remote_direct", MODE_PRIVATE).edit()
                                .putBoolean("recognition_mode", recognitionMode).apply();
                        applyRecognitionMode();
                        refreshRecognitionToggle();
                    }
                });
        card.addView(recognitionToggleButton);

        refreshVoiceMicView();
        refreshHidView();
        root.addView(card);
    }

    /** Refreshes the Recognition-mode toggle from the live flag. */
    private void refreshRecognitionToggle() {
        if (recognitionToggleButton == null) {
            return;
        }
        recognitionToggleButton.setText(recognitionMode ? "Labels: ON" : "Labels: OFF");
        setToggleBackground(recognitionToggleButton, recognitionMode);
        recognitionToggleButton.setTextColor(recognitionMode ? Color.WHITE : TEXT);
        recognitionToggleButton.setTypeface(
                recognitionMode ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** v2.1.5: Routines as their own Settings section (extracted
     * verbatim from buildV19Card — same views, same handlers,
     * same refresh call). */
    private void buildRoutinesCard(LinearLayout root) {
        LinearLayout card = card();
        card.addView(cardTitle("Routines"));
        card.addView(note("Daily, at a time you pick. \"Arrive home\" wakes the TV from standby and "
                + "opens TiviMate; \"Bedtime\" puts it to sleep. These are TIME-based, not "
                + "location-based — there is no geofence (that needs Google Play Services). "
                + "Wake works from standby only: a fully-off TV cannot hear the network."));
        LinearLayout arriveRow = horizontal();
        arriveTimeEdit = makeEdit("19:00", InputType.TYPE_CLASS_DATETIME);
        arriveTimeEdit.setText(routineStore == null ? "19:00" : routineStore.arriveHomeTimeText());
        arriveTimeEdit.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        arriveRow.addView(arriveTimeEdit);
        arriveToggleButton = optionButton("Arrive-home: OFF", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onRoutineToggleClicked(true);
            }
        });
        LinearLayout.LayoutParams atParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        atParams.leftMargin = dp(8);
        arriveToggleButton.setLayoutParams(atParams);
        arriveRow.addView(arriveToggleButton);
        card.addView(arriveRow);
        card.addView(makeButton("Run arrive-home now", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                runRoutineNow(RoutineSchedule.ROUTINE_ARRIVE_HOME);
            }
        }));
        LinearLayout bedRow = horizontal();
        bedtimeTimeEdit = makeEdit("23:00", InputType.TYPE_CLASS_DATETIME);
        bedtimeTimeEdit.setText(routineStore == null ? "23:00" : routineStore.bedtimeTimeText());
        bedtimeTimeEdit.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bedRow.addView(bedtimeTimeEdit);
        bedtimeToggleButton = optionButton("Bedtime: OFF", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                onRoutineToggleClicked(false);
            }
        });
        LinearLayout.LayoutParams btParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btParams.leftMargin = dp(8);
        bedtimeToggleButton.setLayoutParams(btParams);
        bedRow.addView(bedtimeToggleButton);
        card.addView(bedRow);
        card.addView(makeButton("Run bedtime now", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                runRoutineNow(RoutineSchedule.ROUTINE_BEDTIME);
            }
        }));
        routinesStatusView = note("");
        card.addView(routinesStatusView);
        refreshRoutinesView();
        root.addView(card);
    }


    // ---- Protocol voice mic ----

    private void onVoiceMicButtonClicked() {
        if (voiceMicStreamer != null && voiceMicStreamer.isRunning()) {
            stopVoiceMicStreamer();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                    VOICE_MIC_PERMISSION_REQUEST_CODE);
            return;
        }
        startVoiceMic();
    }

    private void startVoiceMic() {
        if (voiceMicStreamer == null) {
            return;
        }
        if (client == null || !client.isConnected()) {
            appendLog("Voice (mic): not connected — tap Connect first.");
            return;
        }
        if (!voiceMicStreamer.start()) {
            appendLog("Voice (mic) could not start — see the line above.");
        }
        refreshVoiceMicView();
    }

    private void stopVoiceMicStreamer() {
        if (voiceMicStreamer != null) {
            voiceMicStreamer.stop();
        }
        refreshVoiceMicView();
    }

    private void refreshVoiceMicView() {
        if (voiceMicButton == null) {
            return;
        }
        boolean running = voiceMicStreamer != null && voiceMicStreamer.isRunning();
        voiceMicButton.setText(running ? "Stop mic to TV" : "Start mic to TV");
        if (voiceMicStatusView != null) {
            voiceMicStatusView.setText(running
                    ? "Streaming your voice to the TV now — speak, then tap Stop."
                    : "Streams your voice to the TV over the remote protocol "
                    + "(the TV does the speech recognition). Unverified on this stick — if speaking "
                    + "does nothing on the TV, use the mic button on the Remote page instead "
                    + "(phone speech recognition, then channel match). Tap again to stop.");
        }
        // v2.0.0 main-screen mirror.
        if (mainMicChip != null) {
            mainMicChip.setText(QuickControls.micLabel(running));
            styleQuickChip(mainMicChip, running);
        }
    }

    // ---- Tilt to D-pad ----

    /** v2.0.8: the tilt on/off switch is now one face of the input
     * mode selector — enabling tilt selects Tilt mode (stopping
     * the mouse), disabling it while Tilt is active returns to
     * D-pad. The toggle label + status text are refreshed by
     * refreshInputModeViews / refreshTiltViews. */
    private void setTiltEnabled(boolean enabled) {
        if (enabled) {
            setInputMode(InputMode.TILT);
        } else if (inputMode.isTilt()) {
            setInputMode(InputMode.DPAD);
        } else {
            tiltEnabled = false;
            refreshTiltViews();
        }
    }

    private void startTilt() {
        if (sensorManager == null) {
            sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        }
        if (sensorManager == null) {
            appendLog("Tilt: this phone has no motion sensors.");
            tiltEnabled = false;
            return;
        }
        // v2.0.9: never register the feed twice — a second
        // registration would double-fire every key (the gravity
        // path falls through to the gyro path when its listener
        // is already set, so both would run at once).
        if (gravityListener != null || tiltListener != null) {
            return;
        }
        // v2.0.7: orientation first — the gravity vector gives a
        // pitch/roll relative to a calibrated neutral, so UP and
        // DOWN need equal travel from the user's actual hold. The
        // gyro integrator's bias drift is what made DOWN harder
        // than UP; it stays only for phones with no gravity sensor.
        gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (gravitySensor != null && gravityListener == null) {
            tiltUsingOrientation = true;
            tiltControl.beginCalibration(android.os.SystemClock.uptimeMillis());
            if (tiltStatusView != null) {
                tiltStatusView.setText("Tilt ON — calibrating: hold the phone still a moment, "
                        + "then tilt to move. (Not a mouse.)");
            }
            gravityListener = new SensorEventListener() {
                @Override
                public void onSensorChanged(SensorEvent event) {
                    float[] angles = TiltControl.anglesFromGravity(
                            event.values[0], event.values[1], event.values[2]);
                    if (angles == null) {
                        return; // Too close to flat for pitch/roll to mean anything.
                    }
                    if (tiltControl.isCalibrating()) {
                        boolean wasCalibrating = true;
                        tiltControl.feed(angles[0], angles[1],
                                android.os.SystemClock.uptimeMillis());
                        if (wasCalibrating && !tiltControl.isCalibrating()
                                && tiltStatusView != null) {
                            // v2.1.2: a forced neutral (taken while
                            // moving) is named on the spot, so the
                            // user knows to Recenter while still.
                            tiltStatusView.setText(tiltControl.calibrationForced()
                                    ? "Tilt ON — neutral was taken while the phone was moving. "
                                    + "Hold it still and tap Recenter, then tilt to move."
                                    : "Tilt ON — tilt to move, tap the pad for OK. "
                                    + "(Not a mouse.)");
                        }
                        return;
                    }
                    if (rearTapDetector != null
                            && rearTapDetector.isOutputSuppressed(
                                    android.os.SystemClock.uptimeMillis())) {
                        return; // A rear-tap candidate owns this interval.
                    }
                    // v2.0.8: mutual exclusion — the tilt feed fires
                    // only while Tilt is the active input mode.
                    // Moving the phone for the air-mouse must never
                    // fire D-pad keys (7 Nov 2026 home test).
                    if (!inputMode.allowsTilt(tiltEnabled)) {
                        return;
                    }
                    int key = tiltControl.feed(angles[0], angles[1],
                            android.os.SystemClock.uptimeMillis());
                    if (key != GyroPointer.NO_DIRECTION && client != null && client.isConnected()) {
                        noteTiltFired(key);
                        String label = key == GyroPointer.KEY_DPAD_UP ? "Up"
                                : key == GyroPointer.KEY_DPAD_DOWN ? "Down"
                                : key == GyroPointer.KEY_DPAD_LEFT ? "Left" : "Right";
                        client.sendKey(key, label + " (tilt)");
                    }
                }

                @Override
                public void onAccuracyChanged(Sensor sensor, int accuracy) {
                }
            };
            sensorManager.registerListener(gravityListener, gravitySensor,
                    SensorManager.SENSOR_DELAY_GAME);
            updateRearTapListeners();
            return;
        }
        // Fallback: the v1.9.0 gyro integrator (known limitation:
        // sensor bias integrates toward UP over time; the
        // orientation path above is the fix).
        tiltUsingOrientation = false;
        gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        if (gyroSensor == null) {
            appendLog("Tilt: this phone has no gyroscope — tilt needs one; use the on-screen D-pad.");
            tiltEnabled = false;
            if (tiltToggleButton != null) {
                tiltToggleButton.setText("Tilt: OFF");
            }
            return;
        }
        if (tiltListener != null) {
            return;
        }
        lastTiltEventNs = -1;
        tiltAccumulator.reset();
        tiltListener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                if (lastTiltEventNs < 0) {
                    lastTiltEventNs = event.timestamp;
                    return;
                }
                float dt = (event.timestamp - lastTiltEventNs) / 1_000_000_000f;
                lastTiltEventNs = event.timestamp;
                if (rearTapDetector != null
                        && rearTapDetector.isOutputSuppressed(
                                android.os.SystemClock.uptimeMillis())) {
                    return;
                }
                // v2.0.8: mutual exclusion — see the gravity feed above.
                if (!inputMode.allowsTilt(tiltEnabled)) {
                    return;
                }
                int key = tiltAccumulator.feed(event.values[0], event.values[1], event.values[2],
                        dt, android.os.SystemClock.uptimeMillis());
                if (key != GyroPointer.NO_DIRECTION && client != null && client.isConnected()) {
                    noteTiltFired(key);
                    String label = key == GyroPointer.KEY_DPAD_UP ? "Up"
                            : key == GyroPointer.KEY_DPAD_DOWN ? "Down"
                            : key == GyroPointer.KEY_DPAD_LEFT ? "Left" : "Right";
                    client.sendKey(key, label + " (tilt)");
                }
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
            }
        };
        sensorManager.registerListener(tiltListener, gyroSensor, SensorManager.SENSOR_DELAY_GAME);
        updateRearTapListeners();
    }

    private void stopTilt() {
        if (sensorManager != null && tiltListener != null) {
            try {
                sensorManager.unregisterListener(tiltListener);
            } catch (Exception ignored) {
            }
        }
        tiltListener = null;
        if (sensorManager != null && gravityListener != null) {
            try {
                sensorManager.unregisterListener(gravityListener);
            } catch (Exception ignored) {
            }
        }
        gravityListener = null;
        tiltUsingOrientation = false;
        tiltControl.reset();
        updateRearTapListeners();
    }

    /** v2.0.7: re-runs tilt calibration from the current hold.
     * The explicit "Recenter" action — the neutral follows the
     * user's grip, not a fixed zero. */
    private void recenterTilt() {
        if (!tiltEnabled || !tiltUsingOrientation) {
            return;
        }
        tiltControl.beginCalibration(android.os.SystemClock.uptimeMillis());
        // v2.1.2: the counters belong to the neutral being
        // replaced — a fresh neutral starts a fresh count.
        tiltFiredUp = 0;
        tiltFiredDown = 0;
        tiltFiredLeft = 0;
        tiltFiredRight = 0;
        refreshTiltCounts();
        if (tiltStatusView != null) {
            tiltStatusView.setText("Tilt — recalibrating: hold the phone still a moment.");
        }
        appendLog("Tilt: recalibrating neutral from the current hold.");
    }

    /** v2.1.2: counts one tilt-sent key per direction, for the
     * home-test measurement — tilt each direction and read the
     * counts, instead of judging by feel. */
    private void noteTiltFired(int key) {
        if (key == GyroPointer.KEY_DPAD_UP) {
            tiltFiredUp++;
        } else if (key == GyroPointer.KEY_DPAD_DOWN) {
            tiltFiredDown++;
        } else if (key == GyroPointer.KEY_DPAD_LEFT) {
            tiltFiredLeft++;
        } else if (key == GyroPointer.KEY_DPAD_RIGHT) {
            tiltFiredRight++;
        }
        refreshTiltCounts();
    }

    private void refreshTiltCounts() {
        if (tiltCountsView != null) {
            tiltCountsView.setText("Sent by tilt — Up " + tiltFiredUp
                    + " · Down " + tiltFiredDown
                    + " · Left " + tiltFiredLeft
                    + " · Right " + tiltFiredRight + ".");
        }
    }

    // ---- Live tilt readout (v2.0.9) ----

    /** Registers the readout-only gravity listener while the Tilt
     * tab is open. Separate from the key-sending feed: it reads
     * the same sensor but never sends anything, so the readout
     * can show live angles (and the gate) even while tilt itself
     * is paused in D-pad mode. */
    private void startTiltReadout() {
        if (tiltReadoutListener != null || tiltReadoutView == null) {
            return;
        }
        if (sensorManager == null) {
            sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        }
        if (sensorManager == null) {
            return;
        }
        Sensor gravity = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (gravity == null) {
            tiltReadoutView.setText("No motion sensor on this phone — tilt cannot work.");
            return;
        }
        tiltReadoutListener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                updateTiltReadout(event.values[0], event.values[1], event.values[2]);
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
            }
        };
        sensorManager.registerListener(tiltReadoutListener, gravity,
                SensorManager.SENSOR_DELAY_GAME);
    }

    private void stopTiltReadout() {
        if (sensorManager != null && tiltReadoutListener != null) {
            try {
                sensorManager.unregisterListener(tiltReadoutListener);
            } catch (Exception ignored) {
            }
        }
        tiltReadoutListener = null;
    }

    /** One readout sample: angles vs the calibrated neutral (raw
     * angles before calibration), the key that would fire, and
     * the gate holding keys back. Throttled to ~7 updates a
     * second and only writes the view when the text changed, so
     * the readout never churns the layout. */
    private void updateTiltReadout(float gx, float gy, float gz) {
        long nowMs = android.os.SystemClock.uptimeMillis();
        if (nowMs - lastTiltReadoutMs < 150) {
            return;
        }
        lastTiltReadoutMs = nowMs;
        if (tiltReadoutView == null) {
            return;
        }
        float[] angles = TiltControl.anglesFromGravity(gx, gy, gz);
        if (angles == null) {
            setTiltReadoutText("Hold the phone upright — too flat to read tilt.");
            return;
        }
        float dPitch;
        float dRoll;
        if (tiltControl.hasNeutral()) {
            float[] neutral = tiltControl.neutral();
            dPitch = angles[0] - neutral[0];
            dRoll = angles[1] - neutral[1];
        } else {
            dPitch = angles[0];
            dRoll = angles[1];
        }
        int wouldSend = TiltControl.directionAboveThreshold(dPitch, dRoll);
        String gate = TiltReadout.gateReason(tiltControl.isCalibrating(),
                tiltControl.hasNeutral(), inputMode.allowsTilt(tiltEnabled),
                client != null && client.isConnected(), inputMode.label());
        setTiltReadoutText(TiltReadout.line((float) Math.toDegrees(dPitch),
                (float) Math.toDegrees(dRoll), wouldSend, gate));
        // v2.1.2: the mouse-reports line rides the readout tick,
        // so the count moves while the mouse runs.
        refreshMouseReportsView();
        // v2.1.2: keep the neutral line current — it is the
        // diagnostic for a biased calibration.
        if (tiltNeutralView != null) {
            String neutralText;
            if (tiltControl.hasNeutral()) {
                float[] neutral = tiltControl.neutral();
                neutralText = TiltReadout.neutralLine(
                        (float) Math.toDegrees(neutral[0]),
                        (float) Math.toDegrees(neutral[1]),
                        tiltControl.calibrationSpreadDeg(),
                        tiltControl.calibrationForced());
            } else if (tiltControl.isCalibrating()) {
                neutralText = "Neutral: calibrating — hold the phone still.";
            } else {
                neutralText = "Neutral: none yet — tap Tilt, hold still a moment.";
            }
            if (!neutralText.equals(tiltNeutralView.getText().toString())) {
                tiltNeutralView.setText(neutralText);
            }
        }
    }

    private void setTiltReadoutText(String text) {
        if (tiltReadoutView != null
                && !text.equals(tiltReadoutView.getText().toString())) {
            tiltReadoutView.setText(text);
        }
    }

    // ---- Rear double/triple-tap (v2.0.7, experimental) ----

    /** The detector, built once and reused: its arbiter state must
     * survive listener restarts (a restart mid-double-tap must not
     * lose the first tap). */
    private RearTapDetector rearTapDetector() {
        if (rearTapDetector == null) {
            rearTapDetector = new RearTapDetector(new RearTapDetector.Listener() {
                @Override
                public void onDoubleTap() {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            onRearDoubleTap();
                        }
                    });
                }

                @Override
                public void onTripleTap() {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            onRearTripleTap();
                        }
                    });
                }

                @Override
                public void onOutputSuppressed(final long untilMs) {
                    // Forward the suppression window to the HID
                    // service: the air-mouse drops this interval's
                    // movement instead of replaying it.
                    if (hidService != null) {
                        hidService.setMouseSuppressedUntil(untilMs);
                    }
                }
            });
        }
        return rearTapDetector;
    }

    /** Double rear tap = one logical OK: a Bluetooth click in
     * air-mouse mode, Wi-Fi DPAD_CENTER in tilt mode (a mouse
     * click is not a reliable substitute for focused-item OK in
     * tilt). Nothing fires in the synthetic test mode. */
    private void onRearDoubleTap() {
        if (hidService != null && hidService.isSyntheticTestMode()) {
            return;
        }
        suppressTiltTapOkUntilMs = android.os.SystemClock.uptimeMillis() + 400L;
        boolean mouseOn = hidService != null
                && hidService.mode() == HidDeviceService.Mode.MOUSE;
        if (mouseOn) {
            hidService.sendMouseClick();
            appendLog("Rear double-tap — click (air-mouse).");
        } else if (inputMode.allowsTilt(tiltEnabled) && client != null && client.isConnected()) {
            client.sendKey(RemoteMessages.KEY_DPAD_CENTER, "OK (rear double-tap)");
            appendLog("Rear double-tap — OK (tilt).");
        }
    }

    /** Triple rear tap = Back, in both modes (Wi-Fi). */
    private void onRearTripleTap() {
        if (hidService != null && hidService.isSyntheticTestMode()) {
            return;
        }
        if (client != null && client.isConnected()) {
            client.sendKey(RemoteMessages.KEY_BACK, "Back (rear triple-tap)");
            appendLog("Rear triple-tap — Back.");
        }
    }

    /** Registers the rear-tap sensors exactly when some motion
     * mode that uses them is live (tilt and/or air-mouse) and the
     * experimental setting is on. v2.0.8: "live" follows the input
     * mode selector, not the raw flags — a mode that was stopped
     * by selecting another must not keep its sensors armed. The
     * synthetic test mode disables tap dispatch (see the callbacks
     * above). */
    private void updateRearTapListeners() {
        boolean want = rearTapsEnabled
                && (inputMode.allowsTilt(tiltEnabled)
                        || (hidService != null
                                && inputMode.allowsMouse(
                                        hidService.mode() == HidDeviceService.Mode.MOUSE)));
        if (!want) {
            stopRearTapListeners();
            return;
        }
        if (sensorManager == null) {
            sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        }
        if (sensorManager == null) {
            return;
        }
        if (tapAccelListener == null) {
            // Linear acceleration already has gravity removed; fall
            // back to the raw accelerometer (the detector removes
            // gravity itself with a slow low-pass).
            tapAccelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
            if (tapAccelSensor == null) {
                tapAccelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            }
            if (tapAccelSensor == null) {
                appendLog("Rear taps: this phone has no accelerometer — taps stay off.");
                return;
            }
            tapAccelListener = new SensorEventListener() {
                @Override
                public void onSensorChanged(SensorEvent event) {
                    rearTapDetector().feed(event.values[0], event.values[1], event.values[2],
                            lastTapGyroMag, event.timestamp / 1_000_000L);
                }

                @Override
                public void onAccuracyChanged(Sensor sensor, int accuracy) {
                }
            };
            // SENSOR_DELAY_FASTEST: the 5–40 ms impulse width needs
            // ~200 Hz sampling to resolve. Only while a motion mode
            // is live (see updateRearTapListeners).
            sensorManager.registerListener(tapAccelListener, tapAccelSensor,
                    SensorManager.SENSOR_DELAY_FASTEST);
        }
        if (tapGyroListener == null) {
            tapGyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
            if (tapGyroSensor != null) {
                tapGyroListener = new SensorEventListener() {
                    @Override
                    public void onSensorChanged(SensorEvent event) {
                        lastTapGyroMag = (float) Math.sqrt(
                                event.values[0] * event.values[0]
                                        + event.values[1] * event.values[1]
                                        + event.values[2] * event.values[2]);
                    }

                    @Override
                    public void onAccuracyChanged(Sensor sensor, int accuracy) {
                    }
                };
                sensorManager.registerListener(tapGyroListener, tapGyroSensor,
                        SensorManager.SENSOR_DELAY_GAME);
            }
        }
    }

    private void stopRearTapListeners() {
        if (sensorManager != null && tapAccelListener != null) {
            try {
                sensorManager.unregisterListener(tapAccelListener);
            } catch (Exception ignored) {
            }
        }
        tapAccelListener = null;
        if (sensorManager != null && tapGyroListener != null) {
            try {
                sensorManager.unregisterListener(tapGyroListener);
            } catch (Exception ignored) {
            }
        }
        tapGyroListener = null;
    }

    // ---- Bluetooth HID ----

    private final ServiceConnection hidConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            hidService = ((HidDeviceService.LocalBinder) service).getService();
            hidBound = true;
            // v2.0.7: apply the persisted mouse-only diagnostic flag
            // to the freshly bound service (before any registration).
            hidService.setMouseOnlyDescriptor(hidMouseOnly);
            hidService.setListener(new HidDeviceService.Listener() {
                @Override
                public void onHidStatus(final String status) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (hidStatusView != null) {
                                hidStatusView.setText(status);
                            }
                            appendLog("Bluetooth HID: " + status);
                            // v2.0.3: a new HID link may be a
                            // different TV — switch the active
                            // profile to the TV that connected.
                            // Also refreshes the one-click status.
                            if (hidService != null && hidService.isConnected()) {
                                maybeAutoSwitchProfile();
                            } else {
                                hidAutoSwitchedAddress = "";
                            }
                            refreshConnectAllStatus();
                            refreshHidView();
                        }
                    });
                }

                @Override
                public void onHidRegistered() {
                    // v2.0.1: registration happened on the HID
                    // callback thread — the discoverable prompt must
                    // be opened from the UI thread.
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            // v2.0.3: with an address saved, connect
                            // to the TV directly instead of opening
                            // the discoverable prompt and waiting for
                            // the TV to find us. v2.0.4: the
                            // wait-for-TV branch uses the guarded
                            // entry — a decline is sticky for the
                            // session (see launchDiscoverablePromptIfAllowed).
                            if (BluetoothAddress.isValid(activeBluetoothAddress())) {
                                tryDirectConnect();
                            } else {
                                launchDiscoverablePromptIfAllowed();
                            }
                        }
                    });
                }
            });
            // v2.0.2: the TV may have connected while the activity
            // was away (the service stays alive in the foreground
            // now) — the status line must say so on rebind instead
            // of keeping whatever it showed before.
            if (hidService.isConnected() && hidStatusView != null) {
                hidStatusView.setText("TV connected over Bluetooth ("
                        + hidService.connectedDeviceName() + ").");
            }
            refreshHidView();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            hidService = null;
            hidBound = false;
            refreshHidView();
        }
    };

    private void bindHidService() {
        try {
            Intent intent = new Intent(this, HidDeviceService.class);
            bindService(intent, hidConnection, Context.BIND_AUTO_CREATE);
        } catch (Exception e) {
            appendLog("Bluetooth HID service could not start: " + e.getMessage());
        }
    }

    private void unbindHidService() {
        if (hidBound) {
            try {
                if (hidService != null) {
                    hidService.setListener(null);
                }
                unbindService(hidConnection);
            } catch (Exception ignored) {
            }
            hidBound = false;
            hidService = null;
        }
    }

    /** v2.0.3: the active TV's saved Bluetooth address, or ""
     * when none is saved (or no TV is added yet). */
    private String activeBluetoothAddress() {
        if (certStore == null) {
            return "";
        }
        TvProfiles.Profile active = certStore.activeProfile();
        return active == null ? "" : active.bluetoothAddress;
    }

    /** v2.0.3: saves the TV's Bluetooth address typed in
     * Settings. Empty clears it; invalid is refused with the
     * old value kept and the field restored to it. Never
     * crashes on bad input. */
    private void onHidBtAddressSaveClicked() {
        if (hidBtAddressEdit == null) {
            return;
        }
        String typed = String.valueOf(hidBtAddressEdit.getText()).trim();
        if (typed.isEmpty()) {
            if (certStore != null && certStore.setActiveBluetoothAddress("")) {
                if (hidBtAddressNote != null) {
                    hidBtAddressNote.setText("Bluetooth address cleared — the app will wait "
                            + "for the TV to connect as before.");
                }
            }
            return;
        }
        if (!BluetoothAddress.isValid(typed)) {
            if (hidBtAddressNote != null) {
                hidBtAddressNote.setText("That doesn't look like a Bluetooth address — use "
                        + "6 pairs like AA:BB:CC:DD:EE:FF. The old value was kept.");
            }
            // Restore the field to the stored value so the bad
            // text is not mistaken for saved.
            hidBtAddressEdit.setText(activeBluetoothAddress());
            return;
        }
        if (certStore != null && certStore.setActiveBluetoothAddress(typed)) {
            if (hidBtAddressNote != null) {
                hidBtAddressNote.setText("Saved — \"Start Bluetooth HID\" will now connect "
                        + "directly to this TV first.");
            }
            hidBtAddressEdit.setText(activeBluetoothAddress());
        } else if (hidBtAddressNote != null) {
            hidBtAddressNote.setText("No TV profile to save the address on — add a TV first.");
        }
        refreshHidView();
    }

    /** v2.0.3: tries the direct connect to the saved Bluetooth
     * address. v2.0.4: the direct route NEVER falls back to the
     * discoverable prompt — a failure reports plainly and stops.
     * The 10 s delayed fallback is DELETED: it re-opened the
     * prompt after every drop, which is what filled the log
     * with "discoverable prompt declined" — twice per attempt,
     * because two taps queued two timers with no guard. With
     * no address saved this is never called. */
    private void tryDirectConnect() {
        String address = activeBluetoothAddress();
        if (!BluetoothAddress.isValid(address)) {
            if (hidStatusView != null) {
                hidStatusView.setText("Direct connect didn't reach the TV — check the TV "
                        + "is on and the address is right.");
            }
            appendLog("Bluetooth HID: direct connect stopped — no saved address.");
            return;
        }
        if (hidService == null) {
            appendLog("Bluetooth HID service is not ready yet — wait a second and tap again.");
            return;
        }
        if (bondFlowActive) {
            // One bond flow at a time — two taps can never queue two.
            if (hidStatusView != null) {
                hidStatusView.setText("Pairing already in progress — accept the pairing "
                        + "request on the TV screen.");
            }
            return;
        }
        tryBondThenConnect(address);
        refreshHidView();
    }

    /** v2.0.4: bond-before-connect. If the TV is already bonded,
     * connectDirect() runs at once (the v2.0.3 fast path). If
     * pairing is already in progress, wait for the bond
     * broadcast. Otherwise start pairing (createBond) and
     * connect only when the receiver reports BOND_BONDED. A
     * failed or declined pairing reports plainly and stops —
     * never a discoverable prompt. */
    private void tryBondThenConnect(String address) {
        String normalized = BluetoothAddress.normalize(address);
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            if (hidStatusView != null) {
                hidStatusView.setText("Turn Bluetooth on first, then tap "
                        + "\"Start Bluetooth HID\" again.");
            }
            return;
        }
        BluetoothDevice device;
        try {
            device = adapter.getRemoteDevice(normalized);
        } catch (Exception e) {
            if (hidStatusView != null) {
                hidStatusView.setText("Direct connect didn't reach the TV — check the TV "
                        + "is on and the address is right.");
            }
            appendLog("Bluetooth HID: direct connect failed for " + normalized
                    + ": " + e.getMessage());
            return;
        }
        BondFlow.Action action = BondFlow.decide(device.getBondState());
        if (action == BondFlow.Action.CONNECT_NOW) {
            if (hidService != null) {
                hidService.connectDirect(address);
            }
            return;
        }
        if (action == BondFlow.Action.WAIT_FOR_BOND) {
            startBondWait(device, normalized);
            if (hidStatusView != null) {
                hidStatusView.setText("Pairing already in progress — accept the pairing "
                        + "request on the TV screen.");
            }
            return;
        }
        // CREATE_BOND: register the wait FIRST, so a fast bond
        // result cannot be missed.
        startBondWait(device, normalized);
        if (!bondFlowActive) {
            return; // receiver could not be registered — status already set.
        }
        if (hidStatusView != null) {
            hidStatusView.setText("Pairing with the TV — accept the pairing request "
                    + "on the TV screen.");
        }
        appendLog("Bluetooth HID: pairing with " + normalized + " before connecting.");
        boolean started;
        try {
            started = device.createBond();
        } catch (Exception e) {
            finishBondWait();
            if (hidStatusView != null) {
                hidStatusView.setText("Pairing could not start: " + e.getMessage());
            }
            return;
        }
        if (!started) {
            finishBondWait();
            if (hidStatusView != null) {
                hidStatusView.setText("Pairing could not start — check Bluetooth is on "
                        + "and try again.");
            }
            appendLog("Bluetooth HID: createBond() returned false for " + normalized + ".");
        }
    }

    /** v2.0.4: arms the bond wait for one TV — registers the
     * bond receiver (once) and a 60 s timeout, both guarded so
     * two taps can never queue two flows. Callers set the
     * status line; this only arms the wait. */
    private void startBondWait(BluetoothDevice device, String normalizedAddress) {
        bondFlowActive = true;
        bondPendingAddress = normalizedAddress;
        if (!bondReceiverRegistered) {
            try {
                IntentFilter filter =
                        new IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(bondReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    registerReceiver(bondReceiver, filter);
                }
                bondReceiverRegistered = true;
            } catch (Exception e) {
                bondFlowActive = false;
                bondPendingAddress = "";
                if (hidStatusView != null) {
                    hidStatusView.setText("Could not watch for the pairing result: "
                            + e.getMessage());
                }
                return;
            }
        }
        final int generation = ++bondGeneration;
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (generation != bondGeneration || !bondFlowActive) {
                    return;
                }
                String address = bondPendingAddress;
                finishBondWait();
                if (hidStatusView != null) {
                    hidStatusView.setText("Pairing timed out — no answer from the TV. "
                            + "Check the TV screen and try again.");
                }
                appendLog("Bluetooth bond: " + address
                        + " timed out waiting for the bond.");
            }
        }, 60_000L);
    }

    /** v2.0.4: ends a bond flow — unregisters the receiver and
     * clears the pending state. Safe to call when no flow is
     * running (onDestroy). Bumps the generation so a stale
     * 60 s timeout can never fire afterwards. */
    private void finishBondWait() {
        bondGeneration++;
        bondFlowActive = false;
        bondPendingAddress = "";
        if (bondReceiverRegistered) {
            try {
                unregisterReceiver(bondReceiver);
            } catch (Exception ignored) {
            }
            bondReceiverRegistered = false;
        }
    }

    /** v2.0.3: AUTO-SWITCH — when a Bluetooth HID link comes up,
     * the TV it belongs to becomes the current profile. The
     * connected TV's address is looked up among the saved
     * profiles (per-TV addresses, Settings). A match on another
     * profile switches to it (the Wi-Fi remote follows the same
     * TV — switchProfile reconnects it). A match on the current
     * profile changes nothing. An address saved on NO profile
     * keeps the current profile and says so in the status line
     * — never switch to nothing. Runs once per link (see
     * hidAutoSwitchedAddress); the same rule covers a direct
     * connect, since the connected device is the addressed TV.
     * v2.0.4: also the host-mismatch check — the Bluetooth host
     * may still be a different physical TV from the Wi-Fi host
     * even when the address matches (the saved address was the
     * Bravia's, on the stick's profile). The connected TV's
     * Bluetooth name is stored next to the saved address and
     * compared with the active profile's name; a clear
     * difference warns in one line (BtHostMismatch). Warning
     * only — it never blocks the connection. */
    private void maybeAutoSwitchProfile() {
        if (hidService == null || certStore == null) {
            return;
        }
        String address = hidService.connectedDeviceAddress();
        if (address.isEmpty() || address.equals(hidAutoSwitchedAddress)) {
            return;
        }
        hidAutoSwitchedAddress = address;
        hidConnectedBtName = hidService.connectedDeviceName();
        TvProfiles.Profile match = certStore.profiles().findByBluetoothAddress(address);
        TvProfiles.Profile active = certStore.activeProfile();
        if (match == null) {
            String kept = active == null ? "the current TV" : active.name;
            String warning = BtHostMismatch.warning(hidConnectedBtName, kept);
            if (hidStatusView != null) {
                hidStatusView.setText(warning.isEmpty()
                        ? ("TV connected over Bluetooth, but its address is not "
                                + "saved on any TV — kept " + kept + ". Save the address "
                                + "in Settings to switch automatically.")
                        : (warning + " Its address is not saved on any TV — kept "
                                + kept + "."));
            }
            appendLog("Bluetooth HID connected to a TV with no saved address — kept "
                    + "the current profile.");
            refreshMismatchViews(); // v2.0.8: the fix button follows the BT link.
            return;
        }
        if (active != null && active.id.equals(match.id)) {
            String warning = BtHostMismatch.warning(hidConnectedBtName, active.name);
            if (!warning.isEmpty()) {
                if (hidStatusView != null) {
                    hidStatusView.setText(warning);
                }
                appendLog("Bluetooth HID: host mismatch — " + warning);
            }
            refreshMismatchViews(); // v2.0.8: same.
            return;
        }
        appendLog("Bluetooth connected to " + match.name + " — switching to that TV.");
        switchProfile(match.id);
        if (hidStatusView != null) {
            hidStatusView.setText("Bluetooth connected to " + match.name
                    + " — switched to that TV.");
        }
        refreshMismatchViews(); // v2.0.8: same.
    }

    private void startHidFlow() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            appendLog("Bluetooth mouse/gamepad needs Android 12 or newer — this phone is Android "
                    + Build.VERSION.SDK_INT + ". The Wi-Fi remote still works.");
            return;
        }
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE},
                    BLUETOOTH_PERMISSION_REQUEST_CODE);
            return;
        }
        // v2.0.2: start the service (not just bind it) so the HID
        // registration survives the activity leaving the foreground
        // while the user pairs on the TV. The service promotes
        // itself to foreground in onStartCommand; if that fails
        // the registration still proceeds bound-only and the
        // status line says so. Started before the bind check so
        // even a first tap (bind not yet complete) starts it.
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(new Intent(this, HidDeviceService.class));
            } else {
                startService(new Intent(this, HidDeviceService.class));
            }
        } catch (Exception e) {
            appendLog("Bluetooth HID keep-alive could not start: " + e.getMessage()
                    + " — keep the app open while pairing.");
        }
        if (hidService == null) {
            appendLog("Bluetooth HID service is not ready yet — wait a second and tap again.");
            return;
        }
        if (BluetoothAdapter.getDefaultAdapter() == null
                || !BluetoothAdapter.getDefaultAdapter().isEnabled()) {
            appendLog("Turn Bluetooth on first, then tap \"Start Bluetooth HID\" again.");
            return;
        }
        // v2.0.1: already registered — re-open the 120 s
        // discoverable window instead of stopping at "Already
        // registered" (v2.0.0: a lapsed window could never be
        // re-triggered without killing the app). v2.0.3: with an
        // address saved, connect to the TV directly instead.
        // v2.0.4: the wait-for-TV branch uses the guarded entry
        // — a decline is sticky for the session.
        if (hidService.isRegistered()) {
            if (BluetoothAddress.isValid(activeBluetoothAddress())) {
                tryDirectConnect();
            } else {
                launchDiscoverablePromptIfAllowed();
            }
            refreshHidView();
            return;
        }
        hidService.startHid();
        refreshHidView();
    }

    /** v2.0.1: opens the 120 s discoverable prompt (for result)
     * and shows the deadline in the Bluetooth status line, so the
     * pairing step names its own window. Also schedules a plain
     * "window ended" note when the 120 s lapse with no TV paired.
     * No-op unless HID is registered. v2.0.4: this is the
     * EXPLICIT entry — only the "Make discoverable again" button
     * calls it directly, and it clears the sticky decline flag.
     * Automatic call sites must use launchDiscoverablePromptIfAllowed(). */
    private void launchDiscoverablePrompt() {
        hidDiscoverableDeclined = false;
        if (hidService == null || !hidService.isRegistered()) {
            appendLog("Register Bluetooth HID first — tap \"Start Bluetooth HID\".");
            return;
        }
        try {
            Intent discoverable = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
            discoverable.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120);
            startActivityForResult(discoverable, DISCOVERABLE_REQUEST_CODE);
            hidDiscoverableUntilMs = System.currentTimeMillis() + 120_000L;
            if (hidStatusView != null) {
                hidStatusView.setText("Phone discoverable until "
                        + QuickControls.discoverableUntilText(hidDiscoverableUntilMs)
                        + " — on the TV: Settings > Remotes & Accessories > Add accessory, "
                        + "pick \"My TV Remote\".");
            }
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (hidService != null && hidService.isRegistered()
                            && hidService.connectedDeviceName().isEmpty()
                            && hidStatusView != null) {
                        hidStatusView.setText("Discoverable window ended — tap "
                                + "\"Make discoverable again\" to reopen it for 120 s.");
                    }
                }
            }, 120_000L);
        } catch (Exception e) {
            if (hidStatusView != null) {
                hidStatusView.setText("Could not open the discoverable prompt: " + e.getMessage()
                        + " — make the phone discoverable from Bluetooth settings instead.");
            }
        }
    }

    /** v2.0.4: the AUTOMATIC entry for the discoverable prompt —
     * used by the wait-for-TV route only (never the direct
     * route, which reports and stops instead). Once the prompt
     * is declined in a session it is never opened again
     * automatically; the user re-opens it with "Make
     * discoverable again". */
    private void launchDiscoverablePromptIfAllowed() {
        if (hidDiscoverableDeclined) {
            if (hidStatusView != null) {
                hidStatusView.setText("Discoverable was declined earlier — tap "
                        + "\"Make discoverable again\" to retry.");
            }
            appendLog("Bluetooth HID: discoverable prompt not re-opened "
                    + "(declined earlier this session).");
            return;
        }
        launchDiscoverablePrompt();
    }

    /** v2.0.3: ONE-CLICK CONNECT — one tap links the Wi-Fi
     * remote AND Bluetooth HID together, in parallel. Sides
     * already up are skipped; a tap with both up does nothing
     * except say "Already connected". If one side fails, the
     * other still connects, and the status line names the
     * failed side. The address used is the current profile's
     * saved one (startHidFlow routes to the direct connect
     * when an address is saved); a successful Bluetooth
     * connect still auto-switches the profile to the TV that
     * connected (see maybeAutoSwitchProfile). */
    private void onConnectAllClicked() {
        boolean wifiUp = connected && keysReady;
        boolean btUp = hidService != null && hidService.isConnected();
        ConnectAll.Plan plan = ConnectAll.plan(wifiUp, btUp);
        if (plan == ConnectAll.Plan.NOTHING) {
            if (connectAllStatusView != null) {
                connectAllStatusView.setText("Already connected — Wi-Fi remote and Bluetooth "
                        + "are both up.");
            }
            appendLog("Already connected — Wi-Fi remote and Bluetooth are both up.");
            return;
        }
        connectAllWifiPending = plan == ConnectAll.Plan.WIFI_ONLY
                || plan == ConnectAll.Plan.BOTH;
        connectAllBtPending = plan == ConnectAll.Plan.BLUETOOTH_ONLY
                || plan == ConnectAll.Plan.BOTH;
        refreshConnectAllStatus();
        if (connectAllWifiPending) {
            if (!certStore.isPaired() || certStore.pinnedFingerprint().isEmpty()) {
                connectAllWifiPending = false;
                appendLog("Wi-Fi can't connect — not paired yet. Pair with the TV first.");
                refreshConnectAllStatus();
            } else {
                onReconnectClicked();
            }
        }
        if (connectAllBtPending) {
            startHidFlow();
        }
        // Finalize: a side still pending then counts as failed,
        // so the status line names it instead of saying
        // "Connecting…" forever. The wait matches the route —
        // 12 s for a direct connect (its own fallback is 10 s),
        // 130 s when the TV must find us (the discoverable
        // window is 120 s). The generation stamp keeps a stale
        // finalize from clearing a newer tap's flags. A side
        // that connects late still corrects the line when its
        // own callback fires.
        final int generation = ++connectAllGeneration;
        long finalizeDelayMs = BluetoothAddress.isValid(activeBluetoothAddress())
                ? 12_000L : 130_000L;
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (generation != connectAllGeneration) {
                    return;
                }
                connectAllWifiPending = false;
                connectAllBtPending = false;
                refreshConnectAllStatus();
            }
        }, finalizeDelayMs);
    }

    /** v2.0.3: recomputes the one-click status line from the
     * live up/down state and this tap's pending flags. Called
     * whenever either side changes (Wi-Fi callbacks, HID
     * status) and by the finalize runnable. No-op before the
     * main screen is built. */
    private void refreshConnectAllStatus() {
        if (connectAllStatusView == null) {
            return;
        }
        boolean wifiUp = connected && keysReady;
        boolean btUp = hidService != null && hidService.isConnected();
        connectAllStatusView.setText(ConnectAll.status(
                wifiUp, btUp, connectAllWifiPending, connectAllBtPending));
    }

    // ---- v2.0.0 main-screen HID chips ----
    // Same behaviour as the Settings card's buttons, but as
    // toggles: tapping an active mode stops it; tapping with no
    // HID registration starts the pairing flow first.

    private void onMainMouseChipClicked() {
        if (hidService == null || !hidService.isRegistered()) {
            startHidFlow();
            return;
        }
        if (hidService.mode() == HidDeviceService.Mode.MOUSE) {
            hidService.stopMode();
        } else if (hidService.startMouse()) {
            appendLog("Air-mouse requested — move the phone to move the TV cursor.");
        }
        refreshHidView();
    }

    private void onMainGamepadChipClicked() {
        if (hidService == null || !hidService.isRegistered()) {
            startHidFlow();
            return;
        }
        if (hidService.mode() == HidDeviceService.Mode.GAMEPAD) {
            hidService.stopMode();
        } else if (hidService.startGamepad()) {
            appendLog("Gamepad requested — the buttons below send gamepad reports.");
        }
        refreshHidView();
    }

    private void refreshHidView() {
        if (hidStartButton == null) {
            return;
        }
        boolean registered = hidService != null && hidService.isRegistered();
        hidStartButton.setText(registered ? "Bluetooth HID: registered" : "Start Bluetooth HID");
        if (hidDiscoverableButton != null) {
            hidDiscoverableButton.setVisibility(registered ? View.VISIBLE : View.GONE);
            hidUnregisterButton.setVisibility(registered ? View.VISIBLE : View.GONE);
        }
        boolean connected = hidService != null && hidService.isConnected();
        boolean mouseOn = hidService != null && hidService.mode() == HidDeviceService.Mode.MOUSE;
        boolean padOn = hidService != null && hidService.mode() == HidDeviceService.Mode.GAMEPAD;
        // v2.0.6 (audit 2, Finding 3): only hidStartButton was
        // guarded — the two mode buttons and the gamepad chip are
        // created with it, but each dereference gets its own check
        // so a future layout change cannot re-open the hole.
        if (hidMouseButton != null) {
            hidMouseButton.setText(QuickControls.mouseButtonLabel(mouseOn, connected));
            styleHidControl(hidMouseButton, mouseOn, connected);
        }
        if (hidGamepadButton != null) {
            hidGamepadButton.setText(QuickControls.gamepadButtonLabel(padOn, connected));
            styleHidControl(hidGamepadButton, padOn, connected);
        }
        if (gamepadRow != null) {
            gamepadRow.setVisibility(hidService != null
                    && hidService.mode() == HidDeviceService.Mode.GAMEPAD
                    ? View.VISIBLE : View.GONE);
        }
        // v2.0.0 main-screen mirrors (v2.0.2: highlighted when the
        // BT link is up, not just when the mode is on).
        if (mainMouseChip != null) {
            mainMouseChip.setText(QuickControls.mouseLabel(mouseOn, connected));
            styleHidControl(mainMouseChip, mouseOn, connected);
        }
        if (mainGamepadChip != null) {
            mainGamepadChip.setText(QuickControls.gamepadLabel(padOn, connected));
            styleHidControl(mainGamepadChip, padOn, connected);
        }
        // v2.0.7: the synthetic toggle's label follows the service
        // (stopMode / a mode switch turns the test off), and the
        // rear-tap sensors follow the live motion modes.
        if (hidSyntheticButton != null && hidService != null) {
            boolean synthOn = hidService.isSyntheticTestMode();
            hidSyntheticButton.setText(synthOn
                    ? "Mouse test: fixed reports ON"
                    : "Mouse test: fixed reports OFF");
        }
        refreshMouseReportsView();
        updateRearTapListeners();
    }

    /** v2.1.2: the mouse-reports line — reports actually sent
     * plus how long ago the last one went out. Only writes when
     * the text changed, so the 1-second refresh never churns
     * the layout. */
    private void refreshMouseReportsView() {
        if (mouseReportsView == null) {
            return;
        }
        String text;
        if (hidService == null) {
            text = "Bluetooth mouse: service not ready.";
        } else if (!hidService.isConnected()) {
            text = "Bluetooth mouse: not connected to a TV — reports sent: "
                    + hidService.mouseReportsSent() + ".";
        } else {
            long sent = hidService.mouseReportsSent();
            long lastMs = hidService.lastMouseReportSentMs();
            String ago = lastMs <= 0
                    ? "never"
                    : ((System.currentTimeMillis() - lastMs) / 1000) + " s ago";
            text = "Bluetooth mouse: connected to " + hidService.connectedDeviceName()
                    + " · reports sent: " + sent + " (last " + ago + ").";
        }
        if (!text.equals(mouseReportsView.getText().toString())) {
            mouseReportsView.setText(text);
        }
    }

    /** A gamepad button: press on touch-down, release on touch-up. */
    private Button gamepadPressButton(String text, final int buttonBit) {
        Button button = makeButton(text, null);
        button.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        button.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (hidService == null) {
                    return false;
                }
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    hidService.setGamepadButton(buttonBit, true);
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    hidService.setGamepadButton(buttonBit, false);
                    return true;
                }
                return false;
            }
        });
        return button;
    }

    /** A gamepad D-pad button: sets the hat while held, centres on release. */
    private Button gamepadHatButton(String text, final int dpadKeyCode) {
        Button button = makeButton(text, null);
        button.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        button.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (hidService == null) {
                    return false;
                }
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    hidService.setGamepadHat(HidReportDescriptor.hatForDirection(dpadKeyCode));
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    hidService.setGamepadHat(8);
                    return true;
                }
                return false;
            }
        });
        return button;
    }

    // ---- Routines ----

    private void onRoutineToggleClicked(boolean arriveHome) {
        if (routineStore == null) {
            return;
        }
        EditText timeEdit = arriveHome ? arriveTimeEdit : bedtimeTimeEdit;
        String text = timeEdit == null ? "" : timeEdit.getText().toString();
        int[] parsed = RoutineSchedule.parseTime(text);
        if (parsed == null) {
            appendLog("Routine time must be HH:MM (24-hour), e.g. 19:00 — nothing changed.");
            return;
        }
        boolean enable;
        if (arriveHome) {
            routineStore.setArriveHomeTime(parsed[0], parsed[1]);
            enable = !routineStore.isArriveHomeEnabled();
            routineStore.setArriveHomeEnabled(enable);
        } else {
            routineStore.setBedtimeTime(parsed[0], parsed[1]);
            enable = !routineStore.isBedtimeEnabled();
            routineStore.setBedtimeEnabled(enable);
        }
        String routineId = arriveHome ? RoutineSchedule.ROUTINE_ARRIVE_HOME
                : RoutineSchedule.ROUTINE_BEDTIME;
        RoutineReceiver.schedule(this, routineId);
        appendLog("Routine \"" + (arriveHome ? "arrive-home" : "bedtime") + "\" "
                + (enable ? "ON at " + RoutineSchedule.formatTime(parsed[0], parsed[1])
                + " daily." : "OFF."));
        refreshRoutinesView();
    }

    private void runRoutineNow(String routineId) {
        Intent service = new Intent(this, RemoteCommandService.class);
        service.setAction(RemoteCommandService.ACTION_ROUTINE);
        service.putExtra(RemoteCommandService.EXTRA_ROUTINE_ID, routineId);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(service);
            } else {
                startService(service);
            }
            appendLog("Routine \"" + routineId + "\" started — watch Details for the result.");
        } catch (Exception e) {
            appendLog("Routine could not start: " + e.getMessage());
        }
    }

    private void refreshRoutinesView() {
        if (routineStore == null || arriveToggleButton == null) {
            return;
        }
        arriveToggleButton.setText(routineStore.isArriveHomeEnabled()
                ? "Arrive-home: ON" : "Arrive-home: OFF");
        bedtimeToggleButton.setText(routineStore.isBedtimeEnabled()
                ? "Bedtime: ON" : "Bedtime: OFF");
        if (routinesStatusView != null) {
            routinesStatusView.setText("Arrive-home "
                    + (routineStore.isArriveHomeEnabled()
                    ? "ON at " + routineStore.arriveHomeTimeText() + " daily (wake from standby + open TiviMate)"
                    : "off")
                    + ". Bedtime "
                    + (routineStore.isBedtimeEnabled()
                    ? "ON at " + routineStore.bedtimeTimeText() + " daily (sleep)."
                    : "off."));
        }
        // v2.0.0 main-screen mirrors.
        if (mainArriveToggle != null) {
            mainArriveToggle.setText(QuickControls.routineIndicator("Arrive-home",
                    routineStore.arriveHomeTimeText(), routineStore.isArriveHomeEnabled()));
            styleQuickChip(mainArriveToggle, routineStore.isArriveHomeEnabled());
            mainBedtimeToggle.setText(QuickControls.routineIndicator("Bedtime",
                    routineStore.bedtimeTimeText(), routineStore.isBedtimeEnabled()));
            styleQuickChip(mainBedtimeToggle, routineStore.isBedtimeEnabled());
        }
        if (mainRoutineLines != null) {
            mainRoutineLines.setText(QuickControls.routineLine("Arrive-home",
                    routineStore.arriveHomeTimeText(), routineStore.isArriveHomeEnabled())
                    + "\n" + QuickControls.routineLine("Bedtime",
                    routineStore.bedtimeTimeText(), routineStore.isBedtimeEnabled()));
        }
    }

    // ------------------------------------------------------------------
    // Details (log, hidden by default)
    // ------------------------------------------------------------------

    private void buildDetailsCard(LinearLayout root) {
        LinearLayout card = card();
        card.addView(note("My TV Remote 2.2.0 — glass redesign: Extras card, 3-column channel grid, "
                + "guarded tab swipe, Mirror tab, grouped Settings, Halo-Dial logo. "
                + "Includes the 2.0.6 Bluetooth crash fixes."));
        logToggleButton = makeButton("Details \u25B8", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                logVisible = !logVisible;
                logScroll.setVisibility(logVisible ? View.VISIBLE : View.GONE);
                if (logVisible && !reducedMotion()) {
                    logScroll.setAlpha(0f);
                    logScroll.animate().alpha(1f).setDuration(200).start();
                } else {
                    logScroll.setAlpha(1f);
                }
                logToggleButton.setText(logVisible ? "Details \u25BE" : "Details \u25B8");
            }
        });
        card.addView(logToggleButton);
        logScroll = new ScrollView(this);
        logScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(320)));
        logScroll.setBackground(glass(GLASS_FILL, 16));
        logScroll.setVisibility(View.GONE);
        logView = new TextView(this);
        logView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextColor(TEXT);
        logView.setPadding(dp(10), dp(10), dp(10), dp(10));
        logScroll.addView(logView);
        card.addView(logScroll);
        card.addView(note("If keys do nothing, paste these lines — especially RemoteConfigure / setActive."));
        root.addView(card);
    }

    /** Help, collapsed by default (v1.5.0): the only how-to text
     * in the app. Everything on the Remote page stays clean. */
    private void buildHelpCard(LinearLayout root) {
        LinearLayout card = card();
        final TextView helpText = note("Pair once with the TV's IP — after that the app "
                + "connects itself on launch and after a drop; never re-pair unless the TV "
                + "rejects the saved identity.\n\n"
                + "Channel numbers must match the selected player's own playlist/guide order, "
                + "not this list's order. Long-press a channel to fix its number.\n\n"
                + "OwnTV: open it by hand on the TV, play any channel full-screen, then tap a "
                + "channel here — the app types the number + OK. Launch stays off by default.\n\n"
                + "Typing: open a search or text box on the TV first, then use Type in the mode "
                + "row. The TV must report a text field before typing works.\n\n"
                + "Tiles: tap to open an app, long-press to edit its launch link in Settings. "
                + "CocoFlix ships empty — read its exact package on the stick "
                + "(Settings → Apps → CocoFlix) and type it in.\n\n"
                + "Open before switching (Player section, per player): ON means a channel tap "
                + "opens the player first, then sends digits; OFF means digits only, so a "
                + "launch value that drops the session can never swallow the tap. BOTH players "
                + "default OFF in v1.6.0 \u2014 every channel tap was resetting the connection, "
                + "and OFF + opening the player by hand on All Channels is the proven pattern. "
                + "If a tap drops the session after the launch, the app waits up to 15s for the "
                + "reconnect and sends the digits without re-sending the launch.\n\n"
                + "Text field (Back-first experiment, default ON): when the TV reports a text "
                + "box open in TiviMate, ONE Back is sent before the channel digits \u2014 once per "
                + "report, never repeated. Whether Back leaves All Channels is unproven; "
                + "turn it off in Settings if it misbehaves and report what happened.\n\n"
                + "More than one TV (TVs section): each TV is saved with its own pinned "
                + "certificate; the phone identity is shared. Switch closes the old session "
                + "first. Forgetting one TV never affects the others.\n\n"
                + "Network (Network section): shows the phone address and the TV address "
                + "side by side. Different networks (VPN, mobile data, guest Wi-Fi) are the "
                + "usual reason nothing connects.\n\n"
                + "OwnTV launch: the bare-package value tv.own.owntv was rejected on 30 Oct "
                + "2026 (connection reset, TV back at Home, nothing open). The market:// form "
                + "that replaced it was routed by the stick to Aptoide, which opens with a "
                + "retry screen because OwnTV is not on the Play Store (13 Nov 2026), so "
                + "market:// is gone from the app entirely. The candidate value is now the "
                + "intent: form (v2.1.7) that launches the package's launcher activity "
                + "directly, with no store involved \u2014 unproven: whether the TV's remote "
                + "service resolves intent: URIs is for the home test to decide. If it errors, "
                + "the launch log names the value.\n\n"
                + "Timings: launch wait = pause after opening the player before digits; digit "
                + "gap = pause between digits. Import: an imported playlist replaces the list; "
                + "numbers are its file order.\n\n"
                + "Remote edges: drag the left edge of the pad for channel, the right edge "
                + "for volume.\n\n"
                + "If keys do nothing, open Details above and check for the RemoteConfigure "
                + "and setActive lines.");
        helpText.setVisibility(View.GONE);
        final Button helpButton = makeButton("Help \u25B8", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pressFeedback(v);
                boolean showing = helpText.getVisibility() == View.VISIBLE;
                helpText.setVisibility(showing ? View.GONE : View.VISIBLE);
                if (!showing && !reducedMotion()) {
                    helpText.setAlpha(0f);
                    helpText.animate().alpha(1f).setDuration(200).start();
                } else {
                    helpText.setAlpha(1f);
                }
                ((Button) v).setText(showing ? "Help \u25B8" : "Help \u25BE");
            }
        });
        card.addView(helpButton);
        card.addView(helpText);
        root.addView(card);
    }

    private int launchProgress(long ms) {
        long clamped = Math.max(500L, Math.min(6000L, ms));
        return (int) ((clamped - 500L) / 100L);
    }

    private int digitProgress(long ms) {
        long clamped = Math.max(50L, Math.min(1000L, ms));
        return (int) ((clamped - 50L) / 10L);
    }

    // ------------------------------------------------------------------
    // Logos (async, never blocks key sending)
    // ------------------------------------------------------------------

    private void loadLogo(final ImageView view, final String url) {
        if (url == null || url.isEmpty()) {
            return;
        }
        // S2: keyed by stable URL; a loaded drawable is never
        // cleared on selection change, and callbacks for a
        // detached/mismatched row are ignored via the tag check.
        Bitmap cached = logoCache.get(url);
        if (cached != null) {
            logoCacheHits++;
            view.setTag(url);
            view.setImageBitmap(cached);
            return;
        }
        logoRequestsStarted++;
        view.setTag(url);
        logoExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
                    connection.setConnectTimeout(5000);
                    connection.setReadTimeout(5000);
                    connection.setInstanceFollowRedirects(true);
                    InputStream in = connection.getInputStream();
                    try {
                        final Bitmap bitmap = BitmapFactory.decodeStream(in);
                        if (bitmap != null) {
                            logoCache.put(url, bitmap);
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (url.equals(view.getTag())) {
                                        view.setImageBitmap(bitmap);
                                    }
                                }
                            });
                        }
                    } finally {
                        in.close();
                    }
                } catch (Exception ignored) {
                    // Logo failure is cosmetic: the row stays usable.
                }
            }
        });
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    private void saveSettings() {
        if (ipEdit == null) {
            return;
        }
        certStore.setLastIp(ipEdit.getText().toString().trim());
        certStore.setPorts(
                parseInt(pairPortEdit.getText().toString(), 6467),
                parseInt(cmdPortEdit.getText().toString(), 6466));
        String name = nameEdit.getText().toString().trim();
        if (!name.isEmpty()) {
            certStore.setClientName(name);
        }
        certStore.setTimings(currentLaunchDelayMs, currentDigitGapMs);
        String link = appLinkEdit.getText().toString().trim();
        if (!link.isEmpty()) {
            certStore.setAppLink(link);
        }
        // Editable shortcut slots + OwnTV launch value (v1.4.2):
        // the Settings editors only hold text until this runs, so
        // every save path (Save settings, channel taps, reconnect,
        // pair, pause) must persist them here. An emptied field
        // stores empty, and the tile then refuses with a
        // plain-words log instead of sending nothing useful.
        for (ShortcutSlots.Slot slot : ShortcutSlots.all()) {
            EditText linkEdit = slotLinkEdits.get(slot.id);
            if (linkEdit != null) {
                certStore.setShortcutLink(slot.id, linkEdit.getText().toString().trim());
            }
            EditText pkgEdit = slotPackageEdits.get(slot.id);
            if (pkgEdit != null) {
                certStore.setShortcutPackage(slot.id, pkgEdit.getText().toString().trim());
            }
        }
        if (owntvLaunchValueEdit != null) {
            String owntvValue = owntvLaunchValueEdit.getText().toString().trim();
            if (!owntvValue.isEmpty()) {
                certStore.setOwntvLaunchValue(owntvValue);
            }
        }
    }

    private void onReconnectClicked() {
        saveSettings();
        if (!certStore.isPaired() || certStore.pinnedFingerprint().isEmpty()) {
            appendLog("Not paired — tap Pair with TV first.");
            return;
        }
        TvProfiles.Profile active = certStore.activeProfile();
        // v1.8.0: a stored name resolves first — the TV may have
        // moved since last time. Falls back to the saved address
        // when the name is not found in time.
        if (active != null && !active.serviceName.isEmpty() && !discovering) {
            userRequestedDisconnect = false;
            identityRejected = false;
            pairAgainRequested = false;
            reconnectAttempts = 0;
            reconnectLoopActive = false;
            pairStatusText = "Finding " + active.serviceName + " on the Wi-Fi…";
            refreshStatusCard();
            startTvDiscovery(true);
            return;
        }
        String host = ipEdit.getText().toString().trim();
        if (host.isEmpty()) {
            host = certStore.lastIp();
        }
        if (host.isEmpty()) {
            appendLog("Enter the TV's IP first.");
            return;
        }
        userRequestedDisconnect = false;
        identityRejected = false;
        pairAgainRequested = false;
        reconnectAttempts = 0;
        reconnectLoopActive = false;
        pairStatusText = "Connecting to " + host + "…";
        refreshStatusCard();
        client.connectCommand(host, certStore.commandPort(), certStore.pinnedFingerprint());
    }

    private void onPairClicked() {
        final String host = ipEdit.getText().toString().trim();
        final int port = parseInt(pairPortEdit.getText().toString(), 6467);
        final String name = nameEdit.getText().toString().trim();
        if (host.isEmpty()) {
            appendLog("Enter the TV's IP first.");
            return;
        }
        // v1.7.0 (S5): a different address while a TV is paired
        // is usually the SAME TV on a new address — offer Update
        // IP (keeps the pairing, no code) instead of silently
        // adding a new unpaired profile. "Pair as new TV" keeps
        // the old v1.6.0 behaviour for a genuinely different TV.
        final TvProfiles.Profile activeBefore = certStore.activeProfile();
        if (activeBefore != null && activeBefore.paired
                && !host.equals(activeBefore.ip)) {
            new AlertDialog.Builder(this)
                    .setTitle("Same TV, new address?")
                    .setMessage("This TV is already paired at " + activeBefore.ip
                            + ", and the pairing is tied to the TV, not the address. "
                            + "If this is the same TV with a new IP, Update IP keeps "
                            + "the pairing — no TV code is needed. If it is a "
                            + "different TV, pair it as a new TV.")
                    .setPositiveButton("Update IP", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            updateProfileIp(activeBefore, host);
                        }
                    })
                    .setNeutralButton("Pair as new TV", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            beginPairing(host, port, name);
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        beginPairing(host, port, name);
    }

    private void beginPairing(final String host, final int port, final String name) {
        // S4 guard: pairing a DIFFERENT address while a TV is
        // already paired must not overwrite that TV's profile.
        // A new address becomes a new saved TV; the old one stays.
        TvProfiles.Profile activeBefore = certStore.activeProfile();
        if (activeBefore != null && activeBefore.paired
                && !host.equals(activeBefore.ip)) {
            TvProfiles.Profile added = certStore.addProfile(host, port,
                    parseInt(cmdPortEdit.getText().toString(), 6466));
            appendLog("A different TV address — added as " + added.name
                    + ". The previous TV (" + activeBefore.name + ") stays saved.");
        }
        saveSettings();
        pairButton.setEnabled(false);
        sendCodeButton.setEnabled(false);
        codeEdit.setEnabled(false);
        codeRequested = false;
        pairingInProgress = true;
        // S9 plain step wording: contacting, then the code step.
        pairStatusText = "Contacting TV…";
        refreshStatusCard();
        appendLog("Pairing with " + host + ":" + port + " as \"" + name + "\"…");
        appendLog("pairing engine: androidLib-patched (TLSv1.2 + software identity), service atvremote");
        background.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    libPairingHandle = client.startPairingLib(host, port,
                            name.isEmpty() ? appName() : name, certStore);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            codeEdit.setEnabled(true);
                            sendCodeButton.setEnabled(true);
                            pairButton.setEnabled(true);
                            pairingInProgress = false;
                            codeRequested = true;
                            pairStatusText = "Type the 6 characters shown on the TV";
                            refreshStatusCard();
                            codeEdit.requestFocus();
                            mainHandler.postDelayed(new Runnable() {
                                @Override
                                public void run() {
                                    InputMethodManager imm = (InputMethodManager)
                                            getSystemService(INPUT_METHOD_SERVICE);
                                    if (imm != null) {
                                        imm.showSoftInput(codeEdit, InputMethodManager.SHOW_IMPLICIT);
                                    }
                                }
                            }, 150);
                        }
                    });
                } catch (final Exception e) {
                    libPairingHandle = null;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            pairButton.setEnabled(true);
                            pairingInProgress = false;
                            codeRequested = false;
                            pairStatusText = "Pairing failed: " + e.getMessage();
                            refreshStatusCard();
                            appendLog("Pairing failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private void onSendCodeClicked() {
        final RemoteClient.LibPairingHandle handle = libPairingHandle;
        if (handle == null) {
            appendLog("No pairing in progress — tap Pair with TV first.");
            return;
        }
        final String code = codeEdit.getText().toString().trim().toUpperCase();
        sendCodeButton.setEnabled(false);
        pairStatusText = "Sending code…";
        refreshStatusCard();
        background.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String fingerprint = client.finishPairingLib(handle, code);
                    certStore.storePairing(fingerprint);
                    libPairingHandle = null;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            sendCodeButton.setEnabled(false);
                            codeEdit.setEnabled(false);
                            codeRequested = false;
                            pairAgainRequested = false;
                            identityRejected = false;
                            pairStatusText = "Paired — reconnects itself";
                            refreshStatusCard();
                            appendLog("Paired. The TV's certificate is pinned; connecting now (no second tap). Paired — reconnects itself.");
                            // One-click flow: auto-connect immediately.
                            client.connectCommand(certStore.lastIp(), certStore.commandPort(),
                                    certStore.pinnedFingerprint());
                        }
                    });
                } catch (final IllegalArgumentException e) {
                    // Code mistyped: the session stays open, let the user retry.
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            sendCodeButton.setEnabled(true);
                            pairStatusText = e.getMessage();
                            refreshStatusCard();
                            appendLog(e.getMessage());
                        }
                    });
                } catch (final Exception e) {
                    libPairingHandle = null;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            sendCodeButton.setEnabled(false);
                            codeEdit.setEnabled(false);
                            codeRequested = false;
                            pairStatusText = "Pairing failed: " + e.getMessage();
                            refreshStatusCard();
                            appendLog("Pairing failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private void onForgetConfirm() {
        new AlertDialog.Builder(this)
                .setTitle("Forget this TV?")
                .setMessage("This clears only the active TV's pairing (its pinned certificate). "
                        + "The phone identity and any other saved TVs are kept. "
                        + "You will need to pair again with this TV's code to use it.")
                .setPositiveButton("Forget TV", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        onForgetClicked();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void onForgetClicked() {
        background.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    userRequestedDisconnect = true;
                    reconnectLoopActive = false;
                    client.disconnect();
                    if (libPairingHandle != null) {
                        libPairingHandle.abort();
                        libPairingHandle = null;
                    }
                    certStore.forgetTv();
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            connected = false;
                            keysReady = false;
                            socketOpen = false;
                            wasEstablished = false;
                            identityRejected = false;
                            pairAgainRequested = false;
                            codeRequested = false;
                            autoConnectAttempted = false;
                            pairStatusText = "TV forgotten. Pair again to use the remote.";
                            refreshStatusCard();
                            appendLog("Forgot the TV: client certificate, pinned fingerprint, and pairing state cleared.");
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            appendLog("Forget TV failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    // ------------------------------------------------------------------
    // Playlist import
    // ------------------------------------------------------------------

    private void onImportUrlClicked() {
        final String urlText = playlistUrlEdit.getText().toString().trim();
        if (urlText.isEmpty()) {
            importStatusView.setText("Paste an M3U link first, or choose a file below.");
            return;
        }
        if (!urlText.startsWith("http://") && !urlText.startsWith("https://")) {
            importStatusView.setText("That link must start with http:// or https://.");
            return;
        }
        if (importRunning) {
            importStatusView.setText("An import is already running — wait, or tap Cancel import.");
            return;
        }
        beginImport();
        importStatusView.setText("Downloading the playlist…");
        background.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection connection = null;
                try {
                    connection = (HttpURLConnection) new URL(urlText).openConnection();
                    connection.setConnectTimeout(15000);
                    connection.setReadTimeout(15000);
                    connection.setInstanceFollowRedirects(true);
                    // v1.5.0: the network stream feeds the streaming
                    // parser directly through a capped stream — no
                    // whole-file buffer, no byte[] copy, no 3x memory.
                    parseAndFinish(connection.getInputStream(), urlText);
                } catch (final Exception e) {
                    importFailed("Could not download that playlist: " + e.getMessage(),
                            "Playlist download failed: " + e.getMessage());
                } finally {
                    if (connection != null) {
                        connection.disconnect();
                    }
                }
            }
        });
    }

    /** Marks an import started (UI thread only) and shows Cancel. */
    private void beginImport() {
        importRunning = true;
        importCancelled = false;
        if (importCancelButton != null) {
            importCancelButton.setVisibility(View.VISIBLE);
        }
    }

    /** Ends an import (UI thread only): hides Cancel, clears flags. */
    private void endImport() {
        importRunning = false;
        importCancelled = false;
        if (importCancelButton != null) {
            importCancelButton.setVisibility(View.GONE);
        }
    }

    /** Parses a playlist stream on the background thread with progress
     * and cancel, then hands the result to the confirm/persist step.
     * Any failure shows an error in the app — never a crash. The
     * stream is capped at MAX_PLAYLIST_BYTES (file-size cap, not a
     * channel cap): over-cap downloads fail with a plain-words
     * error instead of ballooning memory. */
    private void parseAndFinish(InputStream raw, final String urlText) {
        try {
            ChannelStore.CappedInputStream capped =
                    new ChannelStore.CappedInputStream(raw, MAX_PLAYLIST_BYTES);
            List<Channel> imported;
            try {
                imported = ChannelStore.parseM3u(capped, new ChannelStore.ParseListener() {
                    @Override
                    public void onProgress(final int channelsParsed) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                importStatusView.setText("Importing… " + channelsParsed
                                        + " channels so far. Tap Cancel import to stop.");
                            }
                        });
                    }

                    @Override
                    public boolean isCancelled() {
                        return importCancelled;
                    }
                });
            } finally {
                capped.close();
            }
            onImportParsed(imported, urlText);
        } catch (final ChannelStore.ImportCancelled cancelled) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    importStatusView.setText("Import cancelled after "
                            + cancelled.channelsParsed
                            + " channels. Your current channel list is unchanged.");
                    appendLog("Playlist import cancelled by the user after "
                            + cancelled.channelsParsed + " channels; current list kept.");
                    endImport();
                }
            });
        } catch (final Exception e) {
            importFailed("Could not read that playlist: " + e.getMessage(),
                    "Playlist import failed: " + e.getMessage());
        }
    }

    /** Shared failure path (any thread): status + log, list unchanged. */
    private void importFailed(final String status, final String log) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                importStatusView.setText(status
                        + ". Your current channel list is unchanged.");
                appendLog(log);
                endImport();
            }
        });
    }

    /** Runs on the background thread after a successful parse. Large
     * playlists ask first (UI thread), before anything is persisted
     * or the current list is replaced. */
    private void onImportParsed(final List<Channel> imported, final String urlText) {
        if (imported == null || imported.isEmpty()) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    importStatusView.setText("That playlist had no channels in it. "
                            + "Your current channel list is unchanged.");
                    appendLog("Playlist import: no channels found; current list kept.");
                    endImport();
                }
            });
            return;
        }
        if (imported.size() > LARGE_PLAYLIST_CONFIRM) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Large playlist")
                            .setMessage("This playlist has " + imported.size()
                                    + " channels. Large lists can be slow to browse — "
                                    + "search still finds every channel. Import anyway?")
                            .setPositiveButton("Import anyway", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    persistImport(imported, urlText);
                                }
                            })
                            .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    importStatusView.setText("Import cancelled — "
                                            + "your current channel list is unchanged.");
                                    appendLog("Large playlist import declined ("
                                            + imported.size()
                                            + " channels); current list kept.");
                                    endImport();
                                }
                            })
                            .setCancelable(false)
                            .show();
                }
            });
            return;
        }
        persistImport(imported, urlText);
    }

    /** Serializes + persists OFF the main thread (v1.5.0 crash fix:
     * the multi-MB serialize + prefs write used to run in
     * finishImport on the UI thread), then reloads on the UI thread. */
    private void persistImport(final List<Channel> imported, final String urlText) {
        background.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    certStore.setImportedChannels(ChannelStore.serialize(imported), urlText);
                } catch (final Exception e) {
                    importFailed("Could not save that playlist: " + e.getMessage(),
                            "Playlist persist failed: " + e.getMessage());
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        reloadChannels();
                        importStatusView.setText("Imported " + imported.size() + " channels"
                                + (urlText.isEmpty() ? " from the file." : " from the link.")
                                + " Numbers follow the playlist order — use search for large lists.");
                        appendLog("Imported " + imported.size() + " channels"
                                + (urlText.isEmpty() ? " from a file." : " from " + urlText + "."));
                        endImport();
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void appendLog(String message) {
        // v2.0.6: post-destroy runOnUiThread posts are not cancelled
        // by mainHandler.removeCallbacksAndMessages — become a no-op.
        if (activityDestroyed || logView == null) {
            return;
        }
        logView.append(message + "\n");
        String text = logView.getText().toString();
        if (text.length() > 20000) {
            logView.setText(text.substring(text.length() - 20000));
        }
        if (logScroll != null) {
            logScroll.post(new Runnable() {
                @Override
                public void run() {
                    logScroll.fullScroll(View.FOCUS_DOWN);
                }
            });
        }
    }

    private static int parseInt(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
