package com.niteshkumar.tvremote.direct;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Per-TV-profile channel numbering (v1.7.0, S1). Pure Java, no
 * Android classes, so it is desktop-tested.
 *
 * <p>Three layers, in priority order, for every channel key
 * (Channel.overrideKey()): a manual override (the long-press
 * dialog, always wins), an imported/calibrated number (from an
 * M3U import, bulk renumber, or anchor shift), and the file-order
 * seed number. The bundled list is never rewritten: this map is
 * a separate layer stored per TV profile (CertStore), never
 * global. Undo restores the imported layer only — manual
 * overrides survive an undo or a reset of the imported layer.
 * Numbers are always 1..9999; a shift that would push any number
 * below 1 is refused outright (previewShift).</p>
 *
 * <p>Encoding: one entry per line, {@code <source>}<U+001F>
 * {@code <escaped key>}<U+001F>{@code <number>}, where source
 * is {@code O} (override) or {@code I} (imported). Keys are
 * escaped like TvProfiles (backslash, U+001F, U+001E, newline,
 * carriage return). Malformed lines are skipped on decode,
 * never fatal.</p>
 */
public final class NumberingMap {

    public static final int SOURCE_OVERRIDE = 1;
    public static final int SOURCE_IMPORTED = 2;

    public static final int MIN_NUMBER = 1;
    public static final int MAX_NUMBER = 9999;

    private final Map<String, Integer> overrides = new LinkedHashMap<String, Integer>();
    private final Map<String, Integer> imported = new LinkedHashMap<String, Integer>();

    public NumberingMap() {
    }

    public static boolean isValidNumber(int number) {
        return number >= MIN_NUMBER && number <= MAX_NUMBER;
    }

    /** Effective number: override wins, then imported, then the seed. */
    public int effectiveNumber(String key, int seed) {
        Integer override = overrides.get(key);
        if (override != null) {
            return override.intValue();
        }
        Integer imp = imported.get(key);
        if (imp != null) {
            return imp.intValue();
        }
        return seed;
    }

    /** Which layer supplies the effective number: SOURCE_* or 0 (seed). */
    public int sourceOf(String key) {
        if (overrides.containsKey(key)) {
            return SOURCE_OVERRIDE;
        }
        if (imported.containsKey(key)) {
            return SOURCE_IMPORTED;
        }
        return 0;
    }

    public Integer overrideFor(String key) {
        return overrides.get(key);
    }

    public Integer importedFor(String key) {
        return imported.get(key);
    }

    public boolean hasOverride(String key) {
        return overrides.containsKey(key);
    }

    public boolean hasImported(String key) {
        return imported.containsKey(key);
    }

    public void setOverride(String key, int number) {
        if (key == null || !isValidNumber(number)) {
            return;
        }
        overrides.put(key, Integer.valueOf(number));
    }

    public void clearOverride(String key) {
        overrides.remove(key);
    }

    public void setImported(String key, int number) {
        if (key == null || !isValidNumber(number)) {
            return;
        }
        imported.put(key, Integer.valueOf(number));
    }

    public void clearImportedFor(String key) {
        imported.remove(key);
    }

    /** Clears the imported layer only; overrides survive. */
    public void clearImported() {
        imported.clear();
    }

    /** Clears both layers: every channel falls back to its seed. */
    public void clearAll() {
        overrides.clear();
        imported.clear();
    }

    public int overrideCount() {
        return overrides.size();
    }

    public int importedCount() {
        return imported.size();
    }

    public boolean isEmpty() {
        return overrides.isEmpty() && imported.isEmpty();
    }

    public Map<String, Integer> overridesView() {
        return new LinkedHashMap<String, Integer>(overrides);
    }

    public Map<String, Integer> importedView() {
        return new LinkedHashMap<String, Integer>(imported);
    }

    /** Applies a whole imported layer at once (import / bulk
     * renumber / anchor shift), replacing the previous imported
     * layer. Overrides are untouched. */
    public void applyImported(Map<String, Integer> numbers) {
        imported.clear();
        if (numbers == null) {
            return;
        }
        for (Map.Entry<String, Integer> e : numbers.entrySet()) {
            if (e.getKey() != null && e.getValue() != null
                    && isValidNumber(e.getValue().intValue())) {
                imported.put(e.getKey(), e.getValue());
            }
        }
    }

