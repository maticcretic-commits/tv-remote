package dev.mytv.remote.androidLib.pairing;

import dev.mytv.remote.androidLib.AndroidRemoteContext;
import dev.mytv.remote.androidLib.exception.PairingException;
import dev.mytv.remote.androidLib.ssl.DummyTrustManager;
import dev.mytv.remote.androidLib.ssl.KeyStoreManager;
import dev.mytv.remote.androidLib.util.Utils;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;

public class PairingSession {

    private final BlockingQueue<Pairingmessage.PairingMessage> mMessagesQueue;

    private final PairingMessageManager mPairingMessageManager;

    SecretProvider secretProvider;

    private SSLSocket mSslSocket;

    private PairingPacketParser pairingPacketParser;

    // DIAG PATCH (e): per-step reply timeout matching the hand-rolled
    // engine (30s), a longer wait for the locally queued pairing secret
    // (the user needs time to read the TV code and type it), and an
    // abort flag so Forget TV ends a blocked wait promptly.
    private static final int STEP_TIMEOUT_SECONDS = 30;
    private static final int SECRET_WAIT_SECONDS = 300;
    // v2.1.9: the TCP connect itself is bounded. The vendored
    // one-argument createSocket has no connect timeout, so a TV whose
    // Remote Service is asleep hangs the pairing thread until the OS
    // times it out (minutes) — on 14 Nov 2026 the stick at
    // 192.168.1.8:6467 failed exactly this way (ETIMEDOUT). 10s
    // matches the hand-rolled engine's CONNECT_TIMEOUT_MS.
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private volatile boolean aborted;

    public PairingSession() {
        mMessagesQueue = new LinkedBlockingDeque<>();
        mPairingMessageManager = new PairingMessageManager();
    }

    public void pair(String host, int port, PairingListener pairingListener)
            throws GeneralSecurityException, IOException, InterruptedException, PairingException {

        // DIAG PATCH (a): force TLS 1.2. The vendored "TLS" context allows
        // TLS 1.3, which fails against this stick's Remote Service when
        // combined with a hardware-backed key (see PROTOCOL.md item 9).
        // TLS 1.3 must never be offered on either socket.
        SSLContext sSLContext = SSLContext.getInstance("TLSv1.2");
        sSLContext.init(new KeyStoreManager().getKeyManagers(), new TrustManager[] { new DummyTrustManager() },
                new SecureRandom());
        SSLSocketFactory sslsocketfactory = sSLContext.getSocketFactory();
        // v2.1.9: bounded connect — create the socket unconnected,
        // then connect with a 10s timeout. The old one-argument
        // createSocket call blocked with no timeout.
        pairingListener.onLog("Pairing: connecting to " + host + ":" + port + "…");
        SSLSocket sSLSocket = (SSLSocket) sslsocketfactory.createSocket();
        sSLSocket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        sSLSocket.setEnabledProtocols(new String[]{"TLSv1.2"});
        mSslSocket = sSLSocket;
        // DIAG PATCH (f): log the offered parameters (names only).
        pairingListener.onLog("Pairing TLS: protocols=[TLSv1.2] ciphers="
                + Arrays.toString(sSLSocket.getEnabledCipherSuites()));
        // sSLSocket.setNeedClientAuth(true);
        // sSLSocket.setUseClientMode(true);
        // sSLSocket.setKeepAlive(true);
        // sSLSocket.setTcpNoDelay(true);
        // sSLSocket.startHandshake();

        pairingListener.onSessionCreated();
        pairingPacketParser = new PairingPacketParser(sSLSocket.getInputStream(), mMessagesQueue);
        pairingPacketParser.start();

        final OutputStream outputStream = sSLSocket.getOutputStream();

        byte[] pairingMessage = mPairingMessageManager.createPairingMessage(
                AndroidRemoteContext.getInstance().getClientName(),
                AndroidRemoteContext.getInstance().getServiceName());
        outputStream.write(pairingMessage);
        Pairingmessage.PairingMessage pairingMessageResponse = waitForMessage();
        logReceivedMessage(pairingMessageResponse.toString());
        // DIAG PATCH (f): log the negotiated session once the handshake
        // has completed (it runs implicitly on first read/write).
        try {
            pairingListener.onLog("Pairing TLS session: protocol=" + sSLSocket.getSession().getProtocol()
                    + " cipher=" + sSLSocket.getSession().getCipherSuite());
        } catch (Exception ignored) {
        }

        byte[] pairingOption = new PairingMessageManager().createPairingOption();
        outputStream.write(pairingOption);
        Pairingmessage.PairingMessage pairingOptionAck = waitForMessage();
        logReceivedMessage(pairingOptionAck.toString());

        byte[] configMessage = new PairingMessageManager().createConfigMessage();
        outputStream.write(configMessage);
        Pairingmessage.PairingMessage pairingConfigAck = waitForMessage();
        logReceivedMessage(pairingConfigAck.toString());

        if (secretProvider != null)
            secretProvider.requestSecret(this);
        pairingListener.onSecretRequested();
        // DIAG PATCH (e): the secret is queued locally by the app after
        // the user types the TV code, so this wait is long on purpose.
        Pairingmessage.PairingMessage pairingSecretMessage = waitForMessage(SECRET_WAIT_SECONDS);
        byte[] secretMessage = mPairingMessageManager.createSecretMessage(pairingSecretMessage);
        outputStream.write(secretMessage);
        Pairingmessage.PairingMessage pairingSecretAck = waitForMessage();
        logReceivedMessage(pairingSecretAck.toString());

        pairingListener.onPaired();
        pairingListener.onSessionEnded();

    }

