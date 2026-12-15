package com.niteshkumar.tvremote.direct;

import com.niteshkumar.tvremote.direct.proto.FramedReader;
import com.niteshkumar.tvremote.direct.proto.PairingMessages;
import com.niteshkumar.tvremote.direct.proto.Proto;
import com.niteshkumar.tvremote.direct.proto.RemoteMessages;
import com.niteshkumar.tvremote.direct.proto.VoiceFraming;
import com.niteshkumar.tvremote.direct.proto.ReconnectPolicy;
import com.niteshkumar.tvremote.direct.proto.SecretUtil;

import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.security.cert.Certificate;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;

import android.os.Looper;

import dev.mytv.remote.androidLib.AndroidRemoteContext;
import dev.mytv.remote.androidLib.pairing.PairingListener;

/**
 * TLS client for the Android TV Remote v2 protocol: pairing (port 6467)
 * and commands (port 6466). All socket work happens off the calling
 * thread, on two background executors: one runs the blocking command
 * read loop, the other runs outbound sends, so a key press can never
 * queue behind the never-ending read loop (v1.4.1 fix for "no button
 * works" — the single-executor design starved every send). The one
 * Android import is {@link Looper}, used only to tell whether the
 * calling thread is the UI thread (v2.0.8 main-thread guard below);
 * no Android behaviour is used, and the desktop tests compile
 * against a Looper stub.
 */
public final class RemoteClient {

    /** Supplies the TLS contexts and the client public key. */
    public interface SslIdentity {
        /** Context that presents the client certificate and accepts any server certificate (pairing only). */
        SSLContext pairingContext() throws Exception;

        /** Context that presents the client certificate and pins the given server fingerprint. */
        SSLContext commandContext(String pinnedFingerprint) throws Exception;

        RSAPublicKey clientPublicKey() throws Exception;
    }

    /** Callbacks delivered on background threads; callers must post to the UI thread. */
    public interface Listener {
        void onLog(String message);

        void onStatus(String status);

        void onConnected(String deviceModel, String deviceVendor);

        void onDisconnected(String reason);

        void onPowerState(boolean on);

        /** Real volume state from field 50 (RemoteSetVolumeLevel).
         * Default no-op so older callers keep compiling; v1.4.2's UI
         * overrides it to show the real level. */
        default void onVolumeLevel(int volumeMax, int volumeLevel, boolean muted) {
        }

        /** Foreground-app report from field 20 (RemoteImeKeyInject),
         * only while a TV text field is focused. Default no-op. */
        default void onImeApp(String appPackage, String appLabel) {
        }

        /** Full IME session state from field 20/22 (counters, field
         * label, field content length). Default no-op; v1.4.2's UI
         * uses it to show whether a text field is ready for typing.
         * The field value itself is never delivered here — it may
         * hold typed text such as a password. */
        default void onImeStatus(RemoteMessages.ImeStatus status) {
        }

        /** Terminal outcome of one channel sequence (v1.5.0 audit):
         * what was actually SENT (digits + submit key, launch value
         * or no-launch) or why nothing was sent. Default no-op; the
         * UI uses it to make the "Last tapped" line honest instead
         * of implying the TV changed. Fires once per sequence, on
         * the send executor. */
        default void onChannelSequenceResult(String summary) {
        }
    }

    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int STEP_TIMEOUT_SECONDS = 30;

    private final SslIdentity identity;
    private final Listener listener;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    /**
     * Outbound sends only (v1.4.1): sendKey, sendText, sendAppLink and
     * sendChannelSequence run here, in submission order, while the
     * command read loop occupies {@link #executor}. Sharing one
     * executor starved every send for the whole session, because the
     * read loop never returns. Writes themselves are still serialised
     * by {@link #writeLock} (the read loop's synchronous replies in
     * handleRemoteMessage share the same lock).
     */
    private final ExecutorService sendExecutor = Executors.newSingleThreadExecutor();
    private final Object writeLock = new Object();

    /** v2.0.5 crash fix: set by shutdown(). Once set, no new work is
     * submitted to either executor — post-destroy callbacks (a pending
     * reconnect timer, a late HID status, a held D-pad repeat) must drop
     * their send/connect quietly instead of throwing
     * RejectedExecutionException on the calling thread and killing the
     * app (the 6 Nov "app closes when I switch the tv" report). */
    private volatile boolean shutDown;
    /** v2.0.5: bumped by disconnect() / shutdown(). doConnectCommand
     * captures it at entry; if it moved by the time the TLS handshake
     * finishes, the connect was superseded by a disconnect (TV switch)
     * and the socket is abandoned instead of published as a live session
     * to the old TV. */
    private volatile long disconnectGeneration;

    private volatile SSLSocket commandSocket;
    private volatile OutputStream commandOut;
    private volatile boolean commandRunning;
    /** True once the TV's RemoteSetActive has been answered in
     * this command session (v1.5.0): the TV has accepted our
     * configure and the session is ready for keys. The
     * launch-drop retry waits for this, not just for a socket —
     * digits sent before the setActive exchange may be ignored.
     * Cleared whenever a session starts or drops. */
    private volatile boolean sessionReady;
    private volatile int negotiatedFeatures;
    private volatile boolean channelSequenceRunning;
    /** Last app-link send (v1.4.2 defensive logging): value + time,
     * so a drop or a RemoteError shortly after a launch can be
     * attributed to the launch value in the log, and a channel
     * sequence can stop instead of blindly sending digits into a
     * dead or wrong session. */
    private volatile long lastAppLinkSentAtMs;
    private volatile String lastAppLinkSent = "";

    /** Last IME session state from a field-20/22 report (v1.4.2):
     * the counters a batch edit must echo, and proof a TV text
     * field is focused. Null until the TV first reports one —
     * sendText refuses until then, instead of typing into nothing. */
    private volatile RemoteMessages.ImeStatus lastImeStatus;
    private volatile long lastImeReportAtMs;
    /** v2.1.2: when this client last sent a gated Back (UI-decided
     * or post-launch re-check). The post-launch re-check only
     * fires for a report newer than this, so one report never
     * triggers a second Back across sequences. */
    private volatile long lastGatedBackAtMs;

    /** Connection generation (v1.6.0, S1): incremented for every
     * command-session attempt. IME reports are tagged with the
     * generation they arrived in, so the UI's Back-first gate can
     * invalidate reports from dead sessions. */
    private volatile long sessionGeneration;
    /** Monotonic count of IME reports in this process. */
    private volatile long imeReportGeneration;
    /** Monotonic channel-sequence id for discriminating logs. */
    private volatile long sequenceCounter;

    /** Honest device values sent in the RemoteConfigure DeviceInfo
     * (model/vendor fields, PROTOCOL.md item 12). */
    private final String deviceModel;
    private final String deviceVendor;

    /**
     * Auto-reconnect policy (v1.4.0, "paired forever"): after an
     * unexpected drop of an established command connection, retry
     * with these backoffs, in order. Delegates to ReconnectPolicy
     * (pure Java, desktop-tested); kept here so callers use one place.
     */
    public static final int MAX_RECONNECT_ATTEMPTS = ReconnectPolicy.MAX_ATTEMPTS;

    /** Backoff before reconnect attempt {@code attempt} (0-based). */
    public static long reconnectDelayMs(int attempt) {
        return ReconnectPolicy.delayFor(attempt);
    }

    public RemoteClient(SslIdentity identity, Listener listener) {
        this(identity, listener, "Android", "TV Remote Direct");
    }

    public RemoteClient(SslIdentity identity, Listener listener,
                        String deviceModel, String deviceVendor) {
        this.identity = identity;
        this.listener = listener;
        this.deviceModel = deviceModel == null || deviceModel.isEmpty() ? "Android" : deviceModel;
        this.deviceVendor = deviceVendor == null || deviceVendor.isEmpty() ? "TV Remote Direct" : deviceVendor;
    }

    /** Submits to the connect executor, or drops the work with a log
     * line when the client is shut down (v2.0.5 crash fix: an
     * unguarded execute() throws RejectedExecutionException on the
     * calling thread — the main thread for a late reconnect timer —
     * and kills the app). */
    private boolean submitConnect(Runnable task) {
        if (shutDown) {
            listener.onLog("Connect dropped — the remote client is shut down.");
            return false;
        }
        try {
            executor.execute(task);
            return true;
        } catch (java.util.concurrent.RejectedExecutionException e) {
            listener.onLog("Connect dropped — the remote client is shut down.");
            return false;
        }
    }

