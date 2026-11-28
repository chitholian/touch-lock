package com.childlocker.touchlock;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;

public class MainActivity extends Activity {
    public static final String ACTION_LOCK_FROM_TILE =
            "com.childlocker.touchlock.LOCK_FROM_TILE";
    private static final int NOTIFICATION_PERMISSION_REQUEST = 1;

    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        status = findViewById(R.id.status);
        Button lock = findViewById(R.id.lock);
        Button unlock = findViewById(R.id.unlock);

        lock.setOnClickListener(v -> startLock());
        unlock.setOnClickListener(v -> stopLock());

        if (TouchLockService.ACTION_UNLOCK.equals(getIntent().getAction())) {
            stopLock();
            finish();
            return;
        }

        requestNotificationPermissionIfNeeded();
        updateStatus();
        if (ACTION_LOCK_FROM_TILE.equals(getIntent().getAction())) {
            startLock();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (TouchLockService.ACTION_UNLOCK.equals(intent.getAction())) {
            stopLock();
            finish();
        } else if (ACTION_LOCK_FROM_TILE.equals(intent.getAction())) {
            startLock();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void startLock() {
        if (!Settings.canDrawOverlays(this)) {
            status.setText("Allow display over other apps, then tap Lock again.");
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
            return;
        }

        startOverlay();
        status.setText("Locked. Video stays visible; touches are blocked.");
    }

    private void startOverlay() {
        Intent intent = new Intent(this, TouchLockService.class)
                .setAction(TouchLockService.ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private void stopLock() {
        stopService(new Intent(this, TouchLockService.class)
                .setAction(TouchLockService.ACTION_STOP));
        status.setText("Unlocked.");
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    NOTIFICATION_PERMISSION_REQUEST
            );
        }
    }

    private void updateStatus() {
        status.setText(TouchLockService.isRunning()
                ? "Locked. Video stays visible; touches are blocked."
                : "Unlocked.");
    }
}
