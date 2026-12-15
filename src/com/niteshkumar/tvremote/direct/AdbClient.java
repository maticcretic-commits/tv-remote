package com.niteshkumar.tvremote.direct;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A minimal ADB client over TCP (v2.1.0, Mirror tab).
 *
 * <p>The phone talks directly to the TV's adbd on port 5555 — there
 * is no adb host server on the phone, so there is no
 * {@code adb forward}: a stream is opened straight to the
 * destination the bridge's forward used to reach
 * ({@code localabstract:scrcpy}). Written originally from the
 * public ADB protocol (24-byte little-endian messages:
 * command/arg0/arg1/length/checksum/magic, magic =
 * command ^ 0xFFFFFFFF; checksum is the unsigned byte sum).
 * No outside code.</p>
 *
 * <p>Flow: CNXN ({@code host::}) → the TV replies CNXN (already
 * authorised) or AUTH (20-byte token). The client signs the token
 * (SHA-1, see {@link AdbKeyStore}) and, if the TV still does not
 * know the key, sends its public key — the TV then shows the
 * "Allow USB debugging?" prompt and, once the user taps Allow,
 * replies CNXN. A close while waiting for that tap means the user
 * tapped Cancel (or the prompt expired).</p>
 *
 * <p>Pure Java (java.net + java.io), so it is desktop-tested
 * against a stub adbd in TestMain. One connection, many streams;
 * a reader thread dispatches OKAY/CLSE/WRTE by stream id. Every
 * WRTE is acknowledged with an OKAY before the next chunk is
 * sent (the protocol's flow control).</p>
 */
public final class AdbClient {

    public static final int ADB_PORT = 5555;
    /** Protocol version we advertise (the same as adb itself). */
    public static final int PROTOCOL_VERSION = 0x01000000;
    /** Largest payload we send in one WRTE (also what we advertise). */
    public static final int MAXDATA = 4096;
    /** Largest single sync DATA chunk (adbd's sync limit is 64 KiB). */
    public static final int SYNC_DATA_MAX = 64 * 1024;
    /** Largest shell output we buffer (a 1080p PNG is ~0.5–2 MB). */
    public static final int SHELL_OUTPUT_MAX = 16 * 1024 * 1024;

    static final int CMD_CNXN = 0x4e584e43; // "CNXN"
    static final int CMD_AUTH = 0x48545541; // "AUTH"
    static final int CMD_OPEN = 0x4e45504f; // "OPEN"
    static final int CMD_OKAY = 0x59414b4f; // "OKAY"
    static final int CMD_CLSE = 0x45534c43; // "CLSE"
    static final int CMD_WRTE = 0x45545257; // "WRTE"

    private static final int AUTH_SIGNATURE = 1;
    private static final int AUTH_PUBLIC_KEY = 2;

    private static final Charset UTF8 = Charset.forName("UTF-8");

    /** The TV refused the key, or the Allow prompt was dismissed. */
    public static final class NotAuthorisedException extends IOException {
        public NotAuthorisedException(String message) {
            super(message);
        }
    }

    /** Called once when the client has sent its public key and is
     * waiting for the user to tap Allow on the TV. */
    public interface AuthListener {
        void onAuthPromptWaiting();
    }

    private final AdbKeyStore keys;
    private final AuthListener authListener;

    private Socket socket;
    private InputStream in;
    private OutputStream out;
    private final Object writeLock = new Object();
    private volatile boolean connected;
    private volatile boolean closed;
    private Thread readerThread;
    private final Map<Integer, Stream> streams = new ConcurrentHashMap<Integer, Stream>();
    private final AtomicInteger nextLocalId = new AtomicInteger(1);
    private int serverMaxData = MAXDATA;

    public AdbClient(AdbKeyStore keys, AuthListener authListener) {
        this.keys = keys;
        this.authListener = authListener;
    }

    // ---- connection ------------------------------------------------------

    /** Connects and completes the CNXN/AUTH handshake. {@code host}
     * is the TV's IP; {@code connectTimeoutMs} bounds the TCP
     * connect; {@code authDeadlineMs} bounds the whole handshake
     * including waiting for the user to tap Allow on the TV. */
    public void connect(String host, int port, int connectTimeoutMs, long authDeadlineMs)
            throws IOException {
        if (connected) {
            return;
        }
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host, port), connectTimeoutMs);
            s.setSoTimeout(1000);
            s.setTcpNoDelay(true);
        } catch (IOException e) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
            // v2.1.1: this message surfaces via onError, so it
            // must not claim a Wi-Fi problem it cannot know —
            // a timeout to a live TV is an ADB setting, and the
            // plain-words diagnosis (MirrorDiagnosis) carries
            // the actionable text. Keep it neutral here.
            throw new IOException("Can't reach the TV at " + host + ":" + port
                    + " — nothing answered there.", e);
        }
        socket = s;
        in = s.getInputStream();
        out = s.getOutputStream();
        handshake(authDeadlineMs);
        socket.setSoTimeout(0);
        startReader();
    }

    /** Test seam: completes the handshake over already-connected
     * streams and starts the reader, without opening a socket.
     * The desktop tests use this with piped streams because this
     * sandbox blocks loopback TCP (it injects a policy message
     * into the connection instead — the same block that kills
     * Gradle here). The stub still speaks the full ADB protocol,
     * so the handshake, shell, sync and stream paths are proven
     * end to end; only the TCP transport itself is untested on
     * the desktop. Production always uses connect(host, port). */
    public void connect(InputStream streamIn, OutputStream streamOut, long authDeadlineMs)
            throws IOException {
        if (connected) {
            return;
        }
        in = streamIn;
        out = streamOut;
        handshake(authDeadlineMs);
        startReader();
    }

    private void startReader() {
        connected = true;
        closed = false;
        readerThread = new Thread(new Reader(), "adb-reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    /** The CNXN/AUTH handshake, over the already-set in/out
     * streams. Throws NotAuthorisedException on the auth
     * deadline. */
    private void handshake(long authDeadlineMs) throws IOException {
        long deadline = System.currentTimeMillis() + Math.max(authDeadlineMs, 1000);
        boolean triedSignature = false;
        boolean triedPubkey = false;
        boolean authWaitingReported = false;
        try {
            sendMessage(CMD_CNXN, PROTOCOL_VERSION, MAXDATA, "host::\0".getBytes(UTF8));
            while (true) {
                if (System.currentTimeMillis() > deadline) {
                    throw new NotAuthorisedException("Timed out waiting for the TV — "
                            + "tap Allow on the 'Allow USB debugging?' prompt on the TV, "
                            + "then try again.");
                }
                Message msg;
                try {
                    msg = readMessage(in);
                } catch (SocketTimeoutException e) {
                    continue;
                }
                if (msg.cmd == CMD_CNXN) {
                    serverMaxData = msg.arg1 > 0 ? msg.arg1 : MAXDATA;
                    break;
                }
                if (msg.cmd == CMD_AUTH) {
                    if (!triedSignature) {
                        triedSignature = true;
                        byte[] sig;
                        try {
                            sig = keys.signToken(msg.data);
                        } catch (Exception e) {
                            throw new IOException("Cannot sign the ADB auth token", e);
                        }
                        sendMessage(CMD_AUTH, AUTH_SIGNATURE, 0, sig);
                        continue;
                    }
                    if (!triedPubkey) {
                        triedPubkey = true;
                        byte[] pub;
                        try {
                            pub = keys.publicKeyAuthBytes();
                        } catch (Exception e) {
                            throw new IOException("Cannot read the ADB public key", e);
                        }
                        sendMessage(CMD_AUTH, AUTH_PUBLIC_KEY, 0, pub);
                        if (!authWaitingReported && authListener != null) {
                            authWaitingReported = true;
                            authListener.onAuthPromptWaiting();
                        }
                        continue;
                    }
                    // The TV keeps asking after the public key: the
                    // user has not tapped Allow yet. Keep waiting
                    // for CNXN (or a close) until the deadline.
                    continue;
                }
                throw new IOException("Unexpected ADB message during connect: "
                        + Integer.toHexString(msg.cmd));
            }
        } catch (IOException e) {
            closeQuietly();
            if (e instanceof NotAuthorisedException) {
                throw e;
            }
            throw new IOException("ADB handshake failed: " + e.getMessage(), e);
        }
    }

    public boolean isConnected() {
        return connected && !closed;
    }

    /** Closes the transport. Any running shell (including the
     * scrcpy server) dies with it — that is the cleanup. */
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        connected = false;
        for (Stream stream : streams.values()) {
            stream.markClosedByTransport();
        }
        streams.clear();
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    private void closeQuietly() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        connected = false;
    }

    // ---- streams ----------------------------------------------------------

    /** Opens a stream to an ADB destination ({@code shell:...},
     * {@code sync:}, {@code localabstract:...}). */
    public Stream openStream(String destination, int timeoutMs) throws IOException {
        if (!isConnected()) {
            throw new IOException("Not connected to the TV over ADB.");
        }
        int localId = nextLocalId.getAndIncrement();
        Stream stream = new Stream(localId);
        streams.put(localId, stream);
        byte[] dest = (destination + "\0").getBytes(UTF8);
        sendMessage(CMD_OPEN, localId, 0, dest);
        Message reply = stream.takeInbound(timeoutMs);
        if (reply == null) {
            streams.remove(localId);
            throw new IOException("Timed out opening ADB stream: " + destination);
        }
        if (reply.cmd == CMD_OKAY) {
            stream.remoteId = reply.arg0;
            stream.open = true;
            return stream;
        }
        streams.remove(localId);
        String detail = reply.data != null ? new String(reply.data, UTF8) : "";
        throw new IOException("TV refused ADB stream " + destination
                + (detail.isEmpty() ? "" : ": " + detail));
    }

    /** Runs a shell command on the TV and returns the open stream;
     * read it until EOF (the stream closes when the command exits). */
    public Stream execShell(String command, int timeoutMs) throws IOException {
        return openStream("shell:" + command, timeoutMs);
    }

    /** Reads a shell command's whole output (up to
     * {@link #SHELL_OUTPUT_MAX}) and returns it. */
    public byte[] shellOutput(String command, int timeoutMs) throws IOException {
        Stream stream = execShell(command, timeoutMs);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            long deadline = System.currentTimeMillis() + Math.max(timeoutMs, 1000);
            while (true) {
                if (out.size() > SHELL_OUTPUT_MAX) {
                    throw new IOException("Shell output too large: " + command);
                }
                int n = stream.read(buf, 0, buf.length, deadline);
                if (n < 0) {
                    break;
                }
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            stream.close();
        }
    }

    /** Pushes bytes to a path on the TV via the sync protocol
     * (SEND / DATA / DONE, then the server's OKAY/FAIL reply). */
    public void pushFile(byte[] data, String remotePath, int timeoutMs) throws IOException {
        Stream stream = openStream("sync:", timeoutMs);
        try {
            ByteArrayOutputStream req = new ByteArrayOutputStream();
            byte[] path = remotePath.getBytes(UTF8);
            req.write("SEND".getBytes(UTF8));
            writeIntLE(req, path.length);
            req.write(path);
            writeIntLE(req, 0644);
            stream.write(req.toByteArray(), timeoutMs);
            int off = 0;
            while (off < data.length) {
                int chunk = Math.min(SYNC_DATA_MAX, data.length - off);
                ByteArrayOutputStream dataMsg = new ByteArrayOutputStream();
                dataMsg.write("DATA".getBytes(UTF8));
                writeIntLE(dataMsg, chunk);
                dataMsg.write(data, off, chunk);
                stream.write(dataMsg.toByteArray(), timeoutMs);
                off += chunk;
            }
            ByteArrayOutputStream done = new ByteArrayOutputStream();
            done.write("DONE".getBytes(UTF8));
            writeIntLE(done, data.length);
            stream.write(done.toByteArray(), timeoutMs);
            byte[] header = new byte[8];
            readFully(stream, header, timeoutMs);
            String id = new String(header, 0, 4, UTF8);
            int size = readIntLE(header, 4);
            if ("OKAY".equals(id)) {
                return;
            }
            byte[] msg = new byte[Math.max(0, size)];
            if (size > 0) {
                readFully(stream, msg, timeoutMs);
            }
            throw new IOException("TV refused the file push to " + remotePath
                    + (size > 0 ? ": " + new String(msg, UTF8) : ""));
        } finally {
            stream.close();
        }
    }

    private void readFully(Stream stream, byte[] buf, int timeoutMs) throws IOException {
        long deadline = System.currentTimeMillis() + Math.max(timeoutMs, 1000);
        int off = 0;
        while (off < buf.length) {
            int n = stream.read(buf, off, buf.length - off, deadline);
            if (n < 0) {
                throw new IOException("ADB stream closed early");
            }
            off += n;
        }
    }

    // ---- wire framing ------------------------------------------------------

    /** One 24-byte ADB message header + payload. Public so the
     * desktop tests can check framing byte-for-byte. */
    public static final class Message {
        public final int cmd;
        public final int arg0;
        public final int arg1;
        public final byte[] data;

        Message(int cmd, int arg0, int arg1, byte[] data) {
            this.cmd = cmd;
            this.arg0 = arg0;
            this.arg1 = arg1;
            this.data = data;
        }
    }

    /** Encodes a message (header + payload). Public so the desktop
     * tests can check the framing byte-for-byte. */
    public static byte[] encodeMessage(int cmd, int arg0, int arg1, byte[] data) {
        int len = data == null ? 0 : data.length;
        ByteBuffer bb = ByteBuffer.allocate(24 + len).order(ByteOrder.LITTLE_ENDIAN);
        bb.putInt(cmd);
        bb.putInt(arg0);
        bb.putInt(arg1);
        bb.putInt(len);
        bb.putInt(checksum(data));
        bb.putInt(cmd ^ 0xFFFFFFFF);
        if (data != null) {
            bb.put(data);
        }
        return bb.array();
    }

    /** Unsigned byte sum, as the protocol specifies. Public so the
     * desktop tests can check it. */
    public static int checksum(byte[] data) {
        int sum = 0;
        if (data != null) {
            for (byte b : data) {
                sum += b & 0xFF;
            }
        }
        return sum;
    }

    private void sendMessage(int cmd, int arg0, int arg1, byte[] data) throws IOException {
        byte[] bytes = encodeMessage(cmd, arg0, arg1, data);
        synchronized (writeLock) {
            out.write(bytes);
            out.flush();
        }
    }

    /** Reads one message from the stream (blocking). Public so the
     * desktop stub-server tests can speak the protocol. */
    public static Message readMessage(InputStream in) throws IOException {
        byte[] header = new byte[24];
        readExact(in, header);
        ByteBuffer bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        int cmd = bb.getInt();
        int arg0 = bb.getInt();
        int arg1 = bb.getInt();
        int len = bb.getInt();
        int sum = bb.getInt();
        int magic = bb.getInt();
        if (magic != (cmd ^ 0xFFFFFFFF)) {
            throw new IOException("ADB message magic mismatch (not an ADB stream?)");
        }
        if (len < 0 || len > 64 * 1024 * 1024) {
            throw new IOException("ADB message length out of range: " + len);
        }
        byte[] data = new byte[len];
        if (len > 0) {
            readExact(in, data);
            if (checksum(data) != sum) {
                throw new IOException("ADB message checksum mismatch");
            }
        }
        return new Message(cmd, arg0, arg1, data);
    }

    private static void readExact(InputStream in, byte[] buf) throws IOException {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n < 0) {
                throw new IOException("ADB connection closed");
            }
            off += n;
        }
    }

    private static void writeIntLE(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
        out.write((value >> 16) & 0xFF);
        out.write((value >> 24) & 0xFF);
    }

    private static int readIntLE(byte[] buf, int off) {
        return (buf[off] & 0xFF)
                | ((buf[off + 1] & 0xFF) << 8)
                | ((buf[off + 2] & 0xFF) << 16)
                | ((buf[off + 3] & 0xFF) << 24);
    }

    /** Dispatches stream messages to their owning Stream. Runs
     * until the socket closes. */
    private final class Reader implements Runnable {
        @Override
        public void run() {
            try {
                while (!closed) {
                    Message msg = readMessage(in);
                    Stream stream = streams.get(msg.arg1);
                    if (stream != null) {
                        stream.deliver(msg);
                    }
                }
            } catch (IOException ignored) {
                // Socket closed: streams see it as a close.
            } finally {
                connected = false;
                for (Stream stream : streams.values()) {
                    stream.markClosedByTransport();
                }
            }
        }
    }

    /** One open ADB stream. Writes are framed as WRTE and each one
     * waits for its OKAY ack; reads return WRTE payloads and -1
     * when the TV closes the stream. */
    public final class Stream {
        private final int localId;
        private int remoteId = -1;
        private volatile boolean open;
        private volatile boolean closed;
        private final LinkedBlockingQueue<Message> inbound =
                new LinkedBlockingQueue<Message>();
        private byte[] pending;
        private int pendingOff;

        private Stream(int localId) {
            this.localId = localId;
        }

        private void deliver(Message msg) {
            if (msg.cmd == CMD_CLSE) {
                closed = true;
            }
            inbound.offer(msg);
        }

        private void markClosedByTransport() {
            closed = true;
            inbound.offer(new Message(CMD_CLSE, 0, 0, new byte[0]));
        }

        private Message takeInbound(long timeoutMs) throws IOException {
            try {
                Message msg = inbound.poll(Math.max(timeoutMs, 1), TimeUnit.MILLISECONDS);
                if (msg == null) {
                    return null;
                }
                return msg;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted waiting for ADB reply", e);
            }
        }

        /** Writes bytes, one WRTE per chunk, waiting for each
         * chunk's OKAY ack. Returns when all bytes are acked. */
        public void write(byte[] data, int timeoutMs) throws IOException {
            write(data, 0, data.length, timeoutMs);
        }

        public void write(byte[] data, int off, int len, int timeoutMs) throws IOException {
            if (!open || closed) {
                throw new IOException("ADB stream is closed");
            }
            int remaining = len;
            int pos = off;
            int chunkSize = Math.max(1, Math.min(serverMaxData, MAXDATA));
            while (remaining > 0) {
                int n = Math.min(chunkSize, remaining);
                byte[] chunk = new byte[n];
                System.arraycopy(data, pos, chunk, 0, n);
                sendMessage(CMD_WRTE, localId, remoteId, chunk);
                waitForAck(timeoutMs);
                pos += n;
                remaining -= n;
            }
        }

        private void waitForAck(long timeoutMs) throws IOException {
            long deadline = System.currentTimeMillis() + Math.max(timeoutMs, 1000);
            while (true) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0) {
                    throw new IOException("Timed out waiting for the TV to ack an ADB write");
                }
                Message msg = takeInbound(left);
                if (msg == null) {
                    throw new IOException("Timed out waiting for the TV to ack an ADB write");
                }
                if (msg.cmd == CMD_OKAY) {
                    return;
                }
                if (msg.cmd == CMD_CLSE) {
                    throw new IOException("TV closed the ADB stream mid-write");
                }
                if (msg.cmd == CMD_WRTE) {
                    // Data arriving while we wait for an ack: keep
                    // it for the reader instead of dropping it, and
                    // ack it now — the TV will not send more until
                    // every WRTE is acked.
                    stash(msg.data);
                    sendAckQuietly();
                }
            }
        }

        private void stash(byte[] data) {
            if (data == null || data.length == 0) {
                return;
            }
            if (pending == null) {
                pending = data;
                pendingOff = 0;
            } else {
                byte[] merged = new byte[pending.length - pendingOff + data.length];
                System.arraycopy(pending, pendingOff, merged, 0, pending.length - pendingOff);
                System.arraycopy(data, 0, merged, pending.length - pendingOff, data.length);
                pending = merged;
                pendingOff = 0;
            }
        }

        /** Reads up to {@code len} bytes. Returns -1 at end of
         * stream (TV closed it). {@code deadlineMs} is an absolute
         * System.currentTimeMillis() deadline for the wait. */
        public int read(byte[] buf, int off, int len, long deadlineMs) throws IOException {
            if (pending != null && pendingOff < pending.length) {
                int n = Math.min(len, pending.length - pendingOff);
                System.arraycopy(pending, pendingOff, buf, off, n);
                pendingOff += n;
                if (pendingOff >= pending.length) {
                    pending = null;
                    pendingOff = 0;
                }
                return n;
            }
            if (closed && inbound.isEmpty()) {
                return -1;
            }
            while (true) {
                long left = deadlineMs - System.currentTimeMillis();
                if (left <= 0) {
                    throw new IOException("Timed out reading from the TV");
                }
                Message msg;
                try {
                    msg = inbound.poll(left, TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted reading from the TV", e);
                }
                if (msg == null) {
                    throw new IOException("Timed out reading from the TV");
                }
                if (msg.cmd == CMD_WRTE) {
                    int n = Math.min(len, msg.data.length);
                    System.arraycopy(msg.data, 0, buf, off, n);
                    if (n < msg.data.length) {
                        pending = msg.data;
                        pendingOff = n;
                    }
                    sendAckQuietly();
                    return n;
                }
                if (msg.cmd == CMD_CLSE) {
                    closed = true;
                    return -1;
                }
                if (msg.cmd == CMD_OKAY) {
                    // A stray ack (e.g. for a write that already
                    // returned): ignore and keep waiting for data.
                    continue;
                }
            }
        }

        private void sendAckQuietly() {
            try {
                sendMessage(CMD_OKAY, localId, remoteId, null);
            } catch (IOException ignored) {
            }
        }

        /** Closes the stream (sends CLSE). Idempotent. */
        public void close() {
            if (!open) {
                return;
            }
            open = false;
            closed = true;
            streams.remove(localId);
            try {
                sendMessage(CMD_CLSE, localId, remoteId, null);
            } catch (IOException ignored) {
            }
        }
    }
}
