package com.niteshkumar.tvremote.direct;

import android.media.MediaCodec;
import android.media.MediaFormat;
import android.view.Surface;

import java.nio.ByteBuffer;

/**
 * H.264 decoder for the live mirror (v2.1.0).
 *
 * <p>Framework {@link MediaCodec} only — no new libraries. The
 * session hands it access units (Annex B, 4-byte start codes);
 * the decoder renders them to the Mirror tab's
 * {@link android.view.SurfaceView}. Config comes from the
 * session's first keyframe (SPS → csd-0, PPS → csd-1); delta
 * units before config are dropped, never fed.</p>
 *
 * <p>Presentation timestamps are synthetic (33 ms per unit at
 * 30 fps) — the raw stream carries no timestamps
 * ({@code raw_stream=true}). A watchdog reports a stall when no
 * frame has been rendered for 3 s after the first one, so the
 * tab can fall back to stills instead of showing a frozen
 * picture.</p>
 *
 * <p>Android-only: not in the desktop tests (the session's
 * splitting/grouping, which this consumes, is). Live decode on
 * the real stick is home-test only.</p>
 */
public final class MirrorDecoder {

    /** No rendered frame for this long after the first one. */
    public static final long STALL_MS = 3000;

    public interface Listener {
        /** First frame rendered, with the video's real size. */
        void onFirstFrame(int width, int height);

        /** The decoder has produced nothing for {@link #STALL_MS}. */
        void onStalled();

        /** The decoder itself failed (bad data, codec error). */
        void onError(String reason);
    }

    private final Listener listener;
    private MediaCodec codec;
    private Surface surface;
    private volatile boolean configured;
    private volatile boolean running;
    private volatile long lastOutputMs;
    private volatile boolean firstFrameReported;
    private long nextPtsUs;
    private Thread watchdogThread;

    public MirrorDecoder(Listener listener) {
        this.listener = listener;
    }

    /** Configures the decoder from SPS/PPS and starts it.
     * Idempotent: configuring twice releases the old codec. */
    public synchronized void configure(byte[] sps, byte[] pps, Surface surface) {
        releaseLocked();
        this.surface = surface;
        try {
            MediaFormat format = MediaFormat.createVideoFormat("video/avc", 1280, 720);
            format.setByteBuffer("csd-0", ByteBuffer.wrap(sps));
            format.setByteBuffer("csd-1", ByteBuffer.wrap(pps));
            codec = MediaCodec.createDecoderByType("video/avc");
            codec.configure(format, surface, null, 0);
            codec.start();
            configured = true;
            running = true;
            nextPtsUs = 0;
            lastOutputMs = 0;
            firstFrameReported = false;
            watchdogThread = new Thread(new Watchdog(), "mirror-decoder-watchdog");
            watchdogThread.setDaemon(true);
            watchdogThread.start();
        } catch (Exception e) {
            configured = false;
            running = false;
            if (codec != null) {
                try {
                    codec.release();
                } catch (Exception ignored) {
                }
                codec = null;
            }
            listener.onError("The phone's video decoder failed to start: " + e.getMessage());
        }
    }

    /** Feeds one access unit (Annex B bytes). Deltas before the
     * first keyframe are dropped by the session already; this
     * drops anything that arrives before configure. */
    public synchronized void feed(byte[] annexB, boolean key) {
        if (!configured || codec == null) {
            return;
        }
        try {
            int inIndex = codec.dequeueInputBuffer(100000);
            if (inIndex < 0) {
                return; // Decoder busy; dropping one unit is fine.
            }
            ByteBuffer inBuf = codec.getInputBuffer(inIndex);
            if (inBuf == null) {
                return;
            }
            inBuf.clear();
            int n = Math.min(annexB.length, inBuf.remaining());
            inBuf.put(annexB, 0, n);
            long pts = nextPtsUs;
            nextPtsUs += 33333; // 30 fps
            codec.queueInputBuffer(inIndex, 0, n, pts,
                    key ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0);
            drain();
        } catch (Exception e) {
            listener.onError("The video decoder failed: " + e.getMessage());
        }
    }

    private void drain() {
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        while (true) {
            int outIndex;
            try {
                outIndex = codec.dequeueOutputBuffer(info, 0);
            } catch (Exception e) {
                listener.onError("The video decoder failed: " + e.getMessage());
                return;
            }
            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                MediaFormat format = codec.getOutputFormat();
                int width = format.containsKey(MediaFormat.KEY_WIDTH)
                        ? format.getInteger(MediaFormat.KEY_WIDTH) : 0;
                int height = format.containsKey(MediaFormat.KEY_HEIGHT)
                        ? format.getInteger(MediaFormat.KEY_HEIGHT) : 0;
                if (width > 0 && height > 0 && !firstFrameReported) {
                    firstFrameReported = true;
                    listener.onFirstFrame(width, height);
                }
                continue;
            }
            if (outIndex < 0) {
                return;
            }
            lastOutputMs = System.currentTimeMillis();
            if (!firstFrameReported && info.size > 0) {
                firstFrameReported = true;
                MediaFormat format = codec.getOutputFormat();
                int width = format.containsKey(MediaFormat.KEY_WIDTH)
                        ? format.getInteger(MediaFormat.KEY_WIDTH) : 0;
                int height = format.containsKey(MediaFormat.KEY_HEIGHT)
                        ? format.getInteger(MediaFormat.KEY_HEIGHT) : 0;
                listener.onFirstFrame(width, height);
            }
            codec.releaseOutputBuffer(outIndex, true);
        }
    }

    /** Releases the decoder. Idempotent. */
    public synchronized void release() {
        releaseLocked();
    }

    private void releaseLocked() {
        running = false;
        configured = false;
        if (codec != null) {
            try {
                codec.stop();
            } catch (Exception ignored) {
            }
            try {
                codec.release();
            } catch (Exception ignored) {
            }
            codec = null;
        }
        surface = null;
        lastOutputMs = 0;
        firstFrameReported = false;
    }

    private final class Watchdog implements Runnable {
        @Override
        public void run() {
            while (running) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                long last = lastOutputMs;
                if (last > 0 && System.currentTimeMillis() - last > STALL_MS && running) {
                    listener.onStalled();
                    return;
                }
            }
        }
    }
}
