package com.niteshkumar.tvremote.direct;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * H.264 Annex B NAL splitting + access-unit grouping (v2.1.0,
 * Mirror tab). A Java re-implementation of the pattern proven in
 * the web remote's {@code bridge/mirror.py} — same rules, same
 * edge cases, no code copied (Python to Java is a rewrite).
 *
 * <p>The scrcpy server (with {@code raw_stream=true}) sends a raw
 * Annex B byte stream: NAL units separated by 3- or 4-byte start
 * codes ({@code 00 00 01} / {@code 00 00 00 01}). The socket
 * delivers arbitrary chunks, so a NAL — or a start code — can
 * straddle two chunks. The splitter is stateful: feed it chunk
 * by chunk, and it hands back only complete NALs, holding the
 * tail back until the next start code proves it complete.</p>
 *
 * <p>The v2.3 lesson from the bridge is carried over verbatim:
 * bytes before the FIRST start code in a call are the tail of a
 * NAL whose start code was consumed by an earlier call — they
 * form a complete NAL and must be kept, never dropped. The first
 * version of the bridge's splitter dropped those bytes and lost
 * most frames.</p>
 *
 * <p>Grouping: SPS/PPS/SEI/AUD attach to the following unit; a
 * new access unit starts at a slice NAL (type 1/5) when the
 * current unit already holds a slice. Each emitted unit is one
 * frame for the decoder.</p>
 *
 * <p>Pure Java, desktop-tested.</p>
 */
public final class H264AnnexB {

    /** NAL unit types we care about (low 5 bits of the first byte). */
    public static final int NAL_NON_IDR_SLICE = 1;
    public static final int NAL_IDR_SLICE = 5;
    public static final int NAL_SEI = 6;
    public static final int NAL_SPS = 7;
    public static final int NAL_PPS = 8;
    public static final int NAL_AUD = 9;

    /** Type of a NAL's first byte, or -1 for an empty NAL. */
    public static int nalType(byte[] nal) {
        return nal == null || nal.length == 0 ? -1 : nal[0] & 0x1F;
    }

    /** Result of one {@link Splitter#feed(byte[])} call. */
    public static final class SplitResult {
        public final List<byte[]> nals;
        /** Bytes held back: the tail of an incomplete NAL. */
        public final byte[] remainder;

        SplitResult(List<byte[]> nals, byte[] remainder) {
            this.nals = nals;
            this.remainder = remainder;
        }
    }

    /**
     * Stateful Annex B splitter. Each NAL is returned WITHOUT its
     * start code. A NAL is complete only once the NEXT start code
     * has been seen, so the tail is always held back.
     */
    public static final class Splitter {
        private byte[] remainder = new byte[0];

        /** Feeds the next socket chunk; returns the NALs that
         * became complete with this chunk. */
        public List<byte[]> feed(byte[] chunk) {
            byte[] data;
            if (remainder.length == 0) {
                data = chunk;
            } else {
                data = new byte[remainder.length + chunk.length];
                System.arraycopy(remainder, 0, data, 0, remainder.length);
                System.arraycopy(chunk, 0, data, remainder.length, chunk.length);
            }
            SplitResult result = split(data);
            remainder = result.remainder;
            return result.nals;
        }

        /** Bytes still held back (incomplete NAL tail). */
        public byte[] remainder() {
            return Arrays.copyOf(remainder, remainder.length);
        }

        /** Splits one buffer (mirror.py split_nals, ported).
         * {@code data} is the previous remainder + new bytes. */
        static SplitResult split(byte[] data) {
            List<byte[]> nals = new ArrayList<byte[]>();
            int start = -1;
            int i = 0;
            int n = data.length;
            while (i + 2 < n) {
                if (data[i] == 0 && data[i + 1] == 0
                        && (data[i + 2] == 1
                        || (i + 3 < n && data[i + 2] == 0 && data[i + 3] == 1))) {
                    int scLen = data[i + 2] == 1 ? 3 : 4;
                    if (start >= 0) {
                        nals.add(Arrays.copyOfRange(data, start, i));
                    } else if (i > 0) {
                        // Tail of a NAL that started in an earlier
                        // chunk: it is complete now, keep it.
                        nals.add(Arrays.copyOfRange(data, 0, i));
                    }
                    start = i + scLen;
                    i += scLen;
                } else {
                    i++;
                }
            }
            if (start < 0) {
                return new SplitResult(nals, Arrays.copyOf(data, data.length));
            }
            return new SplitResult(nals, Arrays.copyOfRange(data, start, data.length));
        }
    }

    /**
     * Stateful access-unit grouper (mirror.py group_access_units,
     * ported). Feed it NALs in order; it hands back complete
     * access units (one frame each). SPS/PPS/SEI/AUD attach to
     * the following unit; a slice NAL starts a new unit when the
     * current unit already holds a slice.
     */
    public static final class Grouper {
        private final List<byte[]> pending = new ArrayList<byte[]>();
        private boolean pendingHasSlice;

        /** Feeds NALs; returns the access units completed. */
        public List<List<byte[]>> feed(List<byte[]> nals) {
            List<List<byte[]>> units = new ArrayList<List<byte[]>>();
            for (byte[] nal : nals) {
                int t = nalType(nal);
                if ((t == NAL_NON_IDR_SLICE || t == NAL_IDR_SLICE) && pendingHasSlice) {
                    units.add(new ArrayList<byte[]>(pending));
                    pending.clear();
                    pending.add(nal);
                    pendingHasSlice = true;
                } else {
                    pending.add(nal);
                    if (t == NAL_NON_IDR_SLICE || t == NAL_IDR_SLICE) {
                        pendingHasSlice = true;
                    }
                }
            }
            return units;
        }

        /** NALs held for the next unit (not yet complete). */
        public List<byte[]> pending() {
            return new ArrayList<byte[]>(pending);
        }
    }

    /** Joins one access unit back into Annex B (4-byte start code
     * before every NAL), as the decoder expects. */
    public static byte[] joinAnnexB(List<byte[]> unit) {
        int total = 0;
        for (byte[] nal : unit) {
            total += 4 + nal.length;
        }
        byte[] out = new byte[total];
        int pos = 0;
        for (byte[] nal : unit) {
            out[pos++] = 0;
            out[pos++] = 0;
            out[pos++] = 0;
            out[pos++] = 1;
            System.arraycopy(nal, 0, out, pos, nal.length);
            pos += nal.length;
        }
        return out;
    }

    /** True when the unit holds a keyframe (an IDR slice). */
    public static boolean isKeyFrame(List<byte[]> unit) {
        for (byte[] nal : unit) {
            if (nalType(nal) == NAL_IDR_SLICE) {
                return true;
            }
        }
        return false;
    }

    private H264AnnexB() {
    }
}