    /** Encodes only the imported layer, for the undo snapshot. */
    public String encodeImported() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : imported.entrySet()) {
            sb.append('I').append('\u001f').append(escape(e.getKey()))
                    .append('\u001f').append(e.getValue().intValue()).append('\n');
        }
        return sb.toString();
    }

    /** Restores an imported layer previously captured by
     * {@link #encodeImported()}. Overrides are untouched. */
    public void restoreImported(String encoded) {
        imported.clear();
        if (encoded == null || encoded.isEmpty()) {
            return;
        }
        NumberingMap decoded = decode(encoded);
        imported.putAll(decoded.imported);
    }

    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : overrides.entrySet()) {
            sb.append('O').append('\u001f').append(escape(e.getKey()))
                    .append('\u001f').append(e.getValue().intValue()).append('\n');
        }
        sb.append(encodeImported());
        return sb.toString();
    }

    public static NumberingMap decode(String encoded) {
        NumberingMap map = new NumberingMap();
        if (encoded == null || encoded.isEmpty()) {
            return map;
        }
        String[] lines = encoded.split("\n", -1);
        for (String line : lines) {
            if (line.isEmpty()) {
                continue;
            }
            String[] f = line.split("\u001f", -1);
            if (f.length != 3) {
                continue;
            }
            int number;
            try {
                number = Integer.parseInt(f[2]);
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (!isValidNumber(number)) {
                continue;
            }
            String key = unescape(f[1]);
            if (key.isEmpty()) {
                continue;
            }
            if ("O".equals(f[0])) {
                map.overrides.put(key, Integer.valueOf(number));
            } else if ("I".equals(f[0])) {
                map.imported.put(key, Integer.valueOf(number));
            }
        }
        return map;
    }

    private static String escape(String value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '\u001f') {
                sb.append("\\f");
            } else if (c == '\u001e') {
                sb.append("\\e");
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c == '\r') {
                sb.append("\\r");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String unescape(String value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(i + 1);
                if (next == '\\') {
                    sb.append('\\');
                    i++;
                } else if (next == 'f') {
                    sb.append('\u001f');
                    i++;
                } else if (next == 'e') {
                    sb.append('\u001e');
                    i++;
                } else if (next == 'n') {
                    sb.append('\n');
                    i++;
                } else if (next == 'r') {
                    sb.append('\r');
                    i++;
                } else {
                    sb.append(c);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Result of previewing a uniform shift of effective numbers. */
    public static final class ShiftPreview {
        /** Shifted numbers by key; null when blocked. */
        public final Map<String, Integer> numbers;
        /** True when some number would fall below 1: no shift. */
        public final boolean blockedBelowOne;
        /** How many numbers collide after the shift (duplicates
         * need user confirmation before applying). */
        public final int duplicateCount;

        ShiftPreview(Map<String, Integer> numbers, boolean blockedBelowOne, int duplicateCount) {
            this.numbers = numbers;
            this.blockedBelowOne = blockedBelowOne;
            this.duplicateCount = duplicateCount;
        }
    }

    /**
     * Previews shifting every current effective number by
     * {@code offset}. Blocked (numbers null) when any result
     * would be below 1. Duplicate results are counted, not
     * blocked — the caller confirms those with the user.
     */
    public static ShiftPreview previewShift(Map<String, Integer> currentEffective, int offset) {
        Map<String, Integer> shifted = new LinkedHashMap<String, Integer>();
        Map<Integer, Integer> counts = new LinkedHashMap<Integer, Integer>();
        for (Map.Entry<String, Integer> e : currentEffective.entrySet()) {
            int next = e.getValue().intValue() + offset;
            if (next < MIN_NUMBER) {
                return new ShiftPreview(null, true, 0);
            }
            if (next > MAX_NUMBER) {
                next = MAX_NUMBER;
            }
            shifted.put(e.getKey(), Integer.valueOf(next));
            Integer c = counts.get(Integer.valueOf(next));
            counts.put(Integer.valueOf(next), Integer.valueOf(c == null ? 1 : c.intValue() + 1));
        }
        int dups = 0;
        for (Integer c : counts.values()) {
            if (c.intValue() > 1) {
                dups += c.intValue() - 1;
            }
        }
        return new ShiftPreview(shifted, false, dups);
    }
}
