package com.niteshkumar.tvremote.direct.proto;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Voice framing (v1.9.0): turns a raw 16-bit PCM, 8 kHz, mono audio
 * stream into the RemoteVoicePayload messages the TV expects.
 *
 * <p>Verified facts (remotemessage.proto, re-fetched 6 Nov 2026):
 * RemoteVoiceBegin {session_id = 1, package_name = 2}, field 30;
 * RemoteVoicePayload {session_id = 1, samples = 2}, field 31, with
 * the comment "Default audio sample payload is a sequence of 16-bit
 * PCM, 8 kHz, mono samples, split into 20 KB messages"; RemoteVoiceEnd
 * {session_id = 1}, field 32. The session id is client-chosen — the
 * .proto states no required value — so this class numbers sessions
 * 1, 2, 3… per process. The sample rate / format / chunk size are
 * the .proto's own words, not guesses.</p>
 *
 * <p>Android-free: the AudioRecord capture lives in VoiceMicStreamer;
 * this class only frames bytes, so the desktop tests cover it.</p>
 */
public final class VoiceFraming {

    /** Audio format the TV expects: 16-bit PCM, mono, 8 kHz. */
    public static final int SAMPLE_RATE_HZ = 8000;
    /** One sample = 2 bytes (16-bit PCM). */
    public static final int BYTES_PER_SAMPLE = 2;
    /** Max samples bytes per RemoteVoicePayload (the .proto's 20 KB split). */
    public static final int MAX_PAYLOAD_BYTES = 20 * 1024;

    private VoiceFraming() {
    }

    /** Next session id: starts at 1, increments per session. */
    public static int nextSessionId(int lastSessionId) {
        return lastSessionId + 1;
    }

    /**
     * Splits raw PCM bytes into voice-payload messages for one session.
     * Every message carries at most {@link #MAX_PAYLOAD_BYTES} of audio.
     * A trailing partial chunk is kept as its own (short) message — it
     * is real audio, never padded or dropped. Returns an empty list for
     * empty input (no payload is sent for silence of zero length).
     */
    public static List<byte[]> splitPayloads(int sessionId, byte[] pcm, int offset, int length)
            throws IOException {
        List<byte[]> out = new ArrayList<byte[]>();
        int pos = offset;
        int end = offset + length;
        while (pos < end) {
            int chunk = Math.min(MAX_PAYLOAD_BYTES, end - pos);
            out.add(RemoteMessages.voicePayload(sessionId, pcm, pos, chunk));
            pos += chunk;
        }
        return out;
    }

    /** Number of payload messages a PCM byte count splits into. */
    public static int payloadCount(int pcmBytes) {
        if (pcmBytes <= 0) {
            return 0;
        }
        return (pcmBytes + MAX_PAYLOAD_BYTES - 1) / MAX_PAYLOAD_BYTES;
    }
}
