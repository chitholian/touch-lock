package com.childlocker.touchlock;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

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
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this,
                    "Allow display over other apps for Touch Lock first",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, TouchLockService.class);
        if (TouchLockService.isRunning()) {
            stopService(intent);
        } else {
            intent.setAction(TouchLockService.ACTION_START);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        }
        collapseShade();
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private void collapseShade() {
        Intent intent = new Intent(this, TileCollapseActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    this,
                    3,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            startActivityAndCollapse(pendingIntent);
        } else {
            startActivityAndCollapse(intent);
        }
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
