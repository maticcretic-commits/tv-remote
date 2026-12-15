package com.niteshkumar.tvremote.direct;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Language + genre derivation for the Channels screen (v2.1.8).
 * Pure Java, no Android classes, so the derivation is desktop-tested.
 *
 * <p>Groups are the source of truth — no invented per-channel
 * metadata. The curated 65-channel OwnTV playlist has 12 groups,
 * and every one maps to exactly one language and one genre:</p>
 *
 * <p>Language: Hindi = "Hindi News" (15) + "Hindi GEC" (7) +
 * "Hindi Movies" (3) + "Hindi Sports" (2) + "Bihar &amp; Jharkhand"
 * (5) + "Bhojpuri" (1) = 33. English = "World News" (18) +
 * "UK &amp; US General" (4) + "Sports" (3) + "Kids" (3) +
 * "Documentary" (3) + "Entertainment &amp; Movies" (1) = 32.
 * 33 + 32 = 65.</p>
 *
 * <p>Genre: News = Hindi News + World News (33); Movies = Hindi
 * Movies + Entertainment &amp; Movies (4); Entertainment = Hindi
 * GEC (7); Sports = Sports + Hindi Sports (5); Kids (3);
 * Documentary (3); Regional = Bihar &amp; Jharkhand + Bhojpuri
 * (6); General = UK &amp; US General (4). 33 + 4 + 7 + 5 + 3 + 3
 * + 6 + 4 = 65.</p>
 *
 * <p>An imported playlist can carry groups this file has never
 * seen. The fallbacks keep the derivation total — a channel is
 * never left without a language or a genre: an unknown group
 * reads as Hindi only when its name says so ("Hindi",
 * "Bhojpuri", "Bihar", "Jharkhand"), otherwise English; an
 * unknown group is General. The curated 65 are all known groups,
 * so the fallbacks never fire for them (asserted by test).</p>
 */
public final class ChannelFilters {

    private ChannelFilters() {
    }

    public static final String LANGUAGE_ALL = "All";
    public static final String LANGUAGE_HINDI = "Hindi";
    public static final String LANGUAGE_ENGLISH = "English";
    /** Chip order on the language row. */
    public static final String[] LANGUAGES = {
            LANGUAGE_ALL, LANGUAGE_HINDI, LANGUAGE_ENGLISH
    };

    public static final String GENRE_ALL = "All";
    public static final String GENRE_NEWS = "News";
    public static final String GENRE_MOVIES = "Movies";
    public static final String GENRE_ENTERTAINMENT = "Entertainment";
    public static final String GENRE_SPORTS = "Sports";
    public static final String GENRE_KIDS = "Kids";
    public static final String GENRE_DOCUMENTARY = "Documentary";
    public static final String GENRE_REGIONAL = "Regional";
    public static final String GENRE_GENERAL = "General";
    /** Chip order on the genre row. */
    public static final String[] GENRES = {
            GENRE_ALL, GENRE_NEWS, GENRE_MOVIES, GENRE_ENTERTAINMENT,
            GENRE_SPORTS, GENRE_KIDS, GENRE_DOCUMENTARY, GENRE_REGIONAL,
            GENRE_GENERAL
    };

    /** The six Hindi groups of the curated playlist. */
    private static final Set<String> HINDI_GROUPS = new HashSet<String>(Arrays.asList(
            "Hindi News", "Hindi GEC", "Hindi Movies", "Hindi Sports",
            "Bihar & Jharkhand", "Bhojpuri"));

    /** Every curated group maps to exactly one genre. */
    private static final Map<String, String> GENRE_BY_GROUP =
            new HashMap<String, String>();
    static {
        GENRE_BY_GROUP.put("Hindi News", GENRE_NEWS);
        GENRE_BY_GROUP.put("World News", GENRE_NEWS);
        GENRE_BY_GROUP.put("Hindi Movies", GENRE_MOVIES);
        GENRE_BY_GROUP.put("Entertainment & Movies", GENRE_MOVIES);
        GENRE_BY_GROUP.put("Hindi GEC", GENRE_ENTERTAINMENT);
        GENRE_BY_GROUP.put("Sports", GENRE_SPORTS);
        GENRE_BY_GROUP.put("Hindi Sports", GENRE_SPORTS);
        GENRE_BY_GROUP.put("Kids", GENRE_KIDS);
        GENRE_BY_GROUP.put("Documentary", GENRE_DOCUMENTARY);
        GENRE_BY_GROUP.put("Bihar & Jharkhand", GENRE_REGIONAL);
        GENRE_BY_GROUP.put("Bhojpuri", GENRE_REGIONAL);
        GENRE_BY_GROUP.put("UK & US General", GENRE_GENERAL);
    }