    /** Same guard for the send executor (v2.0.5 crash fix). */
    private boolean submitSend(Runnable task) {
        if (shutDown) {
            listener.onLog("Send dropped — the remote client is shut down.");
            return false;
        }
        try {
            sendExecutor.execute(task);
            return true;
        } catch (java.util.concurrent.RejectedExecutionException e) {
            listener.onLog("Send dropped — the remote client is shut down.");
            return false;
        }
    }

    /** True after shutdown() — desktop-tested (v2.0.5). */
    public boolean isShutdown() {
        return shutDown;
    }

    /** v2.0.8 main-thread guard: true when the calling thread is
     * Android's main (UI) thread. The 7 Nov 2026 23:26 crash was a
     * NetworkOnMainThreadException from a TLS socket write on
     * thread=main — every public entry that can touch the network
     * checks this. On a JVM with no Looper (desktop tests) this is
     * false; a Looper that throws is also false, never a crash. */
    public static boolean isMainThread() {
        try {
            Looper main = Looper.getMainLooper();
            return main != null && Looper.myLooper() == main;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Throws when called on the main thread: the method blocks on
     * sockets or latches (up to ~100 s), and any socket write there
     * throws NetworkOnMainThreadException. Callers must run these on
     * a background thread (all current callers already do). */
    private static void requireNotMainThread(String method) {
        if (isMainThread()) {
            throw new IllegalStateException(
                    method + " must not be called on the main thread");
        }
    }

    /** Current disconnect generation — desktop-tested (v2.0.5). */
    public long disconnectGeneration() {
        return disconnectGeneration;
    }

    // ------------------------------------------------------------------
    // Pairing
    // ------------------------------------------------------------------

    /** A pairing session in progress: handshake done, TV code awaited. */
    public static final class PairingSession {
        final SSLSocket socket;
        final OutputStream out;
        final BlockingQueue<byte[]> queue = new LinkedBlockingQueue<byte[]>();
        final Certificate serverCertificate;
        final RSAPublicKey serverKey;
        volatile boolean readerDone;
        /** Receive diagnostics, updated only by waitFor(): framed messages
         * received so far, their total bytes, and the distinct OuterMessage
         * sub-message field numbers seen, in order of first arrival. */
        volatile int messagesReceived;
        volatile long bytesReceived;
        final List<Integer> fieldsSeen = new ArrayList<Integer>();
        volatile boolean firstMessageLogged;
        private final Thread readerThread;

        PairingSession(SSLSocket socket, OutputStream out, Certificate serverCertificate,
                       RSAPublicKey serverKey, Thread readerThread) {
            this.socket = socket;
            this.out = out;
            this.serverCertificate = serverCertificate;
            this.serverKey = serverKey;
            this.readerThread = readerThread;
        }

        void close() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    /**
     * Runs the pairing handshake up to the point where the TV shows its
     * code. Must be called on a background thread. Returns the session,
     * or throws with a plain-words message.
     */
    public PairingSession startPairing(final String host, final int port, final String clientName)
            throws Exception {
        requireNotMainThread("startPairing");
        listener.onStatus("Pairing: connecting to " + host + ":" + port + "…");
        SSLSocket socket = (SSLSocket) identity.pairingContext().getSocketFactory()
                .createSocket();
        configureTls12(socket, "Pairing");
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        socket.setSoTimeout(0);
        try {
            socket.startHandshake();
            listener.onLog("Pairing TLS session: protocol=" + socket.getSession().getProtocol()
                    + " cipher=" + socket.getSession().getCipherSuite());
        } catch (IOException e) {
            closeQuietly(socket);
            listener.onLog("TLS handshake failed (" + e.getClass().getSimpleName() + "): " + e.getMessage()
                    + " — socket was " + describeSocket(socket));
            throw new IOException("TLS handshake failed (" + e.getClass().getSimpleName() + "): " + e.getMessage(), e);
        }
        Certificate[] peer = socket.getSession().getPeerCertificates();
        if (peer == null || peer.length == 0) {
            closeQuietly(socket);
            throw new IOException("TV sent no certificate");
        }
        Certificate serverCert = peer[0];
        if (!(serverCert.getPublicKey() instanceof RSAPublicKey)) {
            closeQuietly(socket);
            throw new IOException("TV certificate key is not RSA — cannot pair");
        }
        final RSAPublicKey serverKey = (RSAPublicKey) serverCert.getPublicKey();
        OutputStream out = socket.getOutputStream();
        final BlockingQueue<byte[]> queue = new LinkedBlockingQueue<byte[]>();
        final PairingSession[] holder = new PairingSession[1];
        Thread reader = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    FramedReader reader = new FramedReader(socket.getInputStream());
                    while (true) {
                        byte[] msg = reader.readMessage();
                        if (msg == null) {
                            break;
                        }
                        queue.put(msg);
                    }
                } catch (Exception e) {
                    // Connection closed or corrupt data: unblock waiters.
                    queue.offer(new byte[0]);
                } finally {
                    if (holder[0] != null) {
                        holder[0].readerDone = true;
                    }
                }
            }
        }, "pairing-reader");
        reader.setDaemon(true);
        PairingSession session = new PairingSession(socket, out, serverCert, serverKey, reader);
        holder[0] = session;
        reader.start();
        try {
            sendFramed(session, PairingMessages.pairingRequest(clientName));
            listener.onLog("Sent PairingRequest (service " + PairingMessages.SERVICE_NAME + ", client " + clientName + ")");
            listener.onLog("Secure connection open — waiting for the TV's pairing reply…");
            PairingMessages.Outer ack = waitFor(session, PairingMessages.FIELD_PAIRING_REQUEST_ACK,
                    "pairing acknowledgement");
            String serverName = PairingMessages.parseServerName(ack.subMessage);
            listener.onLog("TV answered: " + (serverName == null || serverName.isEmpty() ? "(no name)" : serverName));

            sendFramed(session, PairingMessages.options());
            listener.onLog("Sent Options (hexadecimal code, 6 characters, role input)");
            // The TV's Options message may already be queued; wait for it.
            waitFor(session, PairingMessages.FIELD_OPTIONS, "TV options");

            sendFramed(session, PairingMessages.configuration());
            listener.onLog("Sent Configuration (hexadecimal, 6 characters, role input)");
            waitFor(session, PairingMessages.FIELD_CONFIGURATION_ACK, "configuration acknowledgement");
            listener.onStatus("Pairing: enter the 6-character code shown on the TV");
            listener.onLog("TV should now show a 6-character code over whatever is showing on the TV. Enter it and tap Send code.");
            return session;
        } catch (Exception e) {
            session.close();
            throw e;
        }
    }

    /**
     * Sends the pairing secret for the entered code and waits for the
     * SecretAck. Returns the server certificate SHA-256 fingerprint to
     * pin. Must be called on a background thread.
     */
    public String finishPairing(PairingSession session, String code) throws Exception {
        requireNotMainThread("finishPairing");
        SecretUtil.validateCode(code);
        RSAPublicKey clientKey = identity.clientPublicKey();
        if (!SecretUtil.codeMatches(clientKey, session.serverKey, code)) {
            throw new IllegalArgumentException(
                    "Code does not match — check the code on the TV and try again (nothing was sent)");
        }
        byte[] digest = SecretUtil.computeSecret(clientKey, session.serverKey, code);
        sendFramed(session, PairingMessages.secret(digest));
        listener.onLog("Sent pairing secret (32-byte SHA-256)");
        PairingMessages.Outer ack = waitFor(session, PairingMessages.FIELD_SECRET_ACK, "secret acknowledgement");
        byte[] serverSecret = PairingMessages.parseSecretAck(ack.subMessage);
        boolean matches = serverSecret != null && Arrays.equals(serverSecret, digest);
        listener.onLog("TV accepted pairing. Server secret " + (matches ? "matches" : "differs (accepted; see PROTOCOL.md)") + ".");
        String fingerprint = SecretUtil.certificateFingerprint(session.serverCertificate);
        session.close();
        return fingerprint;
    }

    // ------------------------------------------------------------------
    // Diagnostic pairing engine (v1.3.0-diag ONLY)
    //
    // One variable changed vs v1.2.0: the pairing engine. The pairing
    // handshake up to the code step runs through the patched androidLib
    // PairingSession (MIT, see NOTICE + PROTOCOL.md item 11) instead of
    // the hand-rolled startPairing() above. Everything else — the
    // command socket, keys, channel sequences, the UI — is untouched,
    // and the hand-rolled pairing code stays in this file, unused by
    // this build, as the fallback reference. The library session type
    // is always fully qualified below: unqualified PairingSession is
    // this class's own nested hand-rolled session type.
    // ------------------------------------------------------------------

    /** Handle for a pairing attempt driven by the patched androidLib engine. */
    public static final class LibPairingHandle {
        volatile dev.mytv.remote.androidLib.pairing.PairingSession libSession;
        final CountDownLatch secretLatch = new CountDownLatch(1);
        final CountDownLatch doneLatch = new CountDownLatch(1);
        volatile Exception pairFailure;
        volatile Certificate serverCertificate;
        volatile RSAPublicKey serverKey;
        volatile String fingerprint;

        /** Ends a blocked pairing wait promptly (Forget TV). */
        public void abort() {
            dev.mytv.remote.androidLib.pairing.PairingSession s = libSession;
            if (s != null) {
                s.abort();
            }
        }
    }

    private static final String PAIRING_GUIDANCE =
            "TV accepted the secure connection but sent no pairing reply"
            + " — the Remote Service may be asleep or not accepting pairing."
            + " Wake the TV and try again. The pairing code appears on the TV"
            + " over whatever is showing — the Home screen is not required.";

    private String libDiagnostics(LibPairingHandle handle) {
        dev.mytv.remote.androidLib.pairing.PairingSession s = handle.libSession;
        int messages = s == null ? 0 : s.getMessagesReceived();
        long bytes = s == null ? 0L : s.getBytesReceived();
        return messages + " message(s), " + bytes + " bytes received";
    }

    /**
     * Runs the patched androidLib pairing handshake up to the point
     * where the TV shows its code. Must be called on a background
     * thread. Returns the handle, or throws with a plain-words
     * message (including the receive diagnostics when the TV stays
     * silent).
     */
    public LibPairingHandle startPairingLib(final String host, final int port,
                                            final String clientName, final CertStore certStore)
            throws Exception {
        requireNotMainThread("startPairingLib");
        listener.onStatus("Pairing: connecting to " + host + ":" + port + "…");
        listener.onLog("pairing engine: androidLib-patched (TLSv1.2 + software identity), service atvremote");
        // Force identity creation first: the library engine loads the
        // same PKCS#12 file, and must never generate its own identity.
        certStore.clientCertificate();
        AndroidRemoteContext ctx = AndroidRemoteContext.getInstance();
        ctx.setClientName(clientName);
        ctx.setServiceName("atvremote");
        ctx.configureKeyStoreFile(certStore.identityStoreFile());
        ctx.setKeyStorePass(CertStore.identityStorePassword());

        // v2.1.9: retry the whole handshake up to 3 times — a TV
        // that is waking up gets more than one shot. Each attempt
        // uses a fresh PairingSession; the per-attempt 100s latch
        // deadline is unchanged. A retry only happens when the
        // attempt failed before the TV asked for its code — once
        // the code is requested the handle is returned, never
        // retried. Between attempts, 3s.
        final int maxAttempts = 3;
        final long retryDelayMs = 3000L;
        Exception lastFailure = new IOException("Pairing failed: no attempt completed.");
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            final LibPairingHandle handle = new LibPairingHandle();
            listener.onStatus("Pairing: connecting to " + host + ":" + port
                    + " (attempt " + attempt + " of " + maxAttempts + ")…");
            listener.onLog("Pairing attempt " + attempt + " of " + maxAttempts + "…");
            Thread pairThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    dev.mytv.remote.androidLib.pairing.PairingSession session =
                            new dev.mytv.remote.androidLib.pairing.PairingSession();
                    handle.libSession = session;
                    session.pair(host, port, new PairingListener() {
                        @Override
                        public void onSessionCreated() {
                        }

                        @Override
                        public void onPerformInputDeviceRole() {
                        }

                        @Override
                        public void onPerformOutputDeviceRole(byte[] gamma) {
                        }

                        @Override
                        public void onSecretRequested() {
                            try {
                                Certificate[] peer = handle.libSession.pairingSocket()
                                        .getSession().getPeerCertificates();
                                handle.serverCertificate = peer[0];
                                handle.serverKey = (RSAPublicKey) peer[0].getPublicKey();
                                handle.fingerprint = SecretUtil.certificateFingerprint(peer[0]);
                                listener.onLog("TV answered: pairing code requested.");
                            } catch (Exception e) {
                                handle.pairFailure = e;
                            }
                            handle.secretLatch.countDown();
                        }

                        @Override
                        public void onSessionEnded() {
                        }

                        @Override
                        public void onError(String message) {
                            listener.onLog("Pairing error: " + message);
                        }

                        @Override
                        public void onPaired() {
                            listener.onLog("TV accepted pairing (androidLib engine).");
                        }

                        @Override
                        public void onLog(String message) {
                            listener.onLog(message);
                        }
                    });
                } catch (Exception e) {
                    handle.pairFailure = e;
                } finally {
                    handle.doneLatch.countDown();
                }
            }
        }, "lib-pairing");
        pairThread.setDaemon(true);
        pairThread.start();

            long deadline = System.currentTimeMillis() + 100 * 1000L;
            boolean attemptFailed = false;
            while (true) {
                if (handle.secretLatch.getCount() == 0) {
                    if (handle.pairFailure != null) {
                        throw new IOException("Pairing failed: " + handle.pairFailure.getMessage(),
                                handle.pairFailure);
                    }
                    listener.onStatus("Pairing: enter the 6-character code shown on the TV");
                    listener.onLog("TV should now show a 6-character code over whatever is showing on the TV. Enter it and tap Send code.");
                    return handle;
                }
                if (handle.doneLatch.getCount() == 0) {
                    Exception f = handle.pairFailure;
                    String detail = f == null ? "session ended" : f.getMessage();
                    lastFailure = new IOException("Pairing failed: " + detail + " (" + libDiagnostics(handle) + "). "
                            + PAIRING_GUIDANCE, f);
                    attemptFailed = true;
                    break;
                }
                if (System.currentTimeMillis() > deadline) {
                    handle.abort();
                    lastFailure = new IOException("Pairing timed out (" + libDiagnostics(handle) + "). "
                            + PAIRING_GUIDANCE);
                    attemptFailed = true;
                    break;
                }
                Thread.sleep(200);
            }
            if (!attemptFailed) {
                // Unreachable: the loop above only exits by return or
                // by setting attemptFailed. Kept for clarity.
                break;
            }
            listener.onLog("Pairing attempt " + attempt + " of " + maxAttempts + " failed: "
                    + lastFailure.getMessage());
            if (attempt < maxAttempts) {
                Thread.sleep(retryDelayMs);
            }
        }
        throw lastFailure;
    }

    /**
     * Sends the pairing secret for the entered code through the
     * androidLib engine and waits for the SecretAck. Returns the
     * server certificate SHA-256 fingerprint to pin. Must be called
     * on a background thread. A mistyped code throws
     * IllegalArgumentException and leaves the session open for retry,
     * exactly like finishPairing().
     */
    public String finishPairingLib(LibPairingHandle handle, String code) throws Exception {
        requireNotMainThread("finishPairingLib");
        SecretUtil.validateCode(code);
        RSAPublicKey clientKey = identity.clientPublicKey();
        if (handle.serverKey == null) {
            throw new IllegalStateException("No TV key captured — pair again");
        }
        if (!SecretUtil.codeMatches(clientKey, handle.serverKey, code)) {
            throw new IllegalArgumentException(
                    "Code does not match — check the code on the TV and try again (nothing was sent)");
        }
        byte[] digest = SecretUtil.computeSecret(clientKey, handle.serverKey, code);
        handle.libSession.provideSecretBytes(digest);
        listener.onLog("Sent pairing secret (32-byte SHA-256, androidLib engine)");
        boolean done = handle.doneLatch.await(35, TimeUnit.SECONDS);
        if (!done) {
            handle.abort();
            throw new IOException("Timed out waiting for the TV to accept pairing.");
        }
        if (handle.pairFailure != null) {
            throw new IOException("Pairing failed: " + handle.pairFailure.getMessage(),
                    handle.pairFailure);
        }
        return handle.fingerprint;
    }

    /**
     * Forces TLS 1.2 on a socket and logs the enabled parameters.
     * Names only — never certificate bytes, key material, or the
     * pairing code. Must be called before connect/handshake.
     */
    private void configureTls12(SSLSocket socket, String what) {
        socket.setEnabledProtocols(new String[]{"TLSv1.2"});
        listener.onLog(what + " TLS: " + describeSocket(socket));
    }

    private static String describeSocket(SSLSocket socket) {
        return "protocols=" + Arrays.toString(socket.getEnabledProtocols())
                + " ciphers=" + Arrays.toString(socket.getEnabledCipherSuites());
    }

    private void sendFramed(PairingSession session, byte[] message) throws IOException {
        synchronized (writeLock) {
            Proto.writeFramed(session.out, message);
        }
    }

    private PairingMessages.Outer waitFor(PairingSession session, int expectedField, String what)
            throws Exception {
        long deadline = System.currentTimeMillis() + STEP_TIMEOUT_SECONDS * 1000L;
        while (true) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) {
                throw pairingTimeout(session, what);
            }
            byte[] raw = session.queue.poll(remaining, TimeUnit.MILLISECONDS);
            if (raw == null) {
                throw pairingTimeout(session, what);
            }
            if (raw.length == 0) {
                throw new IOException("Connection closed while waiting for " + what);
            }
            session.messagesReceived++;
            session.bytesReceived += raw.length;
            PairingMessages.Outer outer = PairingMessages.parseOuter(raw);
            if (!session.fieldsSeen.contains(outer.subField)) {
                session.fieldsSeen.add(outer.subField);
            }
            if (!session.firstMessageLogged) {
                session.firstMessageLogged = true;
                listener.onLog("Received first reply from the TV (field " + outer.subField
                        + ", " + raw.length + " bytes).");
            }
            if (!outer.isOk()) {
                throw new IOException("TV reported an error (status " + outer.status + ") while waiting for " + what);
            }
            if (outer.has(expectedField)) {
                return outer;
            }
            listener.onLog("Pairing: received an out-of-order message (field " + outer.subField + "), waiting for " + what);
        }
    }

    /**
     * Builds the timeout failure for a pairing step, distinguishing in
     * both the log and the thrown message between (a) no bytes at all
     * arriving from the TV after the handshake and (b) messages arriving
     * but none of them the expected one. The message is shown verbatim
     * in the UI status, so it states in plain words what to do next.
     * No secrets or certificate bytes are included.
     */
    private IOException pairingTimeout(PairingSession session, String what) {
        String guidance = "TV accepted the secure connection but sent no pairing reply"
                + " — the Remote Service may be asleep or not accepting pairing."
                + " Wake the TV and try again. The pairing code appears on the TV"
                + " over whatever is showing — the Home screen is not required.";
        String message;
        if (session.messagesReceived == 0) {
            listener.onLog("Pairing timeout waiting for " + what + " (" + STEP_TIMEOUT_SECONDS + "s)"
                    + " — no bytes at all arrived from the TV after the handshake"
                    + " (0 messages, 0 bytes received).");
            message = guidance + " (No reply at all arrived within " + STEP_TIMEOUT_SECONDS + "s.)";
        } else {
            listener.onLog("Pairing timeout waiting for " + what + " (" + STEP_TIMEOUT_SECONDS + "s)"
                    + " — received " + session.messagesReceived + " message(s), "
                    + session.bytesReceived + " bytes, but none was the " + what
                    + " (fields seen: " + session.fieldsSeen + ").");
            message = "TV sent " + session.messagesReceived + " message(s) ("
                    + session.bytesReceived + " bytes) but none was the " + what
                    + " (fields seen: " + session.fieldsSeen + "). " + guidance;
        }
        return new IOException(message);
    }

    // ------------------------------------------------------------------
    // Commands
    // ------------------------------------------------------------------

    /** Connects the command socket. Must be called on a background thread. */
    public void connectCommand(final String host, final int port, final String pinnedFingerprint) {
        submitConnect(new Runnable() {
            @Override
            public void run() {
                try {
                    doConnectCommand(host, port, pinnedFingerprint);
                } catch (Exception e) {
                    listener.onStatus("Not connected: " + e.getMessage());
                    listener.onLog("Connect failed: " + e.getMessage());
                    listener.onDisconnected(e.getMessage());
                }
            }
        });
    }

    /** Current connection generation (see {@link #sessionGeneration}). */
    public long sessionGeneration() {
        return sessionGeneration;
    }

    /** Generation of the most recent IME report (0 = none yet). */
    public long imeReportGeneration() {
        return imeReportGeneration;
    }

    /**
     * Resolves a TV host preferring an IPv4 address (v1.6.0, S10):
     * the stick is IPv4-only, and a pairing/connect attempt that
     * binds an IPv6 unspecified address ("::") has no IPv4 route
     * to the TV. Falls back to the first resolved address, or
     * null when the host does not resolve (the caller then uses
     * the hostname form and reports the real error). Public for
     * the desktop tests.
     */
    public static InetAddress resolveIPv4(String host) {
        if (host == null || host.isEmpty()) {
            return null;
        }
        try {
            InetAddress[] all = InetAddress.getAllByName(host);
            if (all.length == 0) {
                return null;
            }
            for (InetAddress address : all) {
                if (address instanceof Inet4Address) {
                    return address;
                }
            }
            return all[0];
        } catch (Exception ignored) {
            return null;
        }
    }

    private void doConnectCommand(String host, int port, String pinnedFingerprint) throws Exception {
        // v2.0.5: captured before the (blocking) connect — if a
        // disconnect lands while this connect is handshaking, the
        // socket is abandoned below instead of published.
        final long connectGen = disconnectGeneration;
        sessionGeneration++;
        listener.onStatus("Connecting to " + host + ":" + port + "…");
        SSLSocket socket = (SSLSocket) identity.commandContext(pinnedFingerprint).getSocketFactory()
                .createSocket();
        configureTls12(socket, "Command");
        InetAddress resolved = resolveIPv4(host);
        if (resolved != null && !resolved.getHostAddress().equals(host)) {
            listener.onLog("Resolved TV host " + host + " to IPv4 " + resolved.getHostAddress()
                    + " (preferring IPv4 for this IPv4-only TV).");
            socket.connect(new InetSocketAddress(resolved, port), CONNECT_TIMEOUT_MS);
        } else {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        }
        socket.setSoTimeout(0);
        try {
            socket.startHandshake();
            listener.onLog("Command TLS session: protocol=" + socket.getSession().getProtocol()
                    + " cipher=" + socket.getSession().getCipherSuite());
        } catch (IOException e) {
            closeQuietly(socket);
            listener.onLog("TLS handshake failed (" + e.getClass().getSimpleName() + "): " + e.getMessage()
                    + " — socket was " + describeSocket(socket));
            throw new IOException("TLS handshake failed (" + e.getClass().getSimpleName()
                    + ", is the TV paired with this phone?): " + e.getMessage(), e);
        }
        commandSocket = socket;
        commandOut = socket.getOutputStream();
        commandRunning = true;
        if (connectGen != disconnectGeneration) {
            // v2.0.5: a disconnect (TV switch / shutdown) landed while
            // this connect was handshaking — drop the socket instead of
            // publishing a live session to the old TV. No onDisconnected:
            // the disconnect was already accounted for by its caller.
            disconnect();
            listener.onLog("Connect abandoned — the TV was switched while connecting.");
            return;
        }
        sessionReady = false;
        negotiatedFeatures = 0;
        listener.onStatus("Connected — waiting for the TV's setup message…");
        listener.onLog("Command socket connected. Waiting for RemoteConfigure from the TV.");
        String dropReason = "Connection closed";
        try {
            FramedReader reader = new FramedReader(socket.getInputStream());
            while (commandRunning) {
                byte[] raw = reader.readMessage();
                if (raw == null) {
                    dropReason = "TV closed the connection (clean EOF — the TV ended the session)";
                    break;
                }
                handleRemoteMessage(raw);
            }
        } catch (EOFException e) {
            dropReason = "TV closed the connection (EOF — the TV ended the session mid-message)";
        } catch (IOException e) {
            if (commandRunning) {
                dropReason = "Connection lost (network error): " + e.getMessage();
            } else {
                dropReason = "Disconnected";
            }
        } finally {
            commandRunning = false;
            sessionReady = false;
            closeQuietly(socket);
            commandSocket = null;
            commandOut = null;
            // Defensive OwnTV logging (v1.4.2): a drop shortly after
            // an app-link send is called out distinctly — it is the
            // signature of a rejected launch value (bare package
            // tv.own.owntv, 30 Oct 2026: reset + Home + nothing open).
            // The auto-reconnect in the UI re-establishes the session;
            // no digits are ever re-sent after a drop (see
            // sendChannelSequence, which aborts on a mid-sequence drop).
            if (lastAppLinkSentAtMs > 0
                    && System.currentTimeMillis() - lastAppLinkSentAtMs < 10000
                    && !lastAppLinkSent.isEmpty()) {
                listener.onLog("Disconnect reason: " + dropReason + ". NOTE: this drop came "
                        + "within 10s of an app-link send (\"" + lastAppLinkSent
                        + "\") — the TV may have rejected that launch value. "
                        + "No channel digits were re-sent after the drop.");
            } else {
                listener.onLog("Disconnect reason: " + dropReason + ".");
            }
            listener.onStatus("Disconnected");
            listener.onDisconnected(dropReason);
        }
    }

    private void handleRemoteMessage(byte[] raw) throws IOException {
        RemoteMessages.Parsed parsed = RemoteMessages.parse(raw);
        switch (parsed.field) {
            case RemoteMessages.FIELD_CONFIGURE: {
                int deviceCode1 = RemoteMessages.parseConfigureCode1(parsed.body);
                String[] info = RemoteMessages.parseDeviceInfo(parsed.body);
                negotiatedFeatures = deviceCode1 & RemoteMessages.WANTED_FEATURES;
                listener.onLog("Received RemoteConfigure from TV: " + info[1] + " " + info[0]
                        + " (app " + info[2] + " " + info[3] + "), features " + deviceCode1);
                if ((deviceCode1 & RemoteMessages.FEATURE_KEY) == 0
                        || (deviceCode1 & RemoteMessages.FEATURE_APP_LINK) == 0) {
                    listener.onLog("WARNING: TV did not offer key or app-link support. If keys do nothing, clear the TV Remote Service storage on the TV and pair again.");
                }
                sendRemote(RemoteMessages.configure(negotiatedFeatures, deviceModel, deviceVendor,
                        "atvremote", "1.0.0"));
                listener.onLog("Sent RemoteConfigure (code1=" + negotiatedFeatures
                        + ", model=" + deviceModel + ", vendor=" + deviceVendor + ").");
                listener.onStatus("Connected to " + info[0]);
                listener.onConnected(info[0], info[1]);
                break;
            }
            case RemoteMessages.FIELD_SET_ACTIVE: {
                int requested = RemoteMessages.parseSetActive(parsed.body);
                listener.onLog("Received RemoteSetActive from TV: " + requested);
                sendRemote(RemoteMessages.setActive(negotiatedFeatures));
                sessionReady = true;
                listener.onLog("Sent RemoteSetActive (" + negotiatedFeatures + "). Remote is ready for keys.");
                break;
            }
            case RemoteMessages.FIELD_PING_REQUEST: {
                int val = RemoteMessages.parsePingVal(parsed.body);
                sendRemote(RemoteMessages.pingResponse(val));
                break;
            }
            case RemoteMessages.FIELD_START: {
                boolean on = RemoteMessages.parseStarted(parsed.body);
                listener.onPowerState(on);
                listener.onLog("Received RemoteStart from TV (started=" + on + "). Remote session is live.");
                break;
            }
            case RemoteMessages.FIELD_ERROR: {
                // RemoteError (field 3), logged distinctly (v1.4.2):
                // an error arriving right after an app-link send is
                // evidence the TV rejected that launch value. The
                // body is not decoded (its fields are not needed);
                // only its arrival time relative to the last launch
                // is reported, in plain words.
                if (lastAppLinkSentAtMs > 0
                        && System.currentTimeMillis() - lastAppLinkSentAtMs < 10000
                        && !lastAppLinkSent.isEmpty()) {
                    listener.onLog("TV sent RemoteError (field 3) shortly after an app-link "
                            + "send (\"" + lastAppLinkSent + "\") — the TV rejected that "
                            + "launch value. Open the app by hand first, then try again.");
                } else {
                    listener.onLog("TV sent RemoteError (field 3).");
                }
                break;
            }
            case RemoteMessages.FIELD_IME: {
                RemoteMessages.ImeStatus status = null;
                try {
                    status = RemoteMessages.parseImeStatus(parsed.body);
                } catch (Exception ignored) {
                    // A body we cannot parse is not an IME report.
                }
                if (status != null) {
                    lastImeStatus = status;
                    lastImeReportAtMs = System.currentTimeMillis();
                    imeReportGeneration++;
                    // The field VALUE is never logged: it is the
                    // field's current content and may hold typed
                    // text such as a password. Only its length,
                    // the counters, and the label are reported.
                    listener.onLog("TV reports typing in: "
                            + (status.appLabel.isEmpty() ? status.appPackage
                                    : status.appLabel + " (" + status.appPackage + ")")
                            + " — text field"
                            + (status.fieldLabel.isEmpty() ? "" : " \"" + status.fieldLabel + "\"")
                            + " (IME counters " + status.appCounter + "/"
                            + status.fieldCounter + ", " + status.fieldValue.length()
                            + " char(s) already in the field).");
                    listener.onImeApp(status.appPackage, status.appLabel);
                    listener.onImeStatus(status);
                }
                break;
            }
            case RemoteMessages.FIELD_IME_SHOW: {
                // RemoteImeShowRequest: the TV asking the client to
                // show its keyboard UI. Treated as an IME report
                // (field status only, no app info) so typing can
                // proceed; the app's own Type-on-TV field IS the
                // keyboard UI, so nothing else is shown.
                RemoteMessages.ImeStatus status = null;
                try {
                    status = RemoteMessages.parseImeShowStatus(parsed.body);
                } catch (Exception ignored) {
                    // Unparseable show requests are logged, not stored.
                }
                if (status != null) {
                    lastImeStatus = status;
                    lastImeReportAtMs = System.currentTimeMillis();
                    imeReportGeneration++;
                    listener.onLog("TV asked to show the keyboard (field 22) — text field reported "
                            + "(IME field counter " + status.fieldCounter + ", "
                            + status.fieldValue.length() + " char(s) already in the field).");
                    listener.onImeStatus(status);
                } else {
                    listener.onLog("TV asked to show the keyboard (field 22).");
                }
                break;
            }
            case RemoteMessages.FIELD_SET_VOLUME_LEVEL: {
                RemoteMessages.VolumeLevel volume = null;
                try {
                    volume = RemoteMessages.parseVolumeLevel(parsed.body);
                } catch (Exception ignored) {
                    // A body we cannot parse carries no sane level.
                }
                if (volume != null) {
                    listener.onLog("TV volume: " + volume.level + " / " + volume.max
                            + (volume.muted ? " (muted)" : ""));
                    listener.onVolumeLevel(volume.max, volume.level, volume.muted);
                } else {
                    listener.onLog("Received a volume update (field 50) with no usable level — ignored.");
                }
                break;
            }
            default:
                listener.onLog("Received unhandled remote message (field " + parsed.field + ").");
                break;
        }
    }

    private void sendRemote(byte[] message) throws IOException {
        OutputStream out = commandOut;
        if (out == null) {
            throw new IOException("Not connected");
        }
        synchronized (writeLock) {
            Proto.writeFramed(out, message);
        }
    }

    public boolean isConnected() {
        return commandRunning && commandSocket != null && commandSocket.isConnected() && !commandSocket.isClosed();
    }

    /** True once the TV's RemoteSetActive has been answered in this
     * session (v1.9.0, for background callers such as the widget /
     * routine service, which must wait for a ready session before
     * sending a key — a socket alone is not enough). */
    public boolean isReady() {
        return sessionReady && isConnected();
    }

    /** Last voice session id handed out in this process (v1.9.0).
     * Session ids are client-chosen (the .proto states no required
     * value); they count 1, 2, 3… via VoiceFraming.nextSessionId. */
    private volatile int lastVoiceSessionId;

    /** Sends one key press (SHORT direction). Safe to call from the UI thread. */
    public void sendKey(final int keyCode, final String label) {
        submitSend(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isConnected()) {
                        listener.onLog("Not connected — tap Connect first.");
                        return;
                    }
                    sendRemote(RemoteMessages.keyInject(keyCode));
                    listener.onLog("Sent key: " + label);
                } catch (Exception e) {
                    listener.onLog("Key send failed (" + label + "): " + e.getMessage());
                }
            }
        });
    }

    /** Types text through the protocol IME path (v1.4.2):
     * one RemoteImeBatchEdit (field 21) carrying the text, with
     * the counters echoed from the TV's last field-20/22 report.
     * This REPLACES the v1.2.0–v1.4.1 key-press typing, which did
     * nothing on the stick: letter/special key presses sent as
     * RemoteKeyInject are ignored by the TV outside an IME session
     * (Home Assistant forum + maintainer reply), and v1.4.1 also
     * never negotiated the IME feature, so no IME session existed
     * at all — even with a text field focused (home test, 30 Oct
     * 2026). The batch-edit encoding itself is experimental (see
     * RemoteMessages.batchEdit): the envelope and counters are
     * documented, the per-character payload form is reconstructed.
     * Sending is refused until the TV has reported a text field,
     * so text is never sent into nothing. Safe to call from the UI
     * thread; runs on the send executor like every other send. */
    public void sendText(final String text) {
        submitSend(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isConnected()) {
                        listener.onLog("Not connected — tap Connect first.");
                        return;
                    }
                    if (text == null || text.isEmpty()) {
                        listener.onLog("Type something first.");
                        return;
                    }
                    RemoteMessages.ImeStatus status = lastImeStatus;
                    if (status == null) {
                        listener.onLog("No text field reported by the TV yet — "
                                + "open a search or text box on the TV first, wait for "
                                + "the \"typing in\" line in Details, then send again. "
                                + "Nothing was sent.");
                        return;
                    }
                    byte[] message = RemoteMessages.batchEdit(
                            status.appCounter, status.fieldCounter, text);
                    sendRemote(message);
                    listener.onLog("Sent text through the TV keyboard (IME batch edit, "
                            + text.codePointCount(0, text.length())
                            + " character(s), IME counters "
                            + status.appCounter + "/" + status.fieldCounter + "). "
                            + "If nothing appeared on the TV, check Details for the "
                            + "IME report lines — the batch-edit format is still "
                            + "being proven on this stick.");
                } catch (Exception e) {
                    listener.onLog("Type-on-TV failed: " + e.getMessage());
                }
            }
        });
    }

    /**
     * Voice over the protocol (v1.9.0): starts one voice session and
     * returns its session id, or -1 when not connected. The caller
     * (VoiceMicStreamer) then feeds raw 16-bit PCM 8 kHz mono bytes
     * to {@link #sendVoiceAudio} and ends with {@link #endVoiceSession}.
     * Message shapes are verified from remotemessage.proto (see
     * RemoteMessages.voiceBegin): RemoteVoiceBegin field 30,
     * RemoteVoicePayload field 31 (20 KB splits), RemoteVoiceEnd
     * field 32. The TV does the speech recognition — the phone only
     * streams audio. Safe to call from the UI thread; the begin
     * message goes out on the send executor like every other send.
     * Whether the stick actually answers voice is UNVERIFIED until
     * a home test (the feature bit is now negotiated, but no TV
     * has heard this build yet). */
    public int beginVoiceSession() {
        if (!isConnected()) {
            listener.onLog("Voice (mic): not connected — tap Connect first.");
            return -1;
        }
        final int sessionId = VoiceFraming.nextSessionId(lastVoiceSessionId);
        lastVoiceSessionId = sessionId;
        submitSend(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isConnected()) {
                        return;
                    }
                    sendRemote(RemoteMessages.voiceBegin(sessionId, ""));
                    listener.onLog("Voice (mic): session " + sessionId + " started — speak now.");
                } catch (Exception e) {
                    listener.onLog("Voice (mic) begin failed: " + e.getMessage());
                }
            }
        });
        return sessionId;
    }

    /**
     * Streams one chunk of raw PCM audio for a voice session started
     * by {@link #beginVoiceSession}. Splits into 20 KB payloads per
     * the .proto comment. Safe to call from any thread (the mic
     * capture thread). Silently drops audio when the session id does
     * not match the live session (stale mic thread after a stop).
     */
    public void sendVoiceAudio(final int sessionId, final byte[] pcm, final int offset,
                               final int length) {
        if (sessionId <= 0 || sessionId != lastVoiceSessionId || length <= 0) {
            return;
        }
        submitSend(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isConnected() || sessionId != lastVoiceSessionId) {
                        return;
                    }
                    for (byte[] payload : VoiceFraming.splitPayloads(sessionId, pcm, offset, length)) {
                        sendRemote(payload);
                    }
                } catch (Exception e) {
                    listener.onLog("Voice (mic) audio send failed: " + e.getMessage());
                }
            }
        });
    }

    /** Ends a voice session started by {@link #beginVoiceSession}. */
    public void endVoiceSession(final int sessionId) {
        if (sessionId <= 0) {
            return;
        }
        submitSend(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isConnected()) {
                        return;
                    }
                    sendRemote(RemoteMessages.voiceEnd(sessionId));
                    listener.onLog("Voice (mic): session " + sessionId + " ended.");
                } catch (Exception e) {
                    listener.onLog("Voice (mic) end failed: " + e.getMessage());
                }
            }
        });
    }

    /** Sends a best-effort app-link launch. Safe to call from the UI thread. */
    public void sendAppLink(final String appLink) {
        submitSend(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isConnected()) {
                        listener.onLog("Not connected — tap Connect first.");
                        return;
                    }
                    sendAppLinkNow(appLink);
                } catch (Exception e) {
                    listener.onLog("App-link send failed: " + e.getMessage());
                }
            }
        });
    }

    /** Sends one app-link on the calling (send-executor) thread and
     * records it for the defensive drop/error logging. The launch
     * is logged distinctly with its value (v1.5.0 diagnostic): a
     * RemoteError (field 3) or a disconnect in the next 10s is
     * attributed to this value by handleRemoteMessage / the read
     * loop, so the next home test shows WHY a launch errored
     * instead of a bare failure. */
    private void sendAppLinkNow(String appLink) throws IOException {
        lastAppLinkSent = appLink;
        lastAppLinkSentAtMs = System.currentTimeMillis();
        sendRemote(RemoteMessages.appLink(appLink));
        listener.onLog("Sent app-link launch: \"" + appLink + "\" — watching for a "
                + "RemoteError (field 3) or a disconnect in the next 10s. If the TV "
                + "rejects this value, the error/disconnect line below names it.");
        if (isBarePackage(appLink)) {
            listener.onLog("That value is a bare package name — the TV may reject it "
                    + "(OwnTV's bare package reset the connection on 30 Oct 2026). "
                    + "If the connection drops, check Details for the disconnect reason.");
        }
    }

    /** True when a launch value looks like a bare package name
     * (dotted identifier, no scheme, no slash) rather than a link. */
    static boolean isBarePackage(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        if (value.contains("://") || value.contains("/")) {
            return false;
        }
        return value.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+");
    }

    /**
     * Channel sequence: app-link launch, launch delay, digit keys with
     * gaps, then Enter. Runs on the send executor (v1.4.1), in order behind other sends.
     * Kept for callers that use the TiviMate defaults.
     */
    public void sendChannelSequence(final String appLink, final String digits,
                                    final long launchDelayMs, final long digitGapMs) {
        sendChannelSequence(appLink, digits, launchDelayMs, digitGapMs,
                RemoteMessages.KEY_ENTER, false);
    }

    /**
     * Channel sequence with per-player differences (v1.4.2):
     * {@code submitKey} is the key that submits the typed number
     * (Enter for TiviMate; OK / DPAD_CENTER for OwnTV, whose user
     * guide says "OK submits" in full-screen live). When
     * {@code skipLaunch} is true, no app-link is sent at all — the
     * player must already be open (OwnTV's default, and TiviMate's
     * when its "open before switching" toggle is off).
     *
     * v1.5.0 audit fix (31 Oct 2026): the v1.4.2 sequence ABORTED
     * without a retry when the launch step dropped the session —
     * the tap then did nothing visible, while the UI had already
     * said "Last tapped". Now, if the session drops during the
     * launch wait, the sequence waits up to 15s for the
     * auto-reconnect (MainActivity's loop) and then sends the
     * digits WITHOUT re-sending the launch — one retry only, and
     * the launch is never re-sent. Every terminal outcome is
     * reported through onChannelSequenceResult so the UI's
     * "Last tapped" line states what was actually sent. Launch
     * values, waits, and digit gaps are unchanged.
     */
    public void sendChannelSequence(final String appLink, final String digits,
                                    final long launchDelayMs, final long digitGapMs,
                                    final int submitKey, final boolean skipLaunch) {
        sendChannelSequence(appLink, digits, launchDelayMs, digitGapMs,
                submitKey, skipLaunch, false, 0);
    }

    /** Fixed settle after a gated Back, before the digit keys
     * (v1.6.0, S1/S3 conflict resolution: 200 ms). */
    public static final long BACK_SETTLE_MS = 200L;

    /**
     * Post-launch Back decision (v2.1.2). The UI's Back-first gate
     * decides BEFORE the launch, so a TiviMate text-field report
     * that arrives during the launch wait (or the launch-drop
     * reconnect wait) was never seen by it — and the digits then
     * type into the field instead of switching the channel (8 Nov
     * 2026 home test: channel 1's digits went into the TiviMate
     * text field after the launch dropped the session). One Back,
     * only when: no Back was already sent in this sequence, the
     * report arrived during this sequence, it names TiviMate, and
     * it is newer than the last Back this client sent (so one
     * report never triggers a second Back across sequences).
     * Pure, for the desktop tests.
     */
    public static boolean postLaunchBackNeeded(boolean backSentThisSequence,
                                        long imeReportAtMs, long seqStartMs,
                                        long lastBackSentAtMs,
                                        String imeAppPackage) {
        return !backSentThisSequence
                && imeReportAtMs >= seqStartMs
                && imeReportAtMs > lastBackSentAtMs
                && ImeBackGate.TIVIMATE_PACKAGE.equals(imeAppPackage);
    }

    /**
     * Full channel sequence (v1.6.0): the 6-argument form plus
     * {@code backFirst} — one Back key before the digits, only
     * when the UI's consume-once gate decided a fresh field-20
     * report identified TiviMate — and {@code imeGeneration},
     * the report generation the decision was based on, for the
     * discriminating log. The Back is sent after the launch wait
     * (when a launch is sent), immediately before the digits,
     * with a fixed 200 ms settle. It is never repeated, and the
     * decision is never re-made here: the gate owns it.
     */
    public void sendChannelSequence(final String appLink, final String digits,
                                    final long launchDelayMs, final long digitGapMs,
                                    final int submitKey, final boolean skipLaunch,
                                    final boolean backFirst, final long imeGeneration) {
        submitSend(new Runnable() {
            @Override
            public void run() {
                final long seqId = ++sequenceCounter;
                final long seqGeneration = sessionGeneration;
                // v2.1.2: the post-launch Back re-check keys off
                // reports that arrived during THIS sequence.
                final long seqStartMs = System.currentTimeMillis();
                if (channelSequenceRunning) {
                    listener.onLog("Seq " + seqId + " (gen " + seqGeneration + "): "
                            + "a channel change is already running — wait for it to finish.");
                    listener.onChannelSequenceResult(
                            "tap registered — nothing sent: another channel change was still running.");
                    return;
                }
                channelSequenceRunning = true;
                try {
                    if (!isConnected()) {
                        listener.onLog("Seq " + seqId + " (gen " + seqGeneration + "): "
                                + "not connected — tap Connect first.");
                        listener.onChannelSequenceResult(
                                "tap registered — nothing sent: not connected.");
                        return;
                    }
                    listener.onLog("Seq " + seqId + " (gen " + seqGeneration + "): start "
                            + "digits=" + digits + ", backFirst=" + backFirst
                            + ", imeReportGen=" + imeGeneration
                            + ", skipLaunch=" + skipLaunch + ".");
                    // IME snapshot (v1.5.0 discrimination): a field-20/22
                    // report in the last 30s means a TV text field was
                    // open recently — digits may type there instead of
                    // switching the channel. Reports refresh while a
                    // field stays focused/edited, so a report older
                    // than 30s with no refresh is treated as stale.
                    // Only the field VALUE LENGTH is logged, never the
                    // value itself.
                    RemoteMessages.ImeStatus ime = lastImeStatus;
                    boolean imeRecent = ime != null
                            && System.currentTimeMillis() - lastImeReportAtMs < 30000
                            && !ime.appPackage.isEmpty();
                    String imeApp = imeRecent
                            ? (ime.appLabel.isEmpty() ? ime.appPackage : ime.appLabel)
                            : "";
                    if (imeRecent) {
                        listener.onLog("Channel " + digits + ": NOTE — the TV reported a text "
                                + "field open in " + imeApp + " (" + ime.fieldValue.length()
                                + " char(s) in the field) within the last 30s. If it is "
                                + "still open, these digits will type there instead of "
                                + "switching the channel. Press Back on the TV to close "
                                + "it first.");
                    }
                    String submitName = submitKey == RemoteMessages.KEY_DPAD_CENTER ? "OK" : "Enter";
                    String launchDesc = skipLaunch
                            ? "no launch (digits only)"
                            : "launch \"" + appLink + "\"";
                    if (skipLaunch) {
                        listener.onLog("Channel " + digits + ": launch skipped (open-by-hand mode) — "
                                + "digits only. The player must already be open, full-screen.");
                    } else {
                        sendAppLinkNow(appLink);
                        listener.onLog("Channel " + digits + ": sent app-link, waiting " + launchDelayMs + " ms…");
                        Thread.sleep(launchDelayMs);
                        if (!isConnected()) {
                            listener.onLog("Channel change PAUSED: the connection dropped during/after the "
                                    + "app-link send — the TV may have rejected that launch value (\""
                                    + appLink + "\"). Waiting up to 15s for the auto-reconnect, then "
                                    + "the digits go WITHOUT re-sending the launch (one retry only).");
                            if (!waitForSessionReady(15000)) {
                                listener.onLog("Channel change STOPPED: no reconnect within 15s. "
                                        + "Digits were NOT sent. Open the app by hand first, then tap "
                                        + "the channel again (or turn its \"open before switching\" off).");
                                listener.onChannelSequenceResult(
                                        "tap registered — nothing sent: the connection dropped after "
                                        + "the launch and did not come back within 15s.");
                                return;
                            }
                            listener.onLog("Reconnected — sending the digits WITHOUT the launch "
                                    + "(retry; the launch value is NOT re-sent).");
                            launchDesc = "no launch (retry after reconnect; launch not re-sent)";
                        } else {
                            // S11 discrimination: the launch did NOT drop
                            // the session, so a later failure is not a
                            // launch-drop — it is digits/IME/numbering.
                            listener.onLog("Seq " + seqId + ": launch did not drop the session "
                                    + "(gen " + seqGeneration + " still live) — proceeding to digits.");
                        }
                    }
                    // Gated Back-first (v1.6.0, S1): one Back, only
                    // when the UI gate decided a fresh field-20 report
                    // identified TiviMate. Never repeated here. The
                    // gate already consumed the report; a Back sent
                    // manually also clears the warning (see UI).
                    boolean backSentThisSequence = false;
                    if (backFirst) {
                        if (!isConnected()) {
                            listener.onLog("Seq " + seqId + ": connection dropped before the "
                                    + "gated Back — Back and digits were NOT sent.");
                            listener.onChannelSequenceResult(
                                    "tap registered — nothing sent: the connection dropped "
                                    + "before the gated Back.");
                            return;
                        }
                        sendRemote(RemoteMessages.keyInject(RemoteMessages.KEY_BACK));
                        lastGatedBackAtMs = System.currentTimeMillis();
                        backSentThisSequence = true;
                        listener.onLog("Seq " + seqId + " (gen " + seqGeneration
                                + ", imeReportGen=" + imeGeneration + "): sent ONE gated Back "
                                + "(fresh TiviMate text-field report), settling "
                                + BACK_SETTLE_MS + " ms before the digits. Whether Back "
                                + "leaves All Channels is the home-test question.");
                        Thread.sleep(BACK_SETTLE_MS);
                        if (!isConnected()) {
                            listener.onLog("Seq " + seqId + ": connection dropped during the "
                                    + "Back settle — digits were NOT sent.");
                            listener.onChannelSequenceResult(
                                    "tap registered — gated Back sent, digits NOT sent: "
                                    + "the connection dropped during the settle.");
                            return;
                        }
                    }
                    // v2.1.2 post-launch re-check: the UI gate decided
                    // before the launch, so a TiviMate text-field
                    // report that arrived during the launch wait (or
                    // the launch-drop reconnect wait) was never seen
                    // by it — and the digits would type into the
                    // field instead of switching the channel (8 Nov
                    // 2026: channel 1). One Back, once, before the
                    // digits, only for a report newer than the last
                    // Back this client sent.
                    if (postLaunchBackNeeded(backSentThisSequence,
                            lastImeReportAtMs, seqStartMs, lastGatedBackAtMs,
                            lastImeStatus == null ? "" : lastImeStatus.appPackage)) {
                        if (!isConnected()) {
                            listener.onLog("Seq " + seqId + ": connection dropped before the "
                                    + "post-launch Back — Back and digits were NOT sent.");
                            listener.onChannelSequenceResult(
                                    "tap registered — nothing sent: the connection dropped "
                                    + "before the post-launch Back.");
                            return;
                        }
                        sendRemote(RemoteMessages.keyInject(RemoteMessages.KEY_BACK));
                        lastGatedBackAtMs = System.currentTimeMillis();
                        backSentThisSequence = true;
                        listener.onLog("Seq " + seqId + ": sent ONE post-launch Back — a "
                                + "TiviMate text-field report arrived during this sequence, "
                                + "after the UI gate had decided. Settling "
                                + BACK_SETTLE_MS + " ms before the digits.");
                        Thread.sleep(BACK_SETTLE_MS);
                        if (!isConnected()) {
                            listener.onLog("Seq " + seqId + ": connection dropped during the "
                                    + "post-launch Back settle — digits were NOT sent.");
                            listener.onChannelSequenceResult(
                                    "tap registered — post-launch Back sent, digits NOT sent: "
                                    + "the connection dropped during the settle.");
                            return;
                        }
                    }
                    for (int i = 0; i < digits.length(); i++) {
                        if (!isConnected()) {
                            listener.onLog("Channel change STOPPED mid-sequence: the connection "
                                    + "dropped. Remaining digits were NOT sent.");
                            listener.onChannelSequenceResult(
                                    "tap registered — partly sent: digits up to position " + i
                                    + " of " + digits.length() + ", then the connection dropped.");
                            return;
                        }
                        int key = RemoteMessages.digitKeyCode(digits.charAt(i));
                        if (key < 0) {
                            continue;
                        }
                        sendRemote(RemoteMessages.keyInject(key));
                        listener.onLog("Channel " + digits + ": sent digit "
                                + digits.charAt(i) + " (" + (i + 1) + " of "
                                + digits.length() + ")");
                        if (i < digits.length() - 1) {
                            Thread.sleep(digitGapMs);
                        }
                    }
                    if (!isConnected()) {
                        listener.onLog("Channel change STOPPED: the connection dropped before the "
                                + "submit key. The submit key was NOT sent.");
                        listener.onChannelSequenceResult(
                                "tap registered — digits sent, but the submit key was NOT sent: "
                                + "the connection dropped.");
                        return;
                    }
                    sendRemote(RemoteMessages.keyInject(submitKey));
                    listener.onLog("Channel " + digits + ": sent " + submitName + " (" + launchDesc + "). "
                            + "If a DIFFERENT channel opened, number " + digits + " is not this channel "
                            + "in the player's playlist — long-press the row to fix its number. "
                            + "If NOTHING changed, check the player is open on its channel list "
                            + "(TiviMate: All Channels; OwnTV: full-screen live).");
                    // v2.1.2: re-read the IME state for the result —
                    // a field that opened DURING the sequence (after
                    // the start-time snapshot) must be in the note,
                    // or the header claims a switch the digits never
                    // made (8 Nov 2026: channel 1).
                    RemoteMessages.ImeStatus imeNow = lastImeStatus;
                    boolean imeRecentNow = imeNow != null
                            && System.currentTimeMillis() - lastImeReportAtMs < 30000
                            && !imeNow.appPackage.isEmpty();
                    String imeAppNow = imeRecentNow
                            ? (imeNow.appLabel.isEmpty() ? imeNow.appPackage : imeNow.appLabel)
                            : "";
                    String imeNote = imeRecentNow
                            ? " A text field was reported open in " + imeAppNow
                            + " (" + imeNow.fieldValue.length() + " char(s) in the field)"
                            + " — digits may have typed there."
                            : "";
                    listener.onChannelSequenceResult(
                            "sent digits " + digits + " + " + submitName + " (" + launchDesc + ")." + imeNote);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (Exception e) {
                    listener.onLog("Channel change failed: " + e.getMessage());
                    listener.onChannelSequenceResult(
                            "tap registered — nothing sent: " + e.getMessage());
                } finally {
                    channelSequenceRunning = false;
                }
            }
        });
    }

    /** Waits up to {@code timeoutMs} for a fresh command session
     * to reach the setActive handshake (sessionReady), polling
     * every 250ms. Used only by the launch-drop retry: the
     * auto-reconnect is driven by the UI layer, this just waits
     * for it. Returns false on timeout. */
    private boolean waitForSessionReady(long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (sessionReady && isConnected()) {
                return true;
            }
            Thread.sleep(250);
        }
        return sessionReady && isConnected();
    }

    /** Closes the command connection. Safe to call from any thread.
     * v2.0.8: the generation bump and state clearing are synchronous
     * (an in-flight connect still aborts promptly), but the socket
     * close itself moves off the main thread — SSLSocket.close()
     * can send a TLS close_notify write, and doing that on the main
     * thread throws NetworkOnMainThreadException (the 7 Nov 2026
     * 23:26 crash: switchProfile calls disconnect() on the main
     * thread). The close runs on a one-shot daemon thread, not on
     * either executor: shutdown() may run right after this and
     * shutdownNow() would strand an executor-queued close. */
    public void disconnect() {
        // v2.0.5: bumps the generation so an in-flight connect that
        // finishes afterwards abandons its socket (see doConnectCommand).
        disconnectGeneration++;
        commandRunning = false;
        sessionReady = false;
        final SSLSocket socket = commandSocket;
        commandSocket = null;
        commandOut = null;
        if (socket == null) {
            return;
        }
        if (isMainThread()) {
            Thread closer = new Thread(new Runnable() {
                @Override
                public void run() {
                    closeQuietly(socket);
                }
            }, "tvremote-disconnect-close");
            closer.setDaemon(true);
            closer.start();
        } else {
            closeQuietly(socket);
        }
    }

    public void shutdown() {
        // v2.0.5: no new work may be submitted after this — late
        // callbacks drop quietly instead of throwing (see submitConnect /
        // submitSend). Set before disconnect() so the generation bump
        // in disconnect() also covers a connect in flight right now.
        shutDown = true;
        disconnect();
        executor.shutdownNow();
        sendExecutor.shutdownNow();
    }

    private static void closeQuietly(SSLSocket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
