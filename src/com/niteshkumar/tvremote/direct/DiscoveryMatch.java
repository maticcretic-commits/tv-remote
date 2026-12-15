package com.niteshkumar.tvremote.direct;

import java.util.ArrayList;
import java.util.List;

/**
 * v1.8.0: decides what a discovered TV means against the saved
 * profiles. Pure Java, no Android classes, so it is desktop-tested.
 *
 * <p>Matching is by the stored mDNS instance name only, exact after
 * trim — a name is never guessed from a similar one, and an IP
 * address is never used as identity. The pairing (pinned server
 * certificate fingerprint) is tied to the TV, not the address, so
 * when a matched TV answers from a new IP the profile's address
 * moves and the pairing stands: no code, no re-pair.</p>
 *
 * <p>What this class does NOT do: it never creates profiles and
 * never touches storage. The caller applies the result (update the
 * address, record the service name, add a new profile) through
 * CertStore, which owns persistence.</p>
 */
public final class DiscoveryMatch {

    /** One TV as found on the Wi-Fi by mDNS discovery. */
    public static final class Discovered {
        public final String serviceName;
        public final String ip;
        public final int port;

        public Discovered(String serviceName, String ip, int port) {
            this.serviceName = serviceName == null ? "" : serviceName.trim();
            this.ip = ip == null ? "" : ip.trim();
            this.port = port;
        }
    }

    public enum Outcome {
        /** The discovered name belongs to a saved, paired TV. */
        MATCHED_PAIRED,
        /** The discovered name belongs to a saved TV that is not
         * paired yet (added earlier, pairing never finished). */
        MATCHED_UNPAIRED,
        /** No saved TV carries this discovered name. */
        NEW_TV,
        /** The discovery result itself is unusable (blank name or
         * blank/invalid IP) — ignore it, never create a profile. */
        INVALID
    }

    public static final class Result {
        public final Outcome outcome;
        /** The matched saved profile, or null for NEW_TV/INVALID. */
        public final TvProfiles.Profile profile;
        /** True when the matched TV answers from a different IP
         * than the one saved — the caller moves the address. */
        public final boolean ipChanged;

        public Result(Outcome outcome, TvProfiles.Profile profile, boolean ipChanged) {
            this.outcome = outcome;
            this.profile = profile;
            this.ipChanged = ipChanged;
        }
    }

    private DiscoveryMatch() {
    }

    /** Matches one discovery hit against the saved profiles.
     * Never throws for bad input: blank names and blank IPs come
     * back as INVALID. */
    public static Result match(TvProfiles profiles, Discovered found) {
        if (profiles == null || found == null
                || found.serviceName.isEmpty() || found.ip.isEmpty()) {
            return new Result(Outcome.INVALID, null, false);
        }
        TvProfiles.Profile saved = profiles.findByServiceName(found.serviceName);
        if (saved == null) {
            return new Result(Outcome.NEW_TV, null, false);
        }
        boolean ipChanged = !found.ip.equals(saved.ip);
        if (saved.paired) {
            return new Result(Outcome.MATCHED_PAIRED, saved, ipChanged);
        }
        return new Result(Outcome.MATCHED_UNPAIRED, saved, ipChanged);
    }

    /** v1.8.0 upgrade link: exactly one saved TV exists, it has
     * no stored service name (paired before v1.8.0), and exactly
     * one TV was discovered — that name may be offered as its
     * link. Anything else (no saved TV, several saved TVs, several
     * discovered TVs, or a name already stored) returns false:
     * the user picks instead of the app guessing. */
    public static boolean canOfferSingleLink(TvProfiles profiles, int discoveredCount) {
        if (profiles == null || discoveredCount != 1 || profiles.count() != 1) {
            return false;
        }
        TvProfiles.Profile only = profiles.all().get(0);
        return only.serviceName.isEmpty();
    }

    /** v2.1.9: saved profiles with no stored service name (paired
     * before v1.8.0) that a newly discovered TV could be linked
     * to. canOfferSingleLink only fires with exactly one saved TV
     * AND exactly one discovered TV — with two TVs saved, no offer
     * ever appeared, so the stick was added as a NEW unpaired TV
     * and a fresh pairing was forced. These candidates are only
     * ever OFFERED: the user picks one (or none), the app never
     * auto-links. Returns an empty list when there are none. */
    public static List<TvProfiles.Profile> linkCandidates(TvProfiles profiles) {
        List<TvProfiles.Profile> out = new ArrayList<TvProfiles.Profile>();
        if (profiles == null) {
            return out;
        }
        for (TvProfiles.Profile p : profiles.all()) {
            if (p.serviceName.isEmpty()) {
                out.add(p);
            }
        }
        return out;
    }
}