    public static String languageOfGroup(String group) {
        if (group == null) {
            return LANGUAGE_ENGLISH;
        }
        if (HINDI_GROUPS.contains(group)) {
            return LANGUAGE_HINDI;
        }
        if (GENRE_BY_GROUP.containsKey(group)) {
            return LANGUAGE_ENGLISH;
        }
        // Unknown group (imported playlist): Hindi only when the
        // group name says so; everything else reads as English.
        if (group.contains("Hindi") || group.contains("Bhojpuri")
                || group.contains("Bihar") || group.contains("Jharkhand")) {
            return LANGUAGE_HINDI;
        }
        return LANGUAGE_ENGLISH;
    }

    public static String genreOfGroup(String group) {
        if (group == null) {
            return GENRE_GENERAL;
        }
        String genre = GENRE_BY_GROUP.get(group);
        return genre == null ? GENRE_GENERAL : genre;
    }

    public static String languageOf(Channel channel) {
        return languageOfGroup(channel.group);
    }

    public static String genreOf(Channel channel) {
        return genreOfGroup(channel.group);
    }

    public static boolean matchesLanguage(Channel channel, String language) {
        return LANGUAGE_ALL.equals(language)
                || languageOf(channel).equals(language);
    }

    public static boolean matchesGenre(Channel channel, String genre) {
        return GENRE_ALL.equals(genre) || genreOf(channel).equals(genre);
    }

    /**
     * The full Channels predicate: language AND genre AND name
     * search. {@code queryLower} is the search text already
     * lowercased; empty or null matches every name. This is the
     * predicate the Channels screen applies — the desktop test
     * exercises this exact method, not a copy of it.
     */
    public static boolean matches(Channel channel, String language,
            String genre, String queryLower) {
        if (!matchesLanguage(channel, language)) {
            return false;
        }
        if (!matchesGenre(channel, genre)) {
            return false;
        }
        if (queryLower == null || queryLower.isEmpty()) {
            return true;
        }
        return channel.name.toLowerCase().contains(queryLower);
    }

    public static int countLanguage(List<Channel> channels, String language) {
        int count = 0;
        for (Channel channel : channels) {
            if (matchesLanguage(channel, language)) {
                count++;
            }
        }
        return count;
    }

    public static int countGenre(List<Channel> channels, String genre) {
        int count = 0;
        for (Channel channel : channels) {
            if (matchesGenre(channel, genre)) {
                count++;
            }
        }
        return count;
    }

    /** True for a stored language-filter value the app may honour. */
    public static boolean isLanguage(String value) {
        return LANGUAGE_ALL.equals(value)
                || LANGUAGE_HINDI.equals(value)
                || LANGUAGE_ENGLISH.equals(value);
    }

    /** True for a stored genre-filter value the app may honour. */
    public static boolean isGenre(String value) {
        for (String genre : GENRES) {
            if (genre.equals(value)) {
                return true;
            }
        }
        return false;
    }

    /** Channels of one language, in list order (chip counts use the counters above). */
    public static List<Channel> ofLanguage(List<Channel> channels, String language) {
        List<Channel> out = new ArrayList<Channel>();
        for (Channel channel : channels) {
            if (matchesLanguage(channel, language)) {
                out.add(channel);
            }
        }
        return out;
    }

    /** Channels of one genre, in list order. */
    public static List<Channel> ofGenre(List<Channel> channels, String genre) {
        List<Channel> out = new ArrayList<Channel>();
        for (Channel channel : channels) {
            if (matchesGenre(channel, genre)) {
                out.add(channel);
            }
        }
        return out;
    }
}
