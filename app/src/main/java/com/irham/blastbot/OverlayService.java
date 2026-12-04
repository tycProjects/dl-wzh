package com.irham.blastbot;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class OverlayService extends Service {
    private WindowManager windowManager;
    private TextView bubble;
    private LinearLayout panel;
    private TextView statusText;
    private TextView speedText;
    private TextView progressPill;
    private Button modeButton;
    private Button confirmButton;
    private OverlayHighlightView highlightView;
    private WindowManager.LayoutParams bubbleParams;
    private WindowManager.LayoutParams panelParams;
    private WindowManager.LayoutParams highlightParams;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean menuVisible = false;
    private boolean bubbleAttached = false;
    private boolean panelAttached = false;
    private boolean highlightAttached = false;
    private boolean progressAttached = false;
    private int speedMs = 1000;
    private String mode = SettingsStore.MODE_AUTO;

    private final Runnable updater = new Runnable() {
        @Override public void run() {
            if (statusText != null) statusText.setText(BotController.status);
            if (progressPill != null) {
                String progress = BotController.status == null ? "BlastBot siap." : BotController.status;
                progressPill.setText("●  " + progress);
                progressPill.setVisibility(View.VISIBLE);
            }
            if (speedText != null) speedText.setText("Kecepatan: " + BotController.speedMs + " ms/langkah");
            if (confirmButton != null) {
                confirmButton.setEnabled(BotController.running && BotController.recommendationMode
                        && BotController.latestPlan != null && BotController.latestPlan.hasMove()
                        && !BotController.gestureInFlight);
                confirmButton.setAlpha(confirmButton.isEnabled() ? 1f : 0.45f);
            }
            if (highlightView != null) {
                highlightView.setVisibility(BotController.recommendationMode ? View.VISIBLE : View.INVISIBLE);
                highlightView.invalidate();
            }
            handler.postDelayed(this, 250);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            BotController.captureReady = false;
            BotController.status = "Izin overlay belum aktif. Kembali ke BlastBot untuk mengaktifkannya.";
            stopService(new Intent(this, ScreenCaptureService.class));
            stopSelf();
            return;
        }
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (windowManager == null) {
            BotController.stop("WindowManager Android tidak tersedia. Overlay tidak dapat dibuat.");
            stopService(new Intent(this, ScreenCaptureService.class));
            stopSelf();
            return;
        }
        mode = SettingsStore.getMode(this);
        speedMs = SettingsStore.getSpeedMs(this);
        BotController.configure(mode, speedMs);
        createHighlightWindow();
        createBubble();
        createPanel();
        createProgressPill();
        if (!highlightAttached || !bubbleAttached || !panelAttached) {
            BotController.stop("Overlay gagal ditampilkan. Periksa izin tampil di atas aplikasi lain.");
            stopService(new Intent(this, ScreenCaptureService.class));
            stopSelf();
            return;
        }
        handler.post(updater);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    private void createHighlightWindow() {
        highlightView = new OverlayHighlightView(this);
        highlightView.setVisibility(BotController.recommendationMode ? View.VISIBLE : View.INVISIBLE);
        highlightParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        highlightParams.gravity = Gravity.TOP | Gravity.START;
        // This full-screen window is non-touchable. Keep its SAW opacity below the
        // Android 12+ untrusted-touch threshold so touches can pass to the game.
        highlightParams.alpha = 0.50f;
        try {
            windowManager.addView(highlightView, highlightParams);
            highlightAttached = true;
        } catch (Exception error) {
            BotController.status = "Highlight gagal dibuat: " + safeMessage(error);
        }
    }

    private void createBubble() {
        bubble = new TextView(this);
        bubble.setText("BB");
        bubble.setTextColor(0xFFF2FFFC);
        bubble.setTextSize(16f);
        bubble.setGravity(Gravity.CENTER);
        bubble.setElevation(dp(10));
        GradientDrawable bubbleSurface = roundBackground(0xD91A6259, dp(30));
        bubbleSurface.setStroke(dp(1), 0xAA72FFD1);
        bubble.setBackground(bubbleSurface);
        bubbleParams = new WindowManager.LayoutParams(dp(56), dp(56), overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = Math.max(dp(4), getResources().getDisplayMetrics().widthPixels - dp(64));
        bubbleParams.y = dp(40);

        bubble.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved;
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startX = bubbleParams.x;
                        startY = bubbleParams.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) + Math.abs(dy) > dp(7)) moved = true;
                        if (moved) {
                            int maxX = Math.max(0, getResources().getDisplayMetrics().widthPixels - dp(56));
                            int maxY = Math.max(0, getResources().getDisplayMetrics().heightPixels - dp(56));
                            bubbleParams.x = Math.max(0, Math.min(maxX, startX + Math.round(dx)));
                            bubbleParams.y = Math.max(0, Math.min(maxY, startY + Math.round(dy)));
                            try { windowManager.updateViewLayout(bubble, bubbleParams); } catch (Exception ignored) { }
                            placePanel();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) togglePanel();
                        return true;
                }
                return true;
            }
        });
        try {
            windowManager.addView(bubble, bubbleParams);
            bubbleAttached = true;
        } catch (Exception error) {
            BotController.status = "Bubble gagal dibuat: " + safeMessage(error);
        }
    }

    private void createPanel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        panel.setElevation(dp(16));
        GradientDrawable panelSurface = roundBackground(0xE80D1826, dp(18));
        panelSurface.setStroke(dp(1), 0x5572FFD1);
        panel.setBackground(panelSurface);

        TextView title = new TextView(this);
        title.setText("BlastBot  •  Game Booster");
        title.setTextColor(0xFFF4FAFF);
        title.setTextSize(15f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        panel.addView(title, matchWrap());

        statusText = new TextView(this);
        statusText.setTextColor(0xFFC9D8E5);
        statusText.setTextSize(12f);
        statusText.setPadding(0, dp(8), 0, dp(8));
        panel.addView(statusText, matchWrap());

        modeButton = makeButton("Mode: Otomatis Seret", 0xFF203649);
        modeButton.setOnClickListener(v -> toggleMode());
        panel.addView(modeButton, matchWrap());

        LinearLayout speedRow = new LinearLayout(this);
        speedRow.setOrientation(LinearLayout.HORIZONTAL);
        Button slower = makeButton("−", 0xFF203649);
        Button faster = makeButton("+", 0xFF203649);
        speedText = new TextView(this);
        speedText.setTextColor(0xFFE4F1F8);
        speedText.setGravity(Gravity.CENTER);
        speedText.setTextSize(12f);
        speedRow.addView(slower, new LinearLayout.LayoutParams(dp(48), dp(42)));
        speedRow.addView(speedText, new LinearLayout.LayoutParams(0, dp(42), 1f));
        speedRow.addView(faster, new LinearLayout.LayoutParams(dp(48), dp(42)));
        panel.addView(speedRow, matchWrap());
        slower.setOnClickListener(v -> changeSpeed(-100));
        faster.setOnClickListener(v -> changeSpeed(100));

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        Button start = makeButton("Mulai", 0xFF167D69);
        Button stop = makeButton("Stop", 0xFF7D3444);
        actionRow.addView(start, new LinearLayout.LayoutParams(0, dp(44), 1f));
        actionRow.addView(stop, new LinearLayout.LayoutParams(0, dp(44), 1f));
        panel.addView(actionRow, matchWrap());
        start.setOnClickListener(v -> {
            if (!BotController.captureReady) {
                BotController.status = "Screen capture belum aktif. Kembali ke BlastBot dan mulai sesi capture terlebih dahulu.";
                return;
            }
            BotController.speedMs = speedMs;
            BotController.begin();
            // Keep the tray and board unobstructed while the scanner is working.
            if (menuVisible) togglePanel();
        });
        stop.setOnClickListener(v -> BotController.stop("Auto Play dihentikan."));

        confirmButton = makeButton("Konfirmasi langkah", 0xFF355B90);
        confirmButton.setOnClickListener(v -> {
            BotController.requestConfirmation();
            // Close the menu so capture resumes with an unobstructed game frame.
            if (menuVisible) togglePanel();
        });
        panel.addView(confirmButton, matchWrap());

        Button close = makeButton("Tutup menu", 0xFF26313F);
        close.setOnClickListener(v -> togglePanel());
        panel.addView(close, matchWrap());

        panelParams = new WindowManager.LayoutParams(dp(292), WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        panelParams.gravity = Gravity.TOP | Gravity.START;
        panelParams.x = dp(70);
        panelParams.y = dp(250);
        panel.setVisibility(View.GONE);
        try {
            windowManager.addView(panel, panelParams);
            panelAttached = true;
        } catch (Exception error) {
            BotController.status = "Menu overlay gagal dibuat: " + safeMessage(error);
        }
        updateModeLabel();
    }

    /** A persistent, non-touchable status chip remains visible while the menu is closed. */
    private void createProgressPill() {
        progressPill = new TextView(this);
        progressPill.setText("●  BlastBot siap. Tekan Mulai untuk memindai.");
        progressPill.setTextColor(0xFFF1F7FC);
        progressPill.setTextSize(11f);
        progressPill.setMaxLines(2);
        progressPill.setGravity(Gravity.CENTER_VERTICAL);
        progressPill.setPadding(dp(14), dp(9), dp(14), dp(9));
        progressPill.setBackground(roundBackground(0xE8172432, dp(14)));
        progressPill.setElevation(dp(12));
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int pillWidth = Math.max(dp(120), Math.min(dp(340), screenWidth - dp(24)));
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                pillWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        // The status chip is also non-touchable. With the full-screen highlight at
        // 0.50 alpha, this 0.50 alpha keeps combined obscuring opacity at 0.75 (<0.8).
        params.alpha = 0.50f;
        // Keep the chip below the tray area on typical portrait Block Blast layouts.
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        params.y = Math.min(dp(170), Math.max(dp(8), screenHeight / 5));
        try {
            windowManager.addView(progressPill, params);
            progressAttached = true;
        } catch (Exception error) {
            // The main controls must remain usable even if this optional status window is denied.
            progressAttached = false;
        }
    }

    private void toggleMode() {
        mode = SettingsStore.MODE_AUTO.equals(mode) ? SettingsStore.MODE_RECOMMEND : SettingsStore.MODE_AUTO;
        BotController.configure(mode, speedMs);
        SettingsStore.save(this, SettingsStore.isAutoResolution(this),
                SettingsStore.getReferenceWidth(this), SettingsStore.getReferenceHeight(this), mode, speedMs);
        updateModeLabel();
        if (highlightView != null) highlightView.invalidate();
    }

    private void updateModeLabel() {
        if (modeButton != null) {
            modeButton.setText(SettingsStore.MODE_AUTO.equals(mode)
                    ? "Mode: Otomatis Seret" : "Mode: Rekomendasi");
        }
    }

    private void changeSpeed(int amount) {
        speedMs = Math.max(300, Math.min(2500, speedMs + amount));
        BotController.speedMs = speedMs;
        SettingsStore.save(this, SettingsStore.isAutoResolution(this),
                SettingsStore.getReferenceWidth(this), SettingsStore.getReferenceHeight(this), mode, speedMs);
        if (speedText != null) speedText.setText("Kecepatan: " + speedMs + " ms/langkah");
    }

    private void togglePanel() {
        if (panel == null) return;
        menuVisible = !menuVisible;
        BotController.overlayMenuVisible = menuVisible;
        panel.setVisibility(menuVisible ? View.VISIBLE : View.GONE);
        if (menuVisible) {
            placePanel();
            panel.post(this::placePanel);
        }
    }

    private void placePanel() {
        if (panel == null || bubbleParams == null || panelParams == null) return;
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int panelWidth = Math.min(dp(292), Math.max(dp(220), screenWidth - dp(8)));
        panelParams.width = panelWidth;
        panelParams.x = bubbleParams.x + dp(62);
        if (panelParams.x + panelWidth > screenWidth) {
            panelParams.x = Math.max(dp(4), bubbleParams.x - panelWidth - dp(8));
        }
        panelParams.x = Math.max(dp(4), Math.min(panelParams.x, Math.max(dp(4), screenWidth - panelWidth - dp(4))));
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int panelHeight = panel.getHeight() > 0 ? panel.getHeight() : dp(470);
        int maxY = Math.max(dp(8), screenHeight - panelHeight - dp(8));
        panelParams.y = Math.max(dp(8), Math.min(bubbleParams.y, maxY));
        try { windowManager.updateViewLayout(panel, panelParams); } catch (Exception ignored) { }
    }

    private Button makeButton(String text, int color) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(text);
        button.setTextColor(0xFFF5FAFF);
        button.setTextSize(12f);
        button.setMinHeight(dp(40));
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setBackground(roundBackground(color, dp(10)));
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(6);
        button.setLayoutParams(params);
        return button;
    }

    private GradientDrawable roundBackground(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int overlayType() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private String safeMessage(Exception error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty()
                ? error.getClass().getSimpleName() : message;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        BotController.overlayMenuVisible = false;
        BotController.stop("Overlay BlastBot ditutup.");
        // Never leave a foreground screen-capture session running without its controls.
        stopService(new Intent(this, ScreenCaptureService.class));
        removeView(panel);
        removeView(bubble);
        removeView(highlightView);
        removeView(progressPill);
        super.onDestroy();
    }

    private void removeView(View view) {
        if (view != null && windowManager != null) {
            try { windowManager.removeView(view); } catch (Exception ignored) { }
        }
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
