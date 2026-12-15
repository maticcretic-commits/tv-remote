package com.niteshkumar.tvremote.direct;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses an M3U playlist for NUMBERING only (v1.7.0, S1): the
 * order channels appear plus any {@code tvg-chno} the file
 * carries. Stream URLs are never kept, never exposed, and never
 * persisted by this class. Pure Java, no Android classes, so it
 * is desktop-tested.
 *
 * <p>Parsing mirrors ChannelStore.parseM3u's state machine: an
 * #EXTINF line is pending until the first following non-empty,
 * non-# line (the URL); a second #EXTINF replaces the pending
 * one, and an #EXTINF with no URL is dropped. Only the name,
 * tvg-id, and tvg-chno of each entry are retained.</p>
 *
 * <p>Matching: an entry matches a loaded channel by tvg-id first
 * (exact, non-empty), then by normalised name (lowercase,
 * letters/digits only). A name shared by more than one loaded
 * channel is ambiguous and is never auto-applied. The number an
 * entry contributes is its tvg-chno when valid (&gt; 0), else its
 * 1-based file position. Numbers assigned to more than one
 * distinct channel are reported as duplicates for confirmation.</p>
 */
public final class NumberingImport {

    private NumberingImport() {
    }

    /** One playlist entry, numbering only. chno is -1 when
     * absent or not a positive integer; an oversized value is
     * kept raw and rejected later, at match time. */
    public static final class Entry {
        public final String tvgId;
        public final String name;
        public final int position;
        public final int chno;

        public Entry(String tvgId, String name, int position, int chno) {
            this.tvgId = tvgId == null ? "" : tvgId;
            this.name = name == null ? "" : name;
            this.position = position;
            this.chno = chno;
        }

        /** The number this entry contributes: tvg-chno, else file position. */
        public int number() {
            return chno > 0 ? chno : position;
        }
    }

    /** One applied match: a loaded channel's key and its new number. */
    public static final class Applied {
        public final String key;
        public final int number;
        public final boolean fromChno;

        public Applied(String key, int number, boolean fromChno) {
            this.key = key;
            this.number = number;
            this.fromChno = fromChno;
        }
    }

    /** Outcome of matching an imported file against the loaded list. */
    public static final class MatchResult {
        public final List<Applied> applied;
        public final List<String> ambiguousNames;
        public final int unmatchedCount;
        public final List<Integer> duplicateNumbers;
        /** tvg-ids (or name keys) that appeared more than once in
         * the file: the first occurrence wins, later ones are
         * skipped and reported here. */
        public final List<String> duplicateKeys;

        public MatchResult(List<Applied> applied, List<String> ambiguousNames,
                           int unmatchedCount, List<Integer> duplicateNumbers,
                           List<String> duplicateKeys) {
            this.applied = applied;
            this.ambiguousNames = ambiguousNames;
            this.unmatchedCount = unmatchedCount;
            this.duplicateNumbers = duplicateNumbers;
            this.duplicateKeys = duplicateKeys;
        }
    }

    public static List<Entry> parse(InputStream in) throws IOException {
        List<Entry> entries = new ArrayList<Entry>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        try {
            String pendingExtinf = null;
            String raw;
            while ((raw = reader.readLine()) != null) {
                String line = raw.trim();
                if (line.startsWith("#EXTINF")) {
                    pendingExtinf = line;
                } else if (pendingExtinf != null && !line.isEmpty()
                        && !line.startsWith("#")) {
                    Entry entry = parseEntry(pendingExtinf, entries.size() + 1);
                    if (entry != null) {
                        entries.add(entry);
                    }
                    pendingExtinf = null;
                }
            }
        } finally {
            reader.close();
        }
        return entries;
    }