    Pairingmessage.PairingMessage waitForMessage() throws InterruptedException, PairingException {
        return waitForMessage(STEP_TIMEOUT_SECONDS);
    }

    // DIAG PATCH (e): the vendored waitForMessage() blocked forever on
    // queue.take(), so a silent TV hung pairing with no diagnosis. This
    // version polls in 1s slices (so abort() ends it promptly) and throws
    // a PairingException carrying the receive counts when the step times
    // out. Queue semantics are otherwise unchanged.
    Pairingmessage.PairingMessage waitForMessage(int timeoutSeconds) throws InterruptedException, PairingException {
        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        while (true) {
            if (aborted) {
                throw new PairingException("Pairing aborted");
            }
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) {
                throw new PairingException("Timed out waiting for pairing reply (" + timeoutSeconds + "s) — "
                        + getMessagesReceived() + " message(s), " + getBytesReceived() + " bytes received");
            }
            Pairingmessage.PairingMessage pairingMessage = mMessagesQueue.poll(
                    Math.min(remaining, 1000L), TimeUnit.MILLISECONDS);
            if (pairingMessage == null) {
                continue;
            }
            if (pairingMessage.getStatus() != Pairingmessage.PairingMessage.Status.STATUS_OK) {
                throw new PairingException(pairingMessage.toString());
            }
            return pairingMessage;
        }
    }

    // DIAG PATCH (c): the vendored secretProvider field is package-private
    // with no setter; the app installs its provider through this method.
    // (This build leaves it unset and drives the secret step through
    // provideSecretBytes instead, mirroring the scaffold's sendSecret.)
    public void setSecretProvider(SecretProvider provider) {
        secretProvider = provider;
    }

    // DIAG PATCH (d): enqueue a pairing-secret proto built from a secret
    // digest the app computed and validated itself. This bypasses the
    // vendored createCodeSecret(), whose checkGamma() treats the 2-byte
    // nonce decoded from the 6-character code as a 4-byte gamma and
    // therefore rejects almost every valid code (the scaffold that
    // vendored this code was never built or TV-tested). The secret
    // computation itself (PairingChallengeResponse.getAlpha) is NOT
    // bypassed in spirit: the desktop test proves it equals the
    // hand-rolled SecretUtil digest byte-for-byte for the same inputs.
    public void provideSecretBytes(byte[] alpha) throws InterruptedException {
        Pairingmessage.PairingMessage secretMessageProto = new PairingMessageManager()
                .createSecretMessageProto(alpha);
        mMessagesQueue.put(secretMessageProto);
    }

    // DIAG PATCH (f): diagnostics accessors for the app.
    public SSLSocket pairingSocket() {
        return mSslSocket;
    }

    public int getMessagesReceived() {
        return pairingPacketParser == null ? 0 : pairingPacketParser.getMessagesReceived();
    }

    public long getBytesReceived() {
        return pairingPacketParser == null ? 0L : pairingPacketParser.getBytesReceived();
    }

    public void provideSecret(String secret) {
        createCodeSecret(secret);
    }

    private void createCodeSecret(String code) {
        code = code.substring(2);
        PairingChallengeResponse pairingChallengeResponse = new PairingChallengeResponse(
                Utils.getLocalCert(mSslSocket.getSession()), Utils.getPeerCert(mSslSocket.getSession()));
        byte[] secret = Utils.hexStringToBytes(code);
        System.out.println(Arrays.toString(secret));
        try {
            pairingChallengeResponse.checkGamma(secret);
        } catch (PairingException e) {
            throw new RuntimeException(e);
        }
        byte[] pairingChallengeResponseAlpha;
        try {
            pairingChallengeResponseAlpha = pairingChallengeResponse.getAlpha(secret);
        } catch (PairingException e) {
            throw new RuntimeException(e);
        }
        Pairingmessage.PairingMessage secretMessageProto = new PairingMessageManager()
                .createSecretMessageProto(pairingChallengeResponseAlpha);
        try {
            mMessagesQueue.put(secretMessageProto);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    void logSendMessage(String message) {

    }

    public void abort() {
        // DIAG PATCH (e): end any blocked waitForMessage() promptly.
        aborted = true;
        if (pairingPacketParser != null)
            pairingPacketParser.abort();

        // Close the socket to notify TV that pairing is cancelled
        // Must be done on background thread to avoid NetworkOnMainThreadException
        if (mSslSocket != null) {
            final SSLSocket socketToClose = mSslSocket;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        socketToClose.close();
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    }

    void logReceivedMessage(String message) {

    }

}
