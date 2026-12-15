package com.niteshkumar.tvremote.direct;

import android.content.Intent;
import android.service.quicksettings.TileService;

/**
 * Quick Settings tile (v1.9.0): tap opens the remote app. That is
 * the whole job, deliberately: a tile has no long-press action of
 * its own (the system reserves long-press for the tile's settings),
 * and sending a key from a tile without showing the app would hide
 * failures — a power toggle that silently did nothing is worse than
 * opening the app. Power lives on the remote screen and the widget.
 */
public final class RemoteTileService extends TileService {

    @Override
    public void onClick() {
        super.onClick();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivityAndCollapse(intent);
    }
}