    private static Entry parseEntry(String extinf, int position) {
        // The display name starts at the first comma OUTSIDE quotes:
        // attribute values may contain commas, and names may too.
        String name = "";
        int comma = -1;
        boolean inQuotes = false;
        for (int i = 0; i < extinf.length(); i++) {
            char c = extinf.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                comma = i;
                break;
            }
        }
        if (comma >= 0 && comma + 1 < extinf.length()) {
            name = extinf.substring(comma + 1).trim();
        }
        int chno = -1;
        String chnoRaw = attr(extinf, "tvg-chno");
        if (!chnoRaw.isEmpty()) {
            try {
                int v = Integer.parseInt(chnoRaw.trim());
                if (v > 0) {
                    chno = v;
                }
            } catch (NumberFormatException ignored) {
                // Invalid tvg-chno: fall back to file position.
            }
        }
        String id = attr(extinf, "tvg-id");
        String clean = ChannelStore.cleanName(name);
        if (clean.isEmpty() && id.isEmpty()) {
            // Malformed EXTINF line (no name, no id): skip it rather
            // than inventing an entry that can match nothing.
            return null;
        }
        return new Entry(id, clean, position, chno);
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

    /** Normalised name: lowercase, letters/digits only. */
    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        String lower = value.toLowerCase();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static MatchResult match(List<Entry> entries, List<Channel> channels) {
        List<Applied> applied = new ArrayList<Applied>();
        List<String> ambiguous = new ArrayList<String>();
        int unmatched = 0;
        // tvg-id index: ids shared by several loaded channels are
        // unusable for exact matching.
        Map<String, Channel> byId = new LinkedHashMap<String, Channel>();
        Map<String, Boolean> idShared = new LinkedHashMap<String, Boolean>();
        for (Channel c : channels) {
            if (c.tvgId == null || c.tvgId.isEmpty()) {
                continue;
            }
            if (byId.containsKey(c.tvgId)) {
                idShared.put(c.tvgId, Boolean.TRUE);
            } else {
                byId.put(c.tvgId, c);
            }
        }
        // Normalised-name index.
        Map<String, List<Channel>> byName = new LinkedHashMap<String, List<Channel>>();
        for (Channel c : channels) {
            String n = normalize(c.name);
            if (n.isEmpty()) {
                continue;
            }
            List<Channel> list = byName.get(n);
            if (list == null) {
                list = new ArrayList<Channel>();
                byName.put(n, list);
            }
            list.add(c);
        }
        Map<Integer, Integer> numberCounts = new LinkedHashMap<Integer, Integer>();
        // A key appearing twice in the file: the first occurrence
        // wins; later ones are skipped and reported, never silently
        // overwritten.
        List<String> duplicateKeys = new ArrayList<String>();
        java.util.Set<String> seenKeys = new java.util.HashSet<String>();
        for (Entry e : entries) {
            Channel hit = null;
            if (!e.tvgId.isEmpty() && byId.containsKey(e.tvgId)
                    && !Boolean.TRUE.equals(idShared.get(e.tvgId))) {
                hit = byId.get(e.tvgId);
            } else {
                String n = normalize(e.name);
                List<Channel> list = n.isEmpty() ? null : byName.get(n);
                if (list != null && list.size() == 1) {
                    hit = list.get(0);
                } else if (list != null && list.size() > 1) {
                    if (!ambiguous.contains(e.name)) {
                        ambiguous.add(e.name);
                    }
                    unmatched++;
                    continue;
                }
            }
            if (hit == null) {
                unmatched++;
                continue;
            }
            int number = e.number();
            if (!NumberingMap.isValidNumber(number)) {
                unmatched++;
                continue;
            }
            String key = hit.overrideKey();
            if (seenKeys.contains(key)) {
                if (!duplicateKeys.contains(key)) {
                    duplicateKeys.add(key);
                }
                continue;
            }
            seenKeys.add(key);
            applied.add(new Applied(key, number, e.chno > 0));
            Integer c = numberCounts.get(Integer.valueOf(number));
            numberCounts.put(Integer.valueOf(number), Integer.valueOf(c == null ? 1 : c.intValue() + 1));
        }
        List<Integer> duplicates = new ArrayList<Integer>();
        for (Map.Entry<Integer, Integer> e : numberCounts.entrySet()) {
            if (e.getValue().intValue() > 1) {
                duplicates.add(e.getKey());
            }
        }
        return new MatchResult(applied, ambiguous, unmatched, duplicates, duplicateKeys);
    }
}
