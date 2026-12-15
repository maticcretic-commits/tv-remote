package com.niteshkumar.tvremote.direct;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Voice transcript interpretation (v1.7.0, S3). Pure Java, no
 * Android classes, so it is desktop-tested. Speech recognition
 * itself lives in MainActivity (Android SpeechRecognizer); this
 * class only decides what a transcript MEANS:
 *
 * <ul>
 * <li>a numeric request ("channel 5", "5") — digits+Enter via
 * the existing channel path;</li>
 * <li>a channel-name request — the single loaded channel the
 * transcript identifies, or null when none does or more than
 * one does (the caller shows the honest fallback).</li>
 * </ul>
 *
 * <p>Matching is deliberately conservative: a transcript
 * matches a channel when the transcript's words are all words
 * of the channel name, or the channel name's words are all in
 * the transcript. Among several candidates the most specific
 * (fewest extra words) wins; a tie means no match. Nothing
 * here guesses, and nothing here talks to the TV.</p>
 */
public final class VoiceMatch {

    private VoiceMatch() {
    }

    /** Words of a string: lowercase letters/digits runs. */
    static List<String> words(String value) {
        List<String> out = new ArrayList<String>();
        if (value == null) {
            return out;
        }
        StringBuilder current = new StringBuilder();
        String lower = value.toLowerCase();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                current.append(c);
            } else if (current.length() > 0) {
                out.add(current.toString());
                current.setLength(0);
            }
        }
        if (current.length() > 0) {
            out.add(current.toString());
        }
        return out;
    }

    /**
     * Parses a numeric channel request. Accepts a bare number
     * ("5"), "channel 5", "channel number 5", and "switch to
     * channel 5" (leading verbs ignored). Returns null for
     * anything else, including numbers mixed with other words.
     */
    public static Integer parseNumericRequest(String transcript) {
        if (transcript == null) {
            return null;
        }
        List<String> ws = words(transcript);
        if (ws.isEmpty()) {
            return null;
        }
        // Strip a leading "channel" / "number" / common verbs.
        int i = 0;
        while (i < ws.size()) {
            String w = ws.get(i);
            if (w.equals("channel") || w.equals("number") || w.equals("switch")
                    || w.equals("go") || w.equals("to") || w.equals("open")
                    || w.equals("play") || w.equals("show") || w.equals("please")) {
                i++;
            } else {
                break;
            }
        }
        if (ws.size() - i != 1) {
            return null;
        }
        String digits = ws.get(i);
        for (int j = 0; j < digits.length(); j++) {
            char c = digits.charAt(j);
            if (c < '0' || c > '9') {
                return null;
            }
        }
        try {
            int number = Integer.parseInt(digits);
            if (number >= NumberingMap.MIN_NUMBER && number <= NumberingMap.MAX_NUMBER) {
                return Integer.valueOf(number);
            }
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    /**
     * Finds the single channel a transcript identifies, or null.
     * A channel is a candidate when every transcript word is a
     * word of its name, or every name word is a transcript word.
     * The candidate with the fewest unmatched name words wins;
     * a tie at the top means no match.
     */
    public static Channel bestMatch(List<Channel> channels, String transcript) {
        if (channels == null || transcript == null) {
            return null;
        }
        List<String> said = words(transcript);
        if (said.isEmpty()) {
            return null;
        }
        Set<String> saidSet = new LinkedHashSet<String>(said);
        Channel best = null;
        int bestExtra = Integer.MAX_VALUE;
        boolean tied = false;
        for (Channel c : channels) {
            List<String> nameWords = words(c.name);
            if (nameWords.isEmpty()) {
                continue;
            }
            Set<String> nameSet = new LinkedHashSet<String>(nameWords);
            boolean saidInName = nameSet.containsAll(saidSet);
            boolean nameInSaid = saidSet.containsAll(nameSet);
            if (!saidInName && !nameInSaid) {
                continue;
            }
            int extra = nameSet.size() - countShared(nameSet, saidSet);
            if (extra < bestExtra) {
                best = c;
                bestExtra = extra;
                tied = false;
            } else if (extra == bestExtra) {
                tied = true;
            }
        }
        return tied ? null : best;
    }

    private static int countShared(Set<String> a, Set<String> b) {
        int n = 0;
        for (String s : a) {
            if (b.contains(s)) {
                n++;
            }
        }
        return n;
    }
}
