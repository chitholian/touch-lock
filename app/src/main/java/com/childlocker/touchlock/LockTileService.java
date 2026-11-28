package com.childlocker.touchlock;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class LockTileService extends TileService {
    static void requestUpdate(Context context) {
        TileService.requestListeningState(
                context,
                new ComponentName(context, LockTileService.class)
        );
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        boolean locked = TouchLockService.isRunning();
        Intent intent = new Intent(this, MainActivity.class)
                .setAction(locked
                        ? TouchLockService.ACTION_UNLOCK
                        : MainActivity.ACTION_LOCK_FROM_TILE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        startActivityAndCollapse(pendingIntent);
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean locked = TouchLockService.isRunning();
        tile.setState(locked ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(getString(R.string.tile_label));
        tile.setContentDescription(getString(
                locked ? R.string.tile_locked : R.string.tile_unlocked
        ));
        tile.updateTile();
    }
}
