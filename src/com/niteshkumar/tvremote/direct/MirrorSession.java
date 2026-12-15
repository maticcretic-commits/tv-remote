package com.niteshkumar.tvremote.direct;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * One Mirror-tab session (v2.1.0).
 *
 * <p>Owns the ADB connection to the current TV and runs two tiers
 * over it, in the same tab:</p>
 * <ul>
 *   <li><b>Stills</b> — {@code screencap -p} on a loop (min 2.5 s
 *   between frames, one in flight, identical frames skipped).
 *   Always available once ADB is connected; the fallback whenever
 *   live cannot start or dies.</li>
 *   <li><b>Live</b> — the bundled scrcpy-server jar is pushed
 *   (SHA-256 checked first — a mismatch refuses, never pushes),
 *   started with the bridge's exact arguments, and its raw H.264
 *   Annex B stream is read straight from
 *   {@code localabstract:scrcpy} (no {@code adb forward} exists
 *   on the phone — the forward's job is done by opening that
 *   stream directly). NALs are split and grouped into access
 *   units (see {@link H264AnnexB}) and handed to the decoder.</li>
 * </ul>
 *
 * <p>The session stops the moment the tab is hidden — MainActivity
 * calls {@link #stop()} from showPage/onPause/onDestroy — and
 * never runs in the background. Live failures fall back to
 * stills automatically (the tab never goes dead), and live is
 * re-attempted a bounded number of times while the tab stays
 * open, so a TV that wakes up later can still go live.</p>
 *
 * <p>Pure Java (no Android classes), so it is desktop-tested
 * against a stub adbd in TestMain. All callbacks arrive on
 * worker threads; the UI must post them to the main thread.</p>
 */
public final class MirrorSession {

    /** scrcpy-server version bundled in assets (must match the
     * jar's own version argument exactly). */
    public static final String SCRCPY_VERSION = "5.0.1";
    /** Expected SHA-256 of the bundled jar (official release
     * SHA256SUMS.txt, also verified against the GitHub API asset
     * digest by the bridge). */
    public static final String EXPECTED_JAR_SHA256 =
            "764eb6f79811d5211fe9df341120882ba9994c7a61b897d7bf3fb662e53bc536";
    public static final String REMOTE_JAR = "/data/local/tmp/scrcpy-server.jar";

    /** Live quality presets (max_size is the longer edge). */
    public static final int QUALITY_HIGH_MAX_SIZE = 1280;
    public static final int QUALITY_HIGH_BIT_RATE = 4000000;
    public static final int QUALITY_LOW_MAX_SIZE = 800;
    public static final int QUALITY_LOW_BIT_RATE = 2000000;
    public static final int MAX_FPS = 30;

    public static final int MODE_LIVE = 0;
    public static final int MODE_STILLS = 1;

    /** Min time between stills frames. */
    public static final long STILLS_INTERVAL_MS = 2500;
    /** How long to wait for the video socket / first video bytes. */
    public static final long LIVE_START_TIMEOUT_MS = 8000;
    /** Live re-attempts while the tab stays open (bounded). */
    public static final int MAX_LIVE_ATTEMPTS = 3;
    /** Gap between live re-attempts. */
    public static final long LIVE_RETRY_GAP_MS = 15000;

    public interface Listener {
        /** Plain-words status line text. */
        void onStatus(String text);

        /** The TV is showing the "Allow USB debugging?" prompt
         * for this phone's key — the user must tap Allow. */
        void onAuthWaiting();

        /** A new stills frame (PNG bytes). Identical frames are
         * never delivered twice in a row. */
        void onStillFrame(byte[] png);

        /** One DRM-probe frame (PNG bytes), from
         * {@link #probeOnce()}. The UI decodes it and checks
         * whether the screen is (near-)uniform black. */
        void onProbeFrame(byte[] png);

        /** Decoder config (SPS + PPS), sent once before the
         * first keyframe unit. */
        void onLiveConfig(byte[] sps, byte[] pps);

        /** One access unit as Annex B bytes (4-byte start code
         * before every NAL). {@code key} is true for keyframes. */
        void onLiveUnit(byte[] annexB, boolean key);

        /** Live could not start or died; stills keep running.
         * The reason is plain words for the status line. */
        void onLiveFailed(String reason);

        /** The ADB connection itself died. The session has
         * stopped; the UI should offer Retry. */
        void onError(String reason);

        /** The session has fully stopped. */
        void onStopped();
    }

    private final AdbKeyStore keys;
    private final byte[] serverJar;
    private final Listener listener;

    private volatile boolean running;
    private volatile int mode = MODE_LIVE;
    private volatile int maxSize = QUALITY_HIGH_MAX_SIZE;
    private volatile int bitRate = QUALITY_HIGH_BIT_RATE;
    private Thread workerThread;
    private AdbClient client;
    private AdbClient injectedClient;
    private String hostIp;
    private int hostPort = AdbClient.ADB_PORT;

    private AdbClient.Stream serverShell;
    private AdbClient.Stream videoStream;
    private Thread videoReaderThread;
    private volatile boolean liveRunning;
    /** True once the current live start actually received video. */
    private volatile boolean videoFlowed;
    private volatile int liveAttempts;
    private volatile long lastLiveAttemptMs;
    private byte[] lastStillPng;

    /** v2.1.0: the display name of the TV this session is for
     * ("Bedroom TV"), so the failure text can name what was
     * tried instead of showing a bare address. Set by
     * MainActivity before start(). */
    private String targetName = "";

    /** v2.1.1: true when the Remote v2 session is live to the
     * same TV — set by MainActivity. A port-5555 timeout then
     * cannot be a Wi-Fi problem: the remote proves the TV is
     * on and on the same Wi-Fi, so the timeout means ADB
     * debugging is off on the TV. */
    private volatile boolean remoteSessionLive;

    /** v2.1.1: see {@link #remoteSessionLive}. */
    public void setRemoteSessionLive(boolean live) {
        this.remoteSessionLive = live;
    }

    /** v2.1.0: name the TV for the status/failure text. */
    public void setTargetName(String name) {
        this.targetName = name == null ? "" : name;
    }

    /** v2.1.0: what the session is trying, in plain words. */
    private String triedText() {
        if (targetName.isEmpty()) {
            return ipText();
        }
        return targetName + " (" + ipText() + ")";
    }

    private String ipText() {
        return (hostIp == null ? "" : hostIp) + ":" + hostPort;
    }

    public MirrorSession(AdbKeyStore keys, byte[] serverJar, Listener listener) {
        this.keys = keys;
        this.serverJar = serverJar;
        this.listener = listener;
    }

    /** Test seam: use this already-connected client instead of
     * opening a TCP connection. The desktop tests inject a client
     * connected over piped streams (this sandbox blocks loopback
     * TCP — see AdbClient.connect(InputStream, OutputStream)).
     * Production never sets this. Public so the desktop tests
     * (default package) can set it. */
    public void setClientForTest(AdbClient c) {
        injectedClient = c;
    }

    /** Starts (or restarts) the session for a TV. Idempotent:
     * starting an already-running session for the same host just
     * switches its mode. A different host restarts it. */
    public synchronized void start(String hostIp, int port, int mode, int maxSize, int bitRate) {
        this.mode = mode;
        this.maxSize = maxSize;
        this.bitRate = bitRate;
        if (running && hostIp != null && hostIp.equals(this.hostIp) && port == hostPort) {
            return;
        }
        stopInternal();
        this.hostIp = hostIp;
        this.hostPort = port;
        this.liveAttempts = 0;
        this.lastLiveAttemptMs = 0;
        this.lastStillPng = null;
        running = true;
        workerThread = new Thread(new Worker(), "mirror-session");
        workerThread.setDaemon(true);
        workerThread.start();
    }

    /** Switches tier while running (Live ↔ Stills). A switch to
     * Live retries the live start; a switch to Stills stops the
     * video stream and stays on stills. */
    public synchronized void setMode(int mode) {
        this.mode = mode;
        if (!running) {
            return;
        }
        if (mode == MODE_STILLS) {
            stopLiveStreams();
        } else {
            // An explicit switch back to Live is a fresh retry:
            // the attempt budget restarts so a user tap always
            // gets a real try.
            liveAttempts = 0;
            lastLiveAttemptMs = 0; // re-attempt live promptly
        }
    }

    public synchronized void setQuality(int maxSize, int bitRate) {
        this.maxSize = maxSize;
        this.bitRate = bitRate;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isLive() {
        return liveRunning;
    }

    /** One screencap, delivered via {@link Listener#onProbeFrame}.
     * Best-effort: failures are silently ignored. Only runs while
     * the session is live (the probe exists to check the live
     * picture for a DRM black frame). */
    public void probeOnce() {
        final AdbClient c = client;
        if (!running || !liveRunning || c == null) {
            return;
        }
        Thread probe = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    byte[] png = c.shellOutput("screencap -p", 10000);
                    if (png != null && png.length > 8
                            && png[0] == (byte) 0x89 && png[1] == 'P'
                            && png[2] == 'N' && png[3] == 'G') {
                        listener.onProbeFrame(png);
                    }
                } catch (IOException ignored) {
                    // Best-effort only; a failed probe changes nothing.
                }
            }
        }, "mirror-probe");
        probe.setDaemon(true);
        probe.start();
    }

    /** Stops the session: video + server + connection all close.
     * Idempotent. */
    public synchronized void stop() {
        stopInternal();
    }

    private void stopInternal() {
        running = false;
        stopLiveStreams();
        AdbClient c = client;
        client = null;
        if (c != null) {
            c.close();
        }
        Thread worker = workerThread;
        workerThread = null;
        if (worker != null && worker != Thread.currentThread()) {
            try {
                worker.join(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void stopLiveStreams() {
        liveRunning = false;
        AdbClient.Stream video = videoStream;
        videoStream = null;
        if (video != null) {
            video.close();
        }
        Thread reader = videoReaderThread;
        videoReaderThread = null;
        if (reader != null && reader != Thread.currentThread()) {
            try {
                reader.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        AdbClient.Stream shell = serverShell;
        serverShell = null;
        if (shell != null) {
            shell.close();
        }
    }

    private final class Worker implements Runnable {
        @Override
        public void run() {
            // v2.1.0: this worker's own client, hoisted so the
            // finally can tell it from a newer session's client.
            AdbClient c = null;
            try {
                listener.onStatus("Connecting to " + triedText() + "…");
                if (injectedClient != null) {
                    // Test seam: already connected over pipes.
                    c = injectedClient;
                    client = c;
                } else {
                    c = new AdbClient(keys, new AdbClient.AuthListener() {
                        @Override
                        public void onAuthPromptWaiting() {
                            listener.onAuthWaiting();
                        }
                    });
                    client = c;
                    try {
                        c.connect(hostIp, hostPort, 10000, 120000);
                    } catch (AdbClient.NotAuthorisedException e) {
                        // v2.1.2: the error view keeps the plain-words
                        // diagnosis (what to tap on the TV), not the
                        // raw exception text — the status line is
                        // transient and the reason must survive on
                        // the tab until Retry.
                        String diagnosis = MirrorDiagnosis.connectFailureText(
                                targetName, hostIp, hostPort,
                                MirrorDiagnosis.FailureKind.AUTH);
                        listener.onStatus(diagnosis);
                        listener.onError(diagnosis);
                        return;
                    } catch (IOException e) {
                        // v2.1.0: say WHAT was tried and WHAT failed,
                        // in plain words he can act on — the old
                        // text was a generic "check the TV is on"
                        // whether the port refused, the TV timed
                        // out, or the address was unreachable.
                        // classify() reads the cause chain (the
                        // AdbClient wrapper chains it), so the
                        // distinction survives. v2.1.2: the error
                        // view keeps the same plain-words text.
                        String diagnosis = MirrorDiagnosis.connectFailureText(
                                targetName, hostIp, hostPort,
                                MirrorDiagnosis.classify(e), remoteSessionLive);
                        listener.onStatus(diagnosis);
                        listener.onError(diagnosis);
                        return;
                    }
                }
                // Main loop: live when asked and able, stills otherwise.
                int consecutiveStillsFailures = 0;
                while (running) {
                    if (mode == MODE_LIVE && liveAttempts < MAX_LIVE_ATTEMPTS
                            && System.currentTimeMillis() - lastLiveAttemptMs >= LIVE_RETRY_GAP_MS) {
                        lastLiveAttemptMs = System.currentTimeMillis();
                        liveAttempts++;
                        if (tryLive()) {
                            // Live ran until it died or the tab
                            // closed; fall through to stills.
                            listener.onStatus("Live video stopped — showing stills instead.");
                        }
                    }
                    if (!running) {
                        break;
                    }
                    long frameStart = System.currentTimeMillis();
                    try {
                        byte[] png = c.shellOutput("screencap -p", 10000);
                        consecutiveStillsFailures = 0;
                        if (png != null && png.length > 8
                                && png[0] == (byte) 0x89 && png[1] == 'P'
                                && png[2] == 'N' && png[3] == 'G'
                                && !sameBytes(png, lastStillPng)) {
                            lastStillPng = png;
                            listener.onStillFrame(png);
                            listener.onStatus(mode == MODE_LIVE
                                    ? "Stills · ~1 fps — live video will retry shortly."
                                    : "Stills · ~1 fps");
                        }
                    } catch (IOException e) {
                        consecutiveStillsFailures++;
                        if (consecutiveStillsFailures >= 3) {
                            listener.onStatus("Lost the connection to "
                                    + (targetName.isEmpty() ? "the TV" : targetName) + ".");
                            listener.onError("ADB connection lost: " + e.getMessage());
                            return;
                        }
                        listener.onStatus("Couldn't take a screenshot — retrying…");
                    }
                    long spent = System.currentTimeMillis() - frameStart;
                    long sleep = STILLS_INTERVAL_MS - spent;
                    if (sleep > 0) {
                        try {
                            Thread.sleep(sleep);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                }
            } finally {
                // v2.1.0: a stale worker — superseded by a newer
                // start while it was still blocked in connect —
                // must not touch the new session. Before this
                // fix its finally closed the NEW session's
                // client, cleared running and reported stop, so
                // a Retry during a slow connect killed the fresh
                // session (8 Nov 01:13 IST: "Found Bedroom TV
                // at 192.168.1.8" x3, no session). Only the
                // current worker stops live streams, closes the
                // client, clears running and reports stop. A
                // stale worker's own client was already closed
                // by stopInternal; there is nothing of its own
                // left to clean up.
                boolean stillCurrent;
                synchronized (MirrorSession.this) {
                    stillCurrent = workerThread == Thread.currentThread();
                    if (stillCurrent) {
                        workerThread = null;
                        running = false;
                        if (client == c) {
                            client = null;
                        }
                    }
                }
                if (stillCurrent) {
                    stopLiveStreams();
                    if (c != null) {
                        c.close();
                    }
                    listener.onStopped();
                }
            }
        }

        /** Attempts one live start. Returns true if live actually
         * ran (even briefly); false if it never got going (in
         * which case the reason is already reported and the
         * caller falls back to stills). */
        private boolean tryLive() {
            AdbClient c = client;
            if (c == null || !running) {
                return false;
            }
            listener.onStatus("Starting live video…");
            String jarError = checkJar();
            if (jarError != null) {
                listener.onLiveFailed(jarError);
                listener.onStatus("Live video couldn't start — showing stills instead.");
                return false;
            }
            try {
                listener.onStatus("Sending the mirror server to the TV…");
                c.pushFile(serverJar, REMOTE_JAR, 15000);
            } catch (IOException e) {
                listener.onLiveFailed("Could not send the mirror server to the TV.");
                listener.onStatus("Live video couldn't start — showing stills instead.");
                return false;
            }
            AdbClient.Stream shell;
            try {
                String cmd = "CLASSPATH=" + REMOTE_JAR + " app_process / "
                        + "com.genymobile.scrcpy.Server " + SCRCPY_VERSION
                        + " tunnel_forward=true audio=false control=false cleanup=false"
                        + " raw_stream=true"
                        + " max_size=" + maxSize
                        + " video_bit_rate=" + bitRate
                        + " max_fps=" + MAX_FPS;
                shell = c.execShell(cmd, 10000);
                serverShell = shell;
                drainInBackground(shell);
            } catch (IOException e) {
                listener.onLiveFailed("Could not start the mirror server on the TV.");
                listener.onStatus("Live video couldn't start — showing stills instead.");
                return false;
            }
            AdbClient.Stream video = null;
            long deadline = System.currentTimeMillis() + LIVE_START_TIMEOUT_MS;
            while (running && System.currentTimeMillis() < deadline) {
                try {
                    video = c.openStream("localabstract:scrcpy", 2000);
                    break;
                } catch (IOException e) {
                    // The server is not listening yet (the forward
                    // accepts before the server exists, and the
                    // stream then EOFs): retry until the deadline.
                    try {
                        Thread.sleep(250);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return false;
                    }
                }
            }
            if (video == null) {
                if (serverShell != null) {
                    serverShell.close();
                    serverShell = null;
                }
                listener.onLiveFailed("The mirror server didn't answer — is the TV awake?");
                listener.onStatus("Live video couldn't start — showing stills instead.");
                return false;
            }
            videoStream = video;
            liveRunning = true;
            videoFlowed = false;
            listener.onStatus("Live · 30 fps");
            final AdbClient.Stream videoFinal = video;
            videoReaderThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    readVideoLoop(videoFinal);
                }
            }, "mirror-video-reader");
            videoReaderThread.setDaemon(true);
            videoReaderThread.start();
            try {
                videoReaderThread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            boolean ran = videoFlowed;
            liveRunning = false;
            return ran;
        }

        /** Reads the raw H.264 stream, splits NALs, groups access
         * units, and emits them. Ends when the stream closes, the
         * session stops, or no video arrives for the start
         * timeout. */
        private void readVideoLoop(AdbClient.Stream video) {
            H264AnnexB.Splitter splitter = new H264AnnexB.Splitter();
            H264AnnexB.Grouper grouper = new H264AnnexB.Grouper();
            byte[] sps = null;
            byte[] pps = null;
            boolean configSent = false;
            boolean gotBytes = false;
            long startMs = System.currentTimeMillis();
            byte[] buf = new byte[65536];
            while (running && liveRunning) {
                long elapsed = System.currentTimeMillis() - startMs;
                if (!gotBytes && elapsed > LIVE_START_TIMEOUT_MS) {
                    listener.onLiveFailed(
                            "The mirror server sent no video — is the TV awake?");
                    break;
                }
                int n;
                try {
                    n = video.read(buf, 0, buf.length,
                            System.currentTimeMillis() + 2000);
                } catch (IOException e) {
                    // Read timeout: keep waiting for the first
                    // bytes until the deadline; after video has
                    // flowed, a timeout means the stream stalled.
                    if (!gotBytes) {
                        continue;
                    }
                    break;
                }
                if (n < 0) {
                    break;
                }
                if (n == 0) {
                    continue;
                }
                gotBytes = true;
                videoFlowed = true;
                byte[] chunk = new byte[n];
                System.arraycopy(buf, 0, chunk, 0, n);
                List<byte[]> nals = splitter.feed(chunk);
                for (byte[] nal : nals) {
                    int t = H264AnnexB.nalType(nal);
                    if (t == H264AnnexB.NAL_SPS) {
                        sps = nal;
                    } else if (t == H264AnnexB.NAL_PPS) {
                        pps = nal;
                    }
                }
                for (List<byte[]> unit : grouper.feed(nals)) {
                    boolean key = H264AnnexB.isKeyFrame(unit);
                    if (key && sps != null && pps != null && !configSent) {
                        configSent = true;
                        listener.onLiveConfig(sps, pps);
                    }
                    if (!key && !configSent) {
                        // No keyframe yet: deltas are undecodable
                        // without SPS/PPS — drop them, don't feed
                        // the decoder garbage.
                        continue;
                    }
                    listener.onLiveUnit(H264AnnexB.joinAnnexB(unit), key);
                }
            }
            // The video stream ended: stop the server shell too so
            // a stale server does not keep encoding on the TV.
            AdbClient.Stream shell = serverShell;
            serverShell = null;
            if (shell != null) {
                shell.close();
            }
            liveRunning = false;
        }

        private void drainInBackground(final AdbClient.Stream shell) {
            Thread drain = new Thread(new Runnable() {
                @Override
                public void run() {
                    byte[] buf = new byte[4096];
                    try {
                        while (running) {
                            int n = shell.read(buf, 0, buf.length,
                                    System.currentTimeMillis() + 5000);
                            if (n < 0) {
                                break;
                            }
                        }
                    } catch (IOException ignored) {
                        // The shell dying ends the drain; the video
                        // loop notices the server is gone.
                    }
                }
            }, "mirror-server-drain");
            drain.setDaemon(true);
            drain.start();
        }
    }

    /** SHA-256 check of the bundled jar. Returns a plain-words
     * refusal, or null when the jar is good. */
    private String checkJar() {
        if (serverJar == null || serverJar.length == 0) {
            return "The mirror server file is missing from the app — live video can't start.";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(serverJar);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b & 0xFF));
            }
            if (!EXPECTED_JAR_SHA256.equals(sb.toString())) {
                return "The mirror server file failed its safety check — it was not sent to the TV.";
            }
            return null;
        } catch (NoSuchAlgorithmException e) {
            return "The phone can't check the mirror server file — live video can't start.";
        }
    }

    private static boolean sameBytes(byte[] a, byte[] b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null || a.length != b.length) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) {
                return false;
            }
        }
        return true;
    }
}
