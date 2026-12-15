package com.niteshkumar.tvremote.direct;

/** One channel from the embedded playlist data file. */
public final class Channel {
    public final int seedNumber;
    public final String name;
    public final String group;
    public final String tvgId;
    public final String logo;
    public final String url;

    public Channel(int seedNumber, String name, String group, String tvgId, String logo, String url) {
        this.seedNumber = seedNumber;
        this.name = name;
        this.group = group;
        this.tvgId = tvgId;
        this.logo = logo;
        this.url = url;
    }

    /** Stable key for the persisted number override, favourites, and
     * recents: the tvg-id when the playlist supplies one, otherwise
     * the channel name. Names are stable within one playlist; the
     * tvg-id form is preferred wherever the playlist has ids. */
    public String overrideKey() {
        if (tvgId != null && !tvgId.isEmpty()) {
            return tvgId;
        }
        return "name:" + name;
    }
}
