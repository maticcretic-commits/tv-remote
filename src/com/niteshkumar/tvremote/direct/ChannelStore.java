package com.niteshkumar.tvremote.direct;

import java.io.BufferedReader;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses the embedded channel data file (assets/channels.txt), written
 * by tools/gen_channels.py from the M3U playlist. Format: one channel
 * per line, fields separated by U+001F:
 * number, name, group-title, tvg-id, tvg-logo, stream url.
 *
 * parseM3u() is the same parser in Java, for user-imported playlists
 * (v1.4.0): identical rules to gen_channels.py — the display name is
 * the text after the LAST comma on the #EXTINF line, the stream URL
 * is the first following non-empty line that is not a #-directive
 * (#EXTVLCOPT lines included), and only a trailing " (NNNp)"
 * resolution suffix is stripped from display names. Numbers are
 * 1-based file order, exactly as the playlist lists them, so digit
 * keys match a player loading the same playlist. No cap: large
 * lists are handled by search in the UI.
 */
public final class ChannelStore {

    private ChannelStore() {
    }

    public static List<Channel> load(InputStream in) throws IOException {
        List<Channel> channels = new ArrayList<Channel>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                String[] fields = line.split("\u001f", -1);
                if (fields.length != 6) {
                    throw new IOException("Bad channel line (expected 6 fields): " + line);
                }
                int number;
                try {
                    number = Integer.parseInt(fields[0].trim());
                } catch (NumberFormatException e) {
                    throw new IOException("Bad channel number: " + fields[0]);
                }
                channels.add(new Channel(number, fields[1], fields[2], fields[3], fields[4], fields[5]));
            }
        } finally {
            reader.close();
        }
        return channels;
    }

    /** Parses the persisted format from a String without a byte[] copy
     * (v1.5.0: avoids the UTF-8 byte copy loadChannels used to make). */
    public static List<Channel> loadText(String text) throws IOException {
        List<Channel> channels = new ArrayList<Channel>();
        BufferedReader reader = new BufferedReader(new StringReader(text));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                String[] fields = line.split("\u001f", -1);
                if (fields.length != 6) {
                    throw new IOException("Bad channel line (expected 6 fields): " + line);
                }
                int number;
                try {
                    number = Integer.parseInt(fields[0].trim());
                } catch (NumberFormatException e) {
                    throw new IOException("Bad channel number: " + fields[0]);
                }
                channels.add(new Channel(number, fields[1], fields[2], fields[3], fields[4], fields[5]));
            }
        } finally {
            reader.close();
        }
        return channels;
    }

    /** Parses M3U text with the gen_channels.py rules (see class comment).
     * Streams line by line (v1.5.0 crash fix): only the pending #EXTINF
     * line plus the channel list is held, so a 12,000-entry playlist
     * never holds the whole raw file in memory. Progress is reported
     * every 500 parsed channels; cancellation throws
     * {@link ImportCancelled} carrying the count parsed so far.
     *
     * <p>Malformed-input divergence from the old all-lines parser: when
     * two #EXTINF lines precede one URL line, the old parser gave the
     * URL to BOTH entries; the streaming parser gives it to the second
     * only (the first is dropped). Well-formed playlists — one URL per
     * #EXTINF, #EXTVLCOPT/blank lines in between — parse identically.
     * An #EXTINF with no following URL is skipped in both versions.</p>
     */
    public interface ParseListener {
        void onProgress(int channelsParsed);
        boolean isCancelled();
    }

    public static final class ImportCancelled extends IOException {
        public final int channelsParsed;
        public ImportCancelled(int channelsParsed) {
            super("Import cancelled after " + channelsParsed + " channels");
            this.channelsParsed = channelsParsed;
        }
    }

    /** InputStream wrapper that enforces a byte cap and reports bytes read. */
    public static final class CappedInputStream extends FilterInputStream {
        private final long capBytes;
        private long bytesRead = 0;

        public CappedInputStream(InputStream in, long capBytes) {
            super(in);
            this.capBytes = capBytes;
        }

        public long bytesRead() {
            return bytesRead;
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) {
                bytesRead++;
                checkCap();
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) {
                bytesRead += n;
                checkCap();
            }
            return n;
        }

        private void checkCap() throws IOException {
            if (bytesRead > capBytes) {
                throw new IOException("Playlist file exceeds the "
                        + (capBytes / (1024 * 1024)) + " MB cap");
            }
        }
    }

    public static List<Channel> parseM3u(InputStream in) throws IOException {
        return parseM3u(in, null);
    }

    public static List<Channel> parseM3u(InputStream in,
            ParseListener listener) throws IOException {
        List<Channel> channels = new ArrayList<Channel>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        try {
            String pendingExtinf = null;
            String raw;
            while ((raw = reader.readLine()) != null) {
                if (listener != null && listener.isCancelled()) {
                    throw new ImportCancelled(channels.size());
                }
                String line = raw.trim();
                if (line.startsWith("#EXTINF")) {
                    // A previous #EXTINF with no URL line is dropped:
                    // only the newest pending line survives (see the
                    // divergence note above).
                    pendingExtinf = line;
                } else if (pendingExtinf != null && !line.isEmpty()
                        && !line.startsWith("#")) {
                    channels.add(parseEntry(pendingExtinf, line, channels.size() + 1));
                    pendingExtinf = null;
                    if (listener != null && (channels.size() % 500) == 0) {
                        listener.onProgress(channels.size());
                    }
                }
                // Comment lines (#EXTVLCOPT etc.) and blank lines are
                // skipped WITHOUT clearing pendingExtinf: the URL may
                // follow option lines, as in the original parser.
            }
        } finally {
            reader.close();
        }
        return channels;
    }

    private static Channel parseEntry(String extinf, String url, int number) {
        String name = "";
        int comma = extinf.lastIndexOf(',');
        if (comma >= 0 && comma + 1 < extinf.length()) {
            name = extinf.substring(comma + 1).trim();
        }
        if (name.isEmpty()) {
            name = "Channel " + number;
        }
        return new Channel(number, cleanName(name),
                attrOr(extinf, "group-title", "Other"),
                attr(extinf, "tvg-id"), attr(extinf, "tvg-logo"), url);
    }

    /** Strips only a trailing " (NNNp)" resolution suffix. */
    static String cleanName(String raw) {
        String name = raw.trim();
        if (name.length() > 4 && name.endsWith("p)")) {
            int open = name.lastIndexOf(" (");
            if (open >= 0) {
                String digits = name.substring(open + 2, name.length() - 2);
                boolean allDigits = digits.length() > 0;
                for (int i = 0; i < digits.length(); i++) {
                    if (digits.charAt(i) < '0' || digits.charAt(i) > '9') {
                        allDigits = false;
                        break;
                    }
                }
                if (allDigits) {
                    return name.substring(0, open);
                }
            }
        }
        return name;
    }

    private static String attr(String line, String key) {
        String marker = key + "=\"";
        int start = line.indexOf(marker);
        if (start < 0) {
            return "";
        }
        int valueStart = start + marker.length();
        int end = line.indexOf('"', valueStart);
        if (end < 0) {
            return "";
        }
        return line.substring(valueStart, end);
    }

    private static String attrOr(String line, String key, String fallback) {
        String value = attr(line, key);
        return value.isEmpty() ? fallback : value;
    }

    /** Serialises channels in the channels.txt format, for persistence
     * of an imported playlist. Field separators and newlines inside
     * values are replaced with spaces so a round-trip through load()
     * is exact for ordinary playlists. */
    public static String serialize(List<Channel> channels) {
        StringBuilder out = new StringBuilder();
        for (Channel c : channels) {
            if (out.length() > 0) {
                out.append('\n');
            }
            out.append(c.seedNumber).append('\u001f')
                    .append(safe(c.name)).append('\u001f')
                    .append(safe(c.group)).append('\u001f')
                    .append(safe(c.tvgId)).append('\u001f')
                    .append(safe(c.logo)).append('\u001f')
                    .append(safe(c.url));
        }
        if (out.length() > 0) {
            out.append('\n');
        }
        return out.toString();
    }

    private static String safe(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\u001f', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
