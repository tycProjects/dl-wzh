package com.kozuo.shader;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

/**
 * KozuoShader OverlayService
 *
 * ══════════════════════════════════════════════════════════
 * THE BIG FIX — Why your phone was freezing:
 *
 * The old code used a single WindowManager view that consumed
 * all touch events. This service uses TWO separate windows:
 *
 *   1. filterView  — FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE
 *      Pure visual layer. NEVER intercepts any input.
 *      Passes every single touch through to the app below.
 *
 *   2. floatingBtn — Draggable button, its own tiny window.
 *      Only this tiny circle catches touches.
 *      Everything else on screen is 100% free.
 *
 * Result: shader ON = phone works normally.
 * ══════════════════════════════════════════════════════════
 */
public class OverlayService extends Service
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    private WindowManager   wm;
    private FilterView      filterView;
    private ImageView       floatingBtn;
    private View            panelView;

    private WindowManager.LayoutParams filterParams;
    private WindowManager.LayoutParams btnParams;

    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // Per-app profile polling
    private final Handler appPollHandler = new Handler(Looper.getMainLooper());
    private String lastForegroundApp = "";

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
        prefs.registerOnSharedPreferenceChangeListener(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        startForegroundWithNotification();
        addFilterLayer();
        addFloatingButton();
    }

    // ════════════════════════════════════════════════════════
    // 1. FILTER LAYER — visual only, zero touch interception
    // ════════════════════════════════════════════════════════
    private void addFilterLayer() {
        filterView = new FilterView(this);

        int overlayType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY;

        filterParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType,
                // ══════════════════════════════════════════
                // KEY FLAGS — this is the touch fix:
                // NOT_TOUCHABLE  → all touches pass through
                // NOT_FOCUSABLE  → keyboard unaffected
                // LAYOUT_IN_SCREEN → cover nav bar too
                // ══════════════════════════════════════════
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        filterParams.gravity = Gravity.TOP | Gravity.START;

        try {
            wm.addView(filterView, filterParams);
            filterView.startAnimations();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ════════════════════════════════════════════════════════
    // 2. FLOATING BUTTON — its own tiny window
    //    Only this 56dp circle intercepts touches
    // ════════════════════════════════════════════════════════
    private void addFloatingButton() {
        floatingBtn = new ImageView(this);
        floatingBtn.setImageResource(R.drawable.ic_shader_btn);
        floatingBtn.setAlpha(0.75f);

        int overlayType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        int btnPx = dpToPx(56);
        int savedX = prefs.getInt(Constants.KEY_BTN_X, dpToPx(20));
        int savedY = prefs.getInt(Constants.KEY_BTN_Y, dpToPx(200));

        btnParams = new WindowManager.LayoutParams(
                btnPx, btnPx,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        btnParams.gravity = Gravity.TOP | Gravity.START;
        btnParams.x = savedX;
        btnParams.y = savedY;

        setupFloatingButtonTouch();

        try {
            wm.addView(floatingBtn, btnParams);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void setupFloatingButtonTouch() {
        final long[] clickTime = {0};
        final int[] initX = {0};
        final int[] initY = {0};
        final int[] initTouchX = {0};
        final int[] initTouchY = {0};
        final boolean[] moved = {false};

        floatingBtn.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    clickTime[0] = System.currentTimeMillis();
                    initX[0]     = btnParams.x;
                    initY[0]     = btnParams.y;
                    initTouchX[0] = (int) event.getRawX();
                    initTouchY[0] = (int) event.getRawY();
                    moved[0]      = false;
                    break;

                case MotionEvent.ACTION_MOVE:
                    int dx = (int) event.getRawX() - initTouchX[0];
                    int dy = (int) event.getRawY() - initTouchY[0];
                    if (Math.abs(dx) > 5 || Math.abs(dy) > 5) {
                        moved[0] = true;
                        btnParams.x = initX[0] + dx;
                        btnParams.y = initY[0] + dy;
                        try { wm.updateViewLayout(floatingBtn, btnParams); }
                        catch (Exception ignored) {}
                    }
                    break;

                case MotionEvent.ACTION_UP:
                    // Save position
                    prefs.edit()
                            .putInt(Constants.KEY_BTN_X, btnParams.x)
                            .putInt(Constants.KEY_BTN_Y, btnParams.y)
                            .apply();

                    if (!moved[0]) {
                        long duration = System.currentTimeMillis() - clickTime[0];
                        if (duration > 600) {
                            // Long press → open presets
                            openMainActivity("presets");
                        } else {
                            // Single tap → open panel
                            openMainActivity("panel");
                        }
                    }
                    break;
            }
            return true;
        });
    }

    private void openMainActivity(String tab) {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        i.putExtra("tab", tab);
        startActivity(i);
    }

    // ════════════════════════════════════════════════════════
    // Per-app profile polling (every 2s)
    // ════════════════════════════════════════════════════════
    private final Runnable appPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (prefs.getBoolean(Constants.KEY_PER_APP_ON, false)) {
                // UsageStatsManager requires PACKAGE_USAGE_STATS permission
                // granted by the user in MainActivity settings
                String currentApp = AppProfileManager.getForegroundApp(OverlayService.this);
                if (currentApp != null && !currentApp.equals(lastForegroundApp)) {
                    lastForegroundApp = currentApp;
                    AppProfileManager.applyProfileForApp(OverlayService.this, currentApp, prefs);
                    if (filterView != null) filterView.markDirty();
                }
            }
            appPollHandler.postDelayed(this, 2000);
        }
    };

    // ════════════════════════════════════════════════════════
    // SharedPreferences listener — live-update filter
    // ════════════════════════════════════════════════════════
    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if (filterView != null) {
            filterView.markDirty();
        }
    }

    // ════════════════════════════════════════════════════════
    // Rotation / config change — re-fit the filter
    // ════════════════════════════════════════════════════════
    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        handler.postDelayed(() -> {
            if (filterView != null && filterView.isAttachedToWindow()) {
                try {
                    wm.updateViewLayout(filterView, filterParams);
                    filterView.markDirty();
                } catch (Exception ignored) {}
            }
        }, 100);
    }

    // ════════════════════════════════════════════════════════
    // Notification (required for foreground service on Android 8+)
    // ════════════════════════════════════════════════════════
    private void startForegroundWithNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    Constants.NOTIF_CHANNEL_ID,
                    "Kozuo Shader",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setShowBadge(false);
            channel.setSound(null, null);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }

        Intent stopIntent = new Intent(this, OverlayService.class);
        stopIntent.setAction("STOP");
        PendingIntent stopPi = PendingIntent.getService(this, 0, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent openPi = PendingIntent.getActivity(this, 1, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notif = new NotificationCompat.Builder(this, Constants.NOTIF_CHANNEL_ID)
                .setContentTitle("Kozuo Shader is ON")
                .setContentText("Tap to open • Long-press circle to preset")
                .setSmallIcon(R.drawable.ic_tile)
                .setOngoing(true)
                .setContentIntent(openPi)
                .addAction(0, "Turn Off", stopPi)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

        startForeground(Constants.NOTIF_ID, notif);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        appPollHandler.post(appPollRunnable);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        appPollHandler.removeCallbacks(appPollRunnable);

        if (filterView != null) {
            filterView.stopAnimations();
            try { wm.removeView(filterView); } catch (Exception ignored) {}
        }
        if (floatingBtn != null) {
            try { wm.removeView(floatingBtn); } catch (Exception ignored) {}
        }
        // Update tile state
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            ShaderTileService.requestListeningState(this,
                    new android.content.ComponentName(this, ShaderTileService.class));
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
