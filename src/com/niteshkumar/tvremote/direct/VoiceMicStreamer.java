package com.niteshkumar.tvremote.direct;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import com.niteshkumar.tvremote.direct.proto.VoiceFraming;

/**
 * Protocol voice mic (v1.9.0): captures the phone mic as 16-bit PCM,
 * 8 kHz, mono and streams it to the TV over the Remote v2 protocol
 * (RemoteVoiceBegin / Payload / End, fields 30/31/32 — verified from
 * remotemessage.proto; see RemoteMessages + VoiceFraming).
 *
 * <p>This is the TV's own voice search: the TV does the speech
 * recognition, the phone only sends audio. It is different from the
 * v1.7.0 STT path (phone-side SpeechRecognizer → text → channel
 * match), which stays as the fallback when the TV does not answer
 * protocol voice. RECORD_AUDIO was already declared for the STT
 * path; no new permission is needed.</p>
 *
 * <p>UNVERIFIED until a home test: whether the Mi TV Stick acts on
 * protocol voice at all. If speaking produces nothing on the TV,
 * the STT fallback is the working voice path.</p>
 */
public final class VoiceMicStreamer {

    /** Callback for UI state. All calls arrive on the capture thread. */
    public interface Listener {
        void onVoiceMicStarted(int sessionId);

        void onVoiceMicStopped(String reason);

        void onVoiceMicError(String reason);
    }

    private final RemoteClient client;
    private final Listener listener;
    private volatile boolean running;
    private volatile int sessionId = -1;
    private Thread captureThread;
    private AudioRecord recorder;

    public VoiceMicStreamer(RemoteClient client, Listener listener) {
        this.client = client;
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    /** Starts capture + streaming. Returns false when it could not start. */
    public synchronized boolean start() {
        if (running) {
            return true;
        }
        if (client == null || !client.isConnected()) {
            listener.onVoiceMicError("Not connected — tap Connect first.");
            return false;
        }
        int minBuffer = AudioRecord.getMinBufferSize(
                VoiceFraming.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        if (minBuffer <= 0) {
            listener.onVoiceMicError("This phone cannot record 8 kHz mono audio.");
            return false;
        }
        try {
            recorder = new AudioRecord(MediaRecorder.AudioSource.MIC,
                    VoiceFraming.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(minBuffer * 2, 8192));
        } catch (Exception e) {
            listener.onVoiceMicError("Microphone could not start: " + e.getMessage());
            return false;
        }
        if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
            listener.onVoiceMicError("Microphone could not start on this phone.");
            recorder.release();
            recorder = null;
            return false;
        }
        int id = client.beginVoiceSession();
        if (id <= 0) {
            recorder.release();
            recorder = null;
            return false;
        }
        sessionId = id;
        running = true;
        try {
            recorder.startRecording();
        } catch (Exception e) {
            running = false;
            client.endVoiceSession(id);
            sessionId = -1;
            recorder.release();
            recorder = null;
            listener.onVoiceMicError("Microphone could not start: " + e.getMessage());
            return false;
        }
        listener.onVoiceMicStarted(id);
        captureThread = new Thread(new Runnable() {
            @Override
            public void run() {
                captureLoop();
            }
        }, "voice-mic");
        captureThread.start();
        return true;
    }

    /** Stops capture and ends the voice session. Safe to call twice. */
    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        int id = sessionId;
        sessionId = -1;
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (Exception ignored) {
            }
            try {
                recorder.release();
            } catch (Exception ignored) {
            }
            recorder = null;
        }
        if (id > 0) {
            client.endVoiceSession(id);
        }
        listener.onVoiceMicStopped("Voice (mic) stopped.");
    }

    private void captureLoop() {
        byte[] buffer = new byte[4096];
        while (running) {
            AudioRecord rec = recorder;
            if (rec == null) {
                break;
            }
            int read;
            try {
                read = rec.read(buffer, 0, buffer.length);
            } catch (Exception e) {
                break;
            }
            if (read > 0) {
                client.sendVoiceAudio(sessionId, buffer, 0, read);
            } else if (read < 0) {
                break;
            }
        }
        if (running) {
            // The loop died while still "running" (mic error): stop cleanly.
            stop();
            listener.onVoiceMicError("Microphone stopped unexpectedly — tap the mic again to retry.");
        }
    }
}
