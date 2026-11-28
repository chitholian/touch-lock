package com.childlocker.touchlock;

import static android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
import static android.view.WindowManager.LayoutParams.MATCH_PARENT;
import static android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

public class TouchLockService extends Service {
    private static final String TAG = "ChildLocker";

    static final String ACTION_START = "com.childlocker.touchlock.START";
    static final String ACTION_STOP = "com.childlocker.touchlock.STOP";
    static final String ACTION_UNLOCK = "com.childlocker.touchlock.UNLOCK";

    private static final String CHANNEL_ID = "touch_lock";
    private static final int NOTIFICATION_ID = 1;
    private static final int UNLOCK_SLOP_DP = 48;
    private static volatile boolean running = false;

    private WindowManager windowManager;
    private View blocker;
    private View handle;
    private float swipeStartX;
    private float swipeStartY;
    private boolean swipeAborted;

    public static boolean isRunning() {
        return running;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();

        if (ACTION_STOP.equals(action)) {
            stopLock();
            return START_NOT_STICKY;
        }

        if (!Settings.canDrawOverlays(this)) {
            stopLock();
            return START_NOT_STICKY;
        }

        if (blocker == null) {
            addOverlay();
        }

        running = true;
        startForegroundCompat();
        LockTileService.requestUpdate(this);
        return START_NOT_STICKY;
    }

    private void addOverlay() {
        FrameLayout root = new BlockerFrameLayout(this);
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setFocusable(true);
        root.setClickable(true);
        root.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                v.performClick();
            }
            Log.d(TAG, "blocked touch action=" + event.getAction());
            return true;
        });

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        float unlockDistance = screenWidth * 0.5f;
        float maxDrag = Math.max(unlockDistance, screenWidth - dp(16) - dp(40));
        int slop = dp(UNLOCK_SLOP_DP);

        LinearLayout handleRow = new SwipeHandleView(this);
        handleRow.setOrientation(LinearLayout.HORIZONTAL);
        handleRow.setGravity(Gravity.CENTER_VERTICAL);
        handleRow.setClickable(true);

        ImageView lockIcon = new ImageView(this);
        lockIcon.setImageResource(R.drawable.ic_swipe_lock);
        lockIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        handleRow.addView(lockIcon, new LinearLayout.LayoutParams(dp(20), dp(20)));

        ImageView arrowIcon = new ImageView(this);
        arrowIcon.setImageResource(R.drawable.ic_swipe_arrow);
        arrowIcon.setImageAlpha(170);
        arrowIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(dp(18), dp(20));
        arrowParams.setMargins(dp(2), 0, 0, 0);
        handleRow.addView(arrowIcon, arrowParams);

        handleRow.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                handleRow.animate().cancel();
                swipeStartX = event.getRawX();
                swipeStartY = event.getRawY();
                swipeAborted = false;
                return true;
            }
            float dx = event.getRawX() - swipeStartX;
            float dy = event.getRawY() - swipeStartY;
            if (action == MotionEvent.ACTION_MOVE) {
                if (!swipeAborted && Math.abs(dy) <= slop) {
                    handleRow.setTranslationX(Math.max(0f, Math.min(dx, maxDrag)));
                } else {
                    swipeAborted = true;
                    handleRow.setTranslationX(0f);
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP) {
                v.performClick();
                if (!swipeAborted && dx >= unlockDistance && Math.abs(dy) <= slop) {
                    Log.d(TAG, "unlock swipe accepted");
                    stopLock();
                } else {
                    resetHandle(true);
                }
                return true;
            }
            if (action == MotionEvent.ACTION_CANCEL) {
                swipeAborted = false;
                resetHandle(false);
                return true;
            }
            return true;
        });

        FrameLayout.LayoutParams handleParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                dp(20),
                Gravity.BOTTOM | Gravity.START
        );
        handleParams.setMargins(dp(16), 0, 0, dp(16));
        handleRow.setLayoutParams(handleParams);
        handle = handleRow;
        root.addView(handleRow);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                MATCH_PARENT,
                MATCH_PARENT,
                TYPE_APPLICATION_OVERLAY,
                FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSPARENT
        );
        params.gravity = Gravity.TOP | Gravity.START;

        windowManager.addView(root, params);
        blocker = root;
        Log.d(TAG, "overlay added");
    }

    private void resetHandle(boolean animate) {
        if (handle == null) {
            return;
        }
        handle.animate().cancel();
        if (animate) {
            handle.animate().translationX(0f).setDuration(150).start();
        } else {
            handle.setTranslationX(0f);
        }
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }

    private void startForegroundCompat() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification buildNotification() {
        Intent openApp = new Intent(this, MainActivity.class);
        PendingIntent openAppPendingIntent = PendingIntent.getActivity(
                this,
                0,
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent unlock = new Intent(this, MainActivity.class)
                .setAction(ACTION_UNLOCK);
        PendingIntent unlockPendingIntent = PendingIntent.getActivity(
                this,
                1,
                unlock,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setContentTitle("Touch screen locked")
                .setContentText("Video stays visible. Swipe the lock icon right or tap Unlock.")
                .setContentIntent(openAppPendingIntent)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(0, "Unlock", unlockPendingIntent)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Touch Lock",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Controls for the touch lock overlay");
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    private void stopLock() {
        running = false;
        removeOverlay();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void removeOverlay() {
        if (blocker != null) {
            resetHandle(false);
            if (blocker.getParent() != null) {
                windowManager.removeView(blocker);
                Log.d(TAG, "overlay removed");
            }
            blocker = null;
            handle = null;
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        removeOverlay();
        LockTileService.requestUpdate(this);
        super.onDestroy();
    }

    private static class BlockerFrameLayout extends FrameLayout {
        BlockerFrameLayout(Context context) {
            super(context);
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }
    }

    private static class SwipeHandleView extends LinearLayout {
        SwipeHandleView(Context context) {
            super(context);
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
