package com.hb.gamespace;

import android.animation.ValueAnimator;
import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * In-game floating overlay: a small neon HB bubble that opens a curved tools panel.
 *
 * Runs as a foreground service (visible notification) only while a game session is active.
 * Session end is detected with Usage Access (optional). Without it the bubble stays until closed.
 * Overlays can be blocked by some games / ROMs; nothing here is guaranteed to show in every game.
 */
public class OverlayService extends Service {

    public static final String ACTION_START = "com.hb.gamespace.OVERLAY_START";
    public static final String ACTION_WATCH = "com.hb.gamespace.OVERLAY_WATCH";
    public static final String ACTION_TOGGLE = "com.hb.gamespace.OVERLAY_TOGGLE";
    public static final String ACTION_STOP = "com.hb.gamespace.OVERLAY_STOP";
    public static final String EXTRA_PKG = "pkg";

    private static final String CHANNEL = "hb_overlay";
    private static final int NOTIF_ID = 4201;
    private static final long POLL_MS = 3000L;
    private static final long LAUNCH_GRACE_MS = 20000L;
    private static final long AWAY_GRACE_MS = 30000L;

    public static volatile boolean running;

    // ------------------------------------------------------------------ static helpers

    public static boolean canDraw(Context c) {
        return Settings.canDrawOverlays(c);
    }

    public static boolean hasUsageAccess(Context c) {
        AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), c.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    public static boolean isEnabled(Context c) {
        return Prefs.get(c).getBoolean(Prefs.K_BUBBLE, true);
    }

    private static void send(Context c, String action, String pkg) {
        Intent i = new Intent(c, OverlayService.class).setAction(action);
        if (pkg != null) i.putExtra(EXTRA_PKG, pkg);
        c.startForegroundService(i);
    }

    /** Called every time HB GAME SPACE launches one of the user's games. */
    public static void onGameLaunched(Context c, String pkg) {
        if (!isEnabled(c)) return;
        if (!canDraw(c)) {
            Toast.makeText(c, "Floating bubble needs “Display over other apps”. Open Settings > Permissions management.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        send(c, ACTION_START, pkg);
    }

    public static void startManual(Context c) {
        if (canDraw(c)) send(c, ACTION_START, null);
    }

    public static void stop(Context c) {
        if (running) c.startService(new Intent(c, OverlayService.class).setAction(ACTION_STOP));
    }

    /** Re-starts watch mode when the app is opened (Android does not restart it by itself). */
    public static void ensureWatch(Context c) {
        if (running) return;
        if (Prefs.get(c).getBoolean(Prefs.K_WATCH, false) && isEnabled(c) && canDraw(c) && hasUsageAccess(c)) {
            send(c, ACTION_WATCH, null);
        }
    }

    // ------------------------------------------------------------------ state

    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private NotificationManager nm;
    private AudioManager audio;
    private Context themed;
    private int touchSlop;
    private int sw, sh;
    private boolean screenOn = true;

    // session
    private String sessionPkg;
    private boolean sessionActive;
    private long sessionStart;
    private boolean gameSeen;
    private long awaySince;
    private boolean userHidden, tempHidden, watching;
    private String suppressedPkg;
    private String fgPkg = "";
    private long lastQuery;

    // bubble
    private FrameLayout bubbleRoot;
    private WindowManager.LayoutParams bubbleLp;
    private int bubbleSize;

    // panel
    private FrameLayout panelRoot;
    private FrameLayout scrimView;
    private FrameLayout contentHolder;
    private Runnable pageTick;
    private HexTileView dndTile;
    private boolean panelRight;
    private int tileWidthPx;

    // extras
    private View lockView;
    private long reminderAt;

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            poll();
            schedulePoll(POLL_MS);
        }
    };

    private final Runnable pageRunnable = new Runnable() {
        @Override
        public void run() {
            if (panelRoot == null) return;
            if (pageTick != null) pageTick.run();
            handler.postDelayed(this, 1000L);
        }
    };

    private final Runnable dimRunnable = new Runnable() {
        @Override
        public void run() {
            if (bubbleRoot != null && panelRoot == null) {
                bubbleRoot.animate().alpha(0.5f).setDuration(400L).start();
            }
        }
    };

    private final Runnable reminderRunnable = new Runnable() {
        @Override
        public void run() {
            reminderAt = 0L;
            Toast.makeText(OverlayService.this, "⏱ Game timer finished. Take a break!", Toast.LENGTH_LONG).show();
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 300, 150, 300}, -1));
        }
    };

    private final Runnable unlockRunnable = new Runnable() {
        @Override
        public void run() {
            removeLock();
            applyVisibility();
            toast("Screen unlocked");
        }
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                screenOn = false;
                handler.removeCallbacks(pollRunnable);
                closePanel(false);
            } else {
                screenOn = true;
                schedulePoll(500L);
            }
        }
    };

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        themed = new ContextThemeWrapper(this, R.style.AppTheme);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        NotificationChannel ch = new NotificationChannel(CHANNEL, "HB Game Space overlay",
                NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screenReceiver, f);
        running = true;
        lastQuery = System.currentTimeMillis() - 60000L;
        loadScreen();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        startForeground(NOTIF_ID, buildNotification());

        if (ACTION_STOP.equals(action)) {
            watching = false;
            if (sessionActive) endSession(true);
            else finishService();
            return START_NOT_STICKY;
        }
        if (ACTION_TOGGLE.equals(action)) {
            if (sessionActive) {
                userHidden = !userHidden;
                applyVisibility();
                updateNotification();
            }
        } else if (ACTION_START.equals(action)) {
            if (!canDraw(this)) {
                toast("Overlay permission is missing.");
            } else {
                String pkg = intent.getStringExtra(EXTRA_PKG);
                if (pkg == null && sessionActive) {
                    userHidden = false;
                    tempHidden = false;
                    applyVisibility();
                    updateNotification();
                } else {
                    beginSession(pkg);
                }
            }
        } else if (ACTION_WATCH.equals(action)) {
            if (hasUsageAccess(this)) {
                watching = true;
                updateNotification();
                schedulePoll(500L);
            } else {
                toast("Turn on Usage Access to auto-detect games.");
            }
        }
        if (!sessionActive && !watching) finishService();
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        loadScreen();
        closePanel(false);
        if (bubbleRoot != null) {
            positionBubbleFromPrefs();
            try {
                wm.updateViewLayout(bubbleRoot, bubbleLp);
            } catch (Exception ignored) {
                // view detached
            }
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        closePanel(false);
        removeLock();
        removeBubble();
        try {
            unregisterReceiver(screenReceiver);
        } catch (Exception ignored) {
            // not registered
        }
        running = false;
        super.onDestroy();
    }

    private void finishService() {
        stopForeground(true);
        stopSelf();
    }

    // ------------------------------------------------------------------ helpers

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int clamp(int v, int lo, int hi) {
        if (hi < lo) return lo;
        return Math.max(lo, Math.min(hi, v));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void post(final String msg) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                toast(msg);
            }
        });
    }

    private void loadScreen() {
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        sw = dm.widthPixels;
        sh = dm.heightPixels;
    }

    private void safeRemove(View v) {
        if (v == null) return;
        try {
            wm.removeView(v);
        } catch (Exception ignored) {
            // already removed
        }
    }

    private WindowManager.LayoutParams overlayParams(int w, int h, int flags) {
        return new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags, PixelFormat.TRANSLUCENT);
    }

    // ------------------------------------------------------------------ notification

    private Notification buildNotification() {
        String text = sessionActive
                ? (sessionPkg != null ? "Playing " + GameStore.label(this, sessionPkg) : "Manual session")
                : "Watching for your games";
        Intent open = new Intent(this, HomeActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_hb)
                .setContentTitle("HB GAME SPACE")
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .setShowWhen(false)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        if (sessionActive) {
            PendingIntent toggle = PendingIntent.getService(this, 1,
                    new Intent(this, OverlayService.class).setAction(ACTION_TOGGLE),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            b.addAction(R.drawable.ic_stat_hb, userHidden ? "Show bubble" : "Hide bubble", toggle);
        }
        PendingIntent stop = PendingIntent.getService(this, 2,
                new Intent(this, OverlayService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        b.addAction(R.drawable.ic_stat_hb, "Stop", stop);
        return b.build();
    }

    private void updateNotification() {
        nm.notify(NOTIF_ID, buildNotification());
    }

    // ------------------------------------------------------------------ session + detection

    private void beginSession(String pkg) {
        closePanel(false);
        GameProfiles.restore(this);
        if (pkg != null) GameProfiles.apply(this, pkg);
        sessionPkg = pkg;
        sessionActive = true;
        sessionStart = System.currentTimeMillis();
        gameSeen = pkg != null && pkg.equals(fgPkg);
        if (pkg != null && !hasUsageAccess(this) && MacroAccessibilityService.instance == null) {
            toast("Allow Usage Access so the bubble hides when you leave the game.");
        }
        awaySince = 0L;
        userHidden = false;
        tempHidden = false;
        loadScreen();
        applyVisibility();
        updateNotification();
        schedulePoll(POLL_MS);
    }

    private void endSession(boolean byUser) {
        closePanel(false);
        removeLock();
        removeBubble();
        handler.removeCallbacks(reminderRunnable);
        reminderAt = 0L;
        if (Prefs.get(this).getBoolean(Prefs.K_RES_CHANGED, false)) {
            ShizukuHelper.resetResolutionAsync(this);
        }
        GameProfiles.restore(this);
        String ended = sessionPkg;
        sessionActive = false;
        sessionPkg = null;
        tempHidden = false;
        userHidden = false;
        if (watching) {
            if (byUser) suppressedPkg = ended;
            updateNotification();
            schedulePoll(POLL_MS);
        } else {
            handler.removeCallbacks(pollRunnable);
            finishService();
        }
    }

    private boolean needsPolling() {
        return watching || (sessionActive && sessionPkg != null
                && (hasUsageAccess(this) || MacroAccessibilityService.instance != null));
    }

    private void schedulePoll(long delay) {
        handler.removeCallbacks(pollRunnable);
        if (screenOn && needsPolling()) handler.postDelayed(pollRunnable, delay);
    }

    private void refreshForeground() {
        if (!hasUsageAccess(this)) {
            MacroAccessibilityService svc = MacroAccessibilityService.instance;
            if (svc != null) {
                String f = svc.getForegroundPkg();
                if (f != null && f.length() > 0) fgPkg = f;
            }
            return;
        }
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        long end = System.currentTimeMillis();
        try {
            UsageEvents ue = usm.queryEvents(lastQuery, end);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ue.hasNextEvent()) {
                ue.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND && e.getPackageName() != null) {
                    fgPkg = e.getPackageName();
                }
            }
        } catch (Exception ignored) {
            // usage access revoked
        }
        lastQuery = end - 2000L;
    }

    private void poll() {
        if (!hasUsageAccess(this) && MacroAccessibilityService.instance == null) {
            if (watching) {
                watching = false;
                Prefs.get(this).edit().putBoolean(Prefs.K_WATCH, false).apply();
                toast("Usage Access was turned off, auto-detect stopped.");
                if (!sessionActive) finishService();
            }
            return;
        }
        refreshForeground();
        long now = System.currentTimeMillis();
        if (sessionActive && sessionPkg != null) {
            if (sessionPkg.equals(fgPkg)) {
                gameSeen = true;
                awaySince = 0L;
                if (tempHidden) {
                    tempHidden = false;
                    applyVisibility();
                }
            } else {
                if (awaySince == 0L) awaySince = now;
                boolean neutral = fgPkg.length() == 0 || fgPkg.equals("com.android.systemui");
                if (gameSeen && !neutral && !tempHidden) {
                    tempHidden = true;
                    applyVisibility();
                }
                if (now - awaySince > (gameSeen ? AWAY_GRACE_MS : LAUNCH_GRACE_MS)) endSession(false);
            }
        } else if (watching && !sessionActive && fgPkg.length() > 0) {
            if (!fgPkg.equals(suppressedPkg)) {
                suppressedPkg = null;
                if (GameStore.getGames(this).contains(fgPkg)) beginSession(fgPkg);
            }
        }
    }

    // ------------------------------------------------------------------ bubble

    private void applyVisibility() {
        boolean want = sessionActive && !userHidden && !tempHidden && lockView == null;
        if (want && bubbleRoot == null) addBubble();
        else if (!want && bubbleRoot != null) removeBubble();
    }

    private void positionBubbleFromPrefs() {
        boolean right = Prefs.get(this).getBoolean(Prefs.K_BUBBLE_RIGHT, true);
        float fy = Prefs.get(this).getFloat(Prefs.K_BUBBLE_Y, 0.35f);
        bubbleLp.x = right ? sw - bubbleSize : 0;
        bubbleLp.y = clamp(Math.round(fy * sh), 0, sh - bubbleSize);
    }

    private void addBubble() {
        if (bubbleRoot != null || !canDraw(this)) return;
        loadScreen();
        bubbleSize = dp(52);
        BubbleView bv = new BubbleView(themed);
        bubbleRoot = new FrameLayout(this);
        bubbleRoot.addView(bv, new FrameLayout.LayoutParams(bubbleSize, bubbleSize));
        bubbleLp = overlayParams(bubbleSize, bubbleSize,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        bubbleLp.gravity = Gravity.TOP | Gravity.START;
        positionBubbleFromPrefs();
        bubbleRoot.setOnTouchListener(dragListener);
        try {
            wm.addView(bubbleRoot, bubbleLp);
        } catch (Exception e) {
            bubbleRoot = null;
            toast("Android blocked the overlay on this device.");
            return;
        }
        bv.setScaleX(0.3f);
        bv.setScaleY(0.3f);
        bv.animate().scaleX(1f).scaleY(1f).setDuration(350L).setInterpolator(new OvershootInterpolator(1.6f)).start();
        bubbleRoot.setAlpha(0.85f);
        handler.removeCallbacks(dimRunnable);
        handler.postDelayed(dimRunnable, 3000L);
    }

    private void removeBubble() {
        closePanel(false);
        handler.removeCallbacks(dimRunnable);
        if (bubbleRoot != null) {
            safeRemove(bubbleRoot);
            bubbleRoot = null;
        }
    }

    private final View.OnTouchListener dragListener = new View.OnTouchListener() {
        private float sx, sy;
        private int ox, oy;
        private boolean moved;

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            if (bubbleRoot == null) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    sx = e.getRawX();
                    sy = e.getRawY();
                    ox = bubbleLp.x;
                    oy = bubbleLp.y;
                    moved = false;
                    handler.removeCallbacks(dimRunnable);
                    bubbleRoot.animate().cancel();
                    bubbleRoot.setAlpha(1f);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - sx;
                    float dy = e.getRawY() - sy;
                    if (!moved && Math.hypot(dx, dy) > Math.max(touchSlop * 2, dp(12))) moved = true;
                    if (moved) {
                        bubbleLp.x = clamp(ox + Math.round(dx), 0, sw - bubbleSize);
                        bubbleLp.y = clamp(oy + Math.round(dy), 0, sh - bubbleSize);
                        try {
                            wm.updateViewLayout(bubbleRoot, bubbleLp);
                        } catch (Exception ignored) {
                            // detached
                        }
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (!moved) togglePanel();
                    else snapToEdge();
                    handler.postDelayed(dimRunnable, 3000L);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (moved) snapToEdge();
                    handler.postDelayed(dimRunnable, 3000L);
                    return true;
                default:
                    return false;
            }
        }
    };

    private void snapToEdge() {
        final boolean right = bubbleLp.x + bubbleSize / 2 > sw / 2;
        int target = right ? sw - bubbleSize : 0;
        Prefs.get(this).edit().putBoolean(Prefs.K_BUBBLE_RIGHT, right)
                .putFloat(Prefs.K_BUBBLE_Y, bubbleLp.y / (float) sh).apply();
        ValueAnimator va = ValueAnimator.ofInt(bubbleLp.x, target);
        va.setDuration(200L);
        va.setInterpolator(new DecelerateInterpolator());
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                if (bubbleRoot == null) return;
                bubbleLp.x = (Integer) a.getAnimatedValue();
                try {
                    wm.updateViewLayout(bubbleRoot, bubbleLp);
                } catch (Exception ignored) {
                    // detached
                }
            }
        });
        va.start();
    }

    // ------------------------------------------------------------------ panel

    private void togglePanel() {
        if (panelRoot != null) closePanel(true);
        else openPanel();
    }

    private void openPanel() {
        try {
            openPanelInner();
        } catch (Exception e) {
            closePanel(false);
            toast("Panel error: " + e);
        }
    }

    private void openPanelInner() {
        if (panelRoot != null || bubbleRoot == null) return;
        loadScreen();
        panelRight = bubbleLp.x + bubbleSize / 2 > sw / 2;
        boolean land = sw > sh;
        final int pw = land ? Math.min((int) (sw * 0.5f), dp(440)) : Math.min((int) (sw * 0.94f), dp(400));
        int cw = (int) (pw * 0.64f);
        tileWidthPx = Math.min(dp(100), (cw - dp(14)) / 2);

        panelRoot = new FrameLayout(themed);
        ArcPanelView arc = new ArcPanelView(themed);
        if (panelRight) arc.setScaleX(-1f);
        panelRoot.addView(arc, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        contentHolder = new FrameLayout(themed);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(cw, FrameLayout.LayoutParams.MATCH_PARENT);
        clp.gravity = panelRight ? Gravity.END : Gravity.START;
        if (panelRight) clp.rightMargin = dp(16);
        else clp.leftMargin = dp(16);
        clp.topMargin = dp(20);
        clp.bottomMargin = dp(20);
        panelRoot.addView(contentHolder, clp);

        panelRoot.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_OUTSIDE) closePanel(true);
                return false;
            }
        });

        WindowManager.LayoutParams lp = overlayParams(pw, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        lp.gravity = Gravity.TOP | (panelRight ? Gravity.END : Gravity.START);
        scrimView = new FrameLayout(themed);
        scrimView.setBackgroundColor(0x55000000);
        scrimView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePanel(true);
            }
        });
        try {
            wm.addView(scrimView, overlayParams(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN));
            scrimView.setAlpha(0f);
            scrimView.animate().alpha(1f).setDuration(250L).start();
        } catch (Exception e) {
            scrimView = null;
        }
        try {
            wm.addView(panelRoot, lp);
        } catch (Exception e) {
            panelRoot = null;
            if (scrimView != null) {
                safeRemove(scrimView);
                scrimView = null;
            }
            toast("Could not open the panel.");
            return;
        }
        showGrid();
        panelRoot.setTranslationX(panelRight ? pw : -pw);
        panelRoot.setAlpha(0f);
        panelRoot.animate().translationX(0f).alpha(1f).setDuration(320L)
                .setInterpolator(new DecelerateInterpolator(1.7f)).start();
        handler.removeCallbacks(pageRunnable);
        handler.postDelayed(pageRunnable, 1000L);
        if (bubbleRoot != null) bubbleRoot.setAlpha(1f);
    }

    private void closePanel(boolean animate) {
        handler.removeCallbacks(pageRunnable);
        pageTick = null;
        final FrameLayout sc = scrimView;
        scrimView = null;
        if (sc != null) {
            if (animate) {
                sc.animate().alpha(0f).setDuration(200L).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        safeRemove(sc);
                    }
                }).start();
            } else {
                safeRemove(sc);
            }
        }
        final FrameLayout p = panelRoot;
        panelRoot = null;
        contentHolder = null;
        dndTile = null;
        if (p == null) return;
        if (!animate) {
            safeRemove(p);
            return;
        }
        float out = panelRight ? p.getWidth() : -p.getWidth();
        p.animate().translationX(out).alpha(0f).setDuration(240L)
                .setInterpolator(new DecelerateInterpolator()).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        safeRemove(p);
                    }
                }).start();
        handler.postDelayed(dimRunnable, 2500L);
    }

    // ---- small UI factories

    private TextView label(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(themed);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private Button actionBtn(String s, View.OnClickListener l) {
        Button b = new Button(themed);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(13f);
        b.setTextColor(Skin.TEXT);
        b.setBackgroundResource(R.drawable.bg_button_outline);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(10), dp(9), dp(10), dp(9));
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout col() {
        LinearLayout l = new LinearLayout(themed);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void addTo(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        parent.addView(v, lp);
    }

    private abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        abstract void onUser(int p);

        @Override
        public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
            if (fromUser) onUser(p);
        }

        @Override
        public void onStartTrackingTouch(SeekBar s) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar s) {
        }
    }

    private void startActivityNew(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception e) {
            toast("Could not open that screen.");
        }
        closePanel(true);
    }

    // ---- grid page

    private void showGrid() {
        if (contentHolder == null) return;
        pageTick = null;
        LinearLayout page = col();

        LinearLayout head = new LinearLayout(themed);
        head.setGravity(Gravity.CENTER_VERTICAL);
        IconButton home = new IconButton(themed, Icons.HOME);
        home.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivityNew(new Intent(OverlayService.this, HomeActivity.class));
            }
        });
        IconButton gear = new IconButton(themed, Icons.GEAR);
        gear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivityNew(new Intent(OverlayService.this, PermissionsActivity.class));
            }
        });
        IconButton close = new IconButton(themed, Icons.CLOSE);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                endSession(true);
                toast("Overlay closed");
            }
        });
        int b = dp(40);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(b, b);
        bp.rightMargin = dp(10);
        head.addView(home, bp);
        head.addView(gear, bp);
        head.addView(close, new LinearLayout.LayoutParams(b, b));
        page.addView(head, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(themed);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        GridLayout grid = new GridLayout(themed);
        grid.setColumnCount(2);

        addTile(grid, "Game timer", Icons.TIMER, false, new Runnable() {
            @Override
            public void run() {
                showTimerPage();
            }
        });
        addTile(grid, "Screen lock", Icons.LOCK, false, new Runnable() {
            @Override
            public void run() {
                startLock();
            }
        });
        dndTile = addTile(grid, "Do not disturb", Icons.DND, isDndOn(), new Runnable() {
            @Override
            public void run() {
                toggleDnd();
            }
        });
        addTile(grid, "Device monitor", Icons.MONITOR, false, new Runnable() {
            @Override
            public void run() {
                showMonitorPage();
            }
        });
        addTile(grid, "Volume", Icons.VOLUME, false, new Runnable() {
            @Override
            public void run() {
                showVolumePage();
            }
        });
        addTile(grid, "Brightness", Icons.SUN, false, new Runnable() {
            @Override
            public void run() {
                showBrightnessPage();
            }
        });
        HexTileView res = addTile(grid, "Resolution", Icons.SCREEN, false, new Runnable() {
            @Override
            public void run() {
                showResolutionPage();
            }
        });
        res.setDimmed(!ShizukuHelper.isReady());
        addTile(grid, "Quick settings", Icons.TUNE, false, new Runnable() {
            @Override
            public void run() {
                showQuickPage();
            }
        });
        addTile(grid, "Macros", Icons.MACRO, false, new Runnable() {
            @Override
            public void run() {
                showMacroPage();
            }
        });
        addTile(grid, "Hide bubble", Icons.EYE_OFF, false, new Runnable() {
            @Override
            public void run() {
                userHidden = true;
                applyVisibility();
                updateNotification();
                toast("Bubble hidden. Use the notification to show it again.");
            }
        });
        sv.addView(grid);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        sp.topMargin = dp(12);
        page.addView(sv, sp);

        contentHolder.removeAllViews();
        contentHolder.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private HexTileView addTile(GridLayout grid, String label, int icon, boolean active, final Runnable action) {
        HexTileView t = new HexTileView(themed);
        t.setTileWidth(tileWidthPx);
        t.setLabel(label);
        t.setIcon(icon);
        t.setActive(active);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.setMargins(dp(2), dp(2), dp(2), dp(8));
        grid.addView(t, lp);
        return t;
    }

    private void showPage(String title, View body, Runnable tick) {
        if (contentHolder == null) return;
        pageTick = tick;
        LinearLayout page = col();
        LinearLayout head = new LinearLayout(themed);
        head.setGravity(Gravity.CENTER_VERTICAL);
        IconButton back = new IconButton(themed, Icons.BACK);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGrid();
            }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView t = label(title, 17f, Skin.TEXT, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.leftMargin = dp(12);
        head.addView(t, tp);
        page.addView(head, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        ScrollView sv = new ScrollView(themed);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.addView(body);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        sp.topMargin = dp(14);
        page.addView(sv, sp);
        contentHolder.removeAllViews();
        contentHolder.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        if (tick != null) tick.run();
    }

    // ---- DND

    private boolean isDndOn() {
        int f = nm.getCurrentInterruptionFilter();
        return f != NotificationManager.INTERRUPTION_FILTER_ALL
                && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
    }

    private void toggleDnd() {
        if (!nm.isNotificationPolicyAccessGranted()) {
            startActivityNew(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            return;
        }
        boolean on = isDndOn();
        try {
            nm.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_ALL
                    : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        } catch (SecurityException e) {
            toast("Android refused the change.");
            return;
        }
        if (dndTile != null) dndTile.setActive(!on);
    }

    // ---- timer page

    private String fmtClock(long ms) {
        long s = Math.max(0L, ms / 1000L);
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }

    private void showTimerPage() {
        LinearLayout body = col();
        final TextView session = label("", 22f, Skin.TEXT, true);
        final TextView remind = label("", 13f, Skin.TEXT_MUTED, false);
        addTo(body, label("Time in this session", 12f, Skin.TEXT_MUTED, false), 0);
        addTo(body, session, 2);
        addTo(body, remind, 6);
        addTo(body, label("Remind me in", 12f, Skin.TEXT_MUTED, false), 14);
        LinearLayout row = new LinearLayout(themed);
        int[] mins = {15, 30, 45, 60};
        for (int i = 0; i < mins.length; i++) {
            final int m = mins[i];
            Button b = actionBtn(m + "m", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    handler.removeCallbacks(reminderRunnable);
                    reminderAt = System.currentTimeMillis() + m * 60000L;
                    handler.postDelayed(reminderRunnable, m * 60000L);
                    toast("Reminder set for " + m + " min");
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = dp(4);
            row.addView(b, lp);
        }
        addTo(body, row, 6);
        addTo(body, actionBtn("Cancel reminder", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handler.removeCallbacks(reminderRunnable);
                reminderAt = 0L;
                toast("Reminder cancelled");
            }
        }), 10);
        Runnable tick = new Runnable() {
            @Override
            public void run() {
                session.setText(fmtClock(System.currentTimeMillis() - sessionStart));
                remind.setText(reminderAt > 0L ? "Reminder in " + fmtClock(reminderAt - System.currentTimeMillis())
                        : "No reminder set");
            }
        };
        showPage("Game timer", body, tick);
    }

    // ---- monitor page

    private void showMonitorPage() {
        LinearLayout body = col();
        final TextView tb = label("", 13f, Skin.TEXT, false);
        final TextView tr = label("", 13f, Skin.TEXT, false);
        final TextView ts = label("", 13f, Skin.TEXT, false);
        final ProgressBar pb = new ProgressBar(themed, null, android.R.attr.progressBarStyleHorizontal);
        addTo(body, tb, 0);
        addTo(body, tr, 8);
        addTo(body, pb, 4);
        addTo(body, ts, 8);
        addTo(body, label("FPS needs system-level access, so it is not shown here.", 11f, Skin.TEXT_MUTED, false), 12);
        Runnable tick = new Runnable() {
            @Override
            public void run() {
                tb.setText(SystemStats.batteryLine(SystemStats.battery(OverlayService.this)));
                long[] r = SystemStats.ram(OverlayService.this);
                tr.setText(SystemStats.ramLine(r));
                pb.setProgress(SystemStats.ramUsedPercent(r));
                long[] st = SystemStats.storage();
                ts.setText("Storage: " + SystemStats.fmt(st[0] - st[1]) + " used, " + SystemStats.fmt(st[1]) + " free");
            }
        };
        showPage("Device monitor", body, tick);
    }

    // ---- volume / brightness

    private void showVolumePage() {
        LinearLayout body = col();
        addTo(body, label("Media volume", 13f, Skin.TEXT, true), 0);
        SeekBar sm = new SeekBar(themed);
        sm.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        sm.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
        sm.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            void onUser(int p) {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0);
            }
        });
        addTo(body, sm, 6);
        addTo(body, label("Ring volume", 13f, Skin.TEXT, true), 14);
        SeekBar sr = new SeekBar(themed);
        sr.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_RING));
        sr.setProgress(audio.getStreamVolume(AudioManager.STREAM_RING));
        sr.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            void onUser(int p) {
                try {
                    audio.setStreamVolume(AudioManager.STREAM_RING, p, 0);
                } catch (SecurityException e) {
                    toast("Turn off Do Not Disturb to change ring volume.");
                }
            }
        });
        addTo(body, sr, 6);
        showPage("Volume", body, null);
    }

    private void showBrightnessPage() {
        LinearLayout body = col();
        if (Settings.System.canWrite(this)) {
            addTo(body, label("Screen brightness", 13f, Skin.TEXT, true), 0);
            SeekBar sb = new SeekBar(themed);
            sb.setMax(245);
            try {
                sb.setProgress(Math.max(0, Settings.System.getInt(getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS, 128) - 10));
            } catch (Exception ignored) {
                sb.setProgress(100);
            }
            sb.setOnSeekBarChangeListener(new SimpleSeek() {
                @Override
                void onUser(int p) {
                    try {
                        Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                        Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, p + 10);
                    } catch (Exception ignored) {
                        // some ROMs block this
                    }
                }
            });
            addTo(body, sb, 6);
        } else {
            addTo(body, label("Brightness control needs the “Modify system settings” permission.", 13f, Skin.TEXT, false), 0);
            addTo(body, actionBtn("Allow brightness control", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivityNew(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:" + getPackageName())));
                }
            }), 10);
        }
        showPage("Brightness", body, null);
    }

    // ---- resolution (Shizuku)

    private void showResolutionPage() {
        LinearLayout body = col();
        if (!ShizukuHelper.isReady()) {
            addTo(body, label("Display size control needs Shizuku activation (Settings > Shizuku activation).",
                    13f, Skin.TEXT, false), 0);
            addTo(body, actionBtn("Open Shizuku activation", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivityNew(new Intent(OverlayService.this, ShizukuActivity.class));
                }
            }), 10);
        } else {
            addTo(body, label("A lower display size can raise FPS and save battery. It is reset automatically "
                    + "when this game session ends.", 12f, Skin.TEXT_MUTED, false), 0);
            int[] pct = {85, 75, 60, 100};
            for (int i = 0; i < pct.length; i++) {
                final int p = pct[i];
                addTo(body, actionBtn(p == 100 ? "Reset to normal" : p + "% size", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        applyResolution(p);
                    }
                }), 8);
            }
        }
        showPage("Resolution", body, null);
    }

    private void applyResolution(final int percent) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (percent >= 100) {
                        ShizukuHelper.exec("wm size reset");
                        Prefs.get(getApplicationContext()).edit().putBoolean(Prefs.K_RES_CHANGED, false).apply();
                        post("Display size reset");
                        return;
                    }
                    ShizukuHelper.Result r = ShizukuHelper.exec("wm size");
                    Matcher m = Pattern.compile("Physical size: (\\d+)x(\\d+)").matcher(r.out);
                    if (!m.find()) {
                        post("Could not read the display size");
                        return;
                    }
                    int w = Integer.parseInt(m.group(1));
                    int h = Integer.parseInt(m.group(2));
                    int nw = ((w * percent / 100) / 2) * 2;
                    int nh = ((h * percent / 100) / 2) * 2;
                    ShizukuHelper.Result a = ShizukuHelper.exec("wm size " + nw + "x" + nh);
                    if (a.code == 0) {
                        Prefs.get(getApplicationContext()).edit().putBoolean(Prefs.K_RES_CHANGED, true).apply();
                        post("Display size set to " + nw + "x" + nh);
                    } else {
                        post("Failed: " + a.err.trim());
                    }
                } catch (Exception e) {
                    post("Shizuku error: " + e.getMessage());
                }
            }
        }).start();
    }

    // ---- quick settings

    private void quickBtn(LinearLayout body, String name, final String action) {
        addTo(body, actionBtn(name, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivityNew(new Intent(action));
            }
        }), 8);
    }

    private void showQuickPage() {
        LinearLayout body = col();
        addTo(body, label("These open the system screen on top of your game.", 12f, Skin.TEXT_MUTED, false), 0);
        quickBtn(body, "Wi-Fi", Settings.ACTION_WIFI_SETTINGS);
        quickBtn(body, "Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS);
        quickBtn(body, "Display", Settings.ACTION_DISPLAY_SETTINGS);
        quickBtn(body, "Sound", Settings.ACTION_SOUND_SETTINGS);
        quickBtn(body, "Battery saver", Settings.ACTION_BATTERY_SAVER_SETTINGS);
        showPage("Quick settings", body, null);
    }

    // ---- macros

    private void showMacroPage() {
        LinearLayout body = col();
        int n = 0;
        List<Macro> all = MacroStore.load(this);
        for (int i = 0; i < all.size(); i++) {
            final Macro m = all.get(i);
            if (sessionPkg == null || !sessionPkg.equals(m.pkg) || !m.enabled || m.steps.isEmpty()) continue;
            addTo(body, actionBtn("▶  " + m.name + "  (×" + m.loops + ")", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    runMacro(m);
                }
            }), n == 0 ? 0 : 8);
            n++;
        }
        TextView hint = label(n > 0 ? "Runs only inside this game. A STOP button stays on screen."
                : (sessionPkg == null ? "Macros are tied to a game; start a game session first."
                : "No enabled macro for this game. Create one in Macro Center."), 12f, Skin.TEXT_MUTED, false);
        addTo(body, hint, n > 0 ? 12 : 0);
        showPage("Macros", body, null);
    }

    private void runMacro(Macro m) {
        if (!Prefs.get(this).getBoolean(Prefs.K_MACRO_ACK, false)) {
            toast("Open Macro Center and tick the confirmation first.");
            return;
        }
        MacroAccessibilityService s = MacroAccessibilityService.instance;
        if (s == null) {
            toast("Enable the macro accessibility service first.");
            return;
        }
        closePanel(true);
        if (!s.play(m)) toast("A macro is already running or recording.");
        else toast("Macro starts in " + m.startDelaySec + "s");
    }

    // ------------------------------------------------------------------ screen lock

    private void startLock() {
        closePanel(true);
        if (lockView != null) return;
        FrameLayout f = new FrameLayout(themed);
        f.setBackgroundColor(0x22000000);
        f.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                return true;
            }
        });
        TextView hint = label("🔒 Screen locked. Press and hold the lock to unlock.", 13f, Skin.TEXT, false);
        hint.setBackgroundResource(R.drawable.bg_banner);
        hint.setPadding(dp(12), dp(8), dp(12), dp(8));
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hp.topMargin = dp(36);
        f.addView(hint, hp);

        IconButton lockBtn = new IconButton(themed, Icons.LOCK);
        lockBtn.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) handler.postDelayed(unlockRunnable, 1200L);
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    handler.removeCallbacks(unlockRunnable);
                }
                return true;
            }
        });
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(64), dp(64),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bp.bottomMargin = dp(40);
        f.addView(lockBtn, bp);

        lockView = f;
        try {
            wm.addView(f, overlayParams(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS));
        } catch (Exception e) {
            lockView = null;
            toast("Could not lock the screen.");
            return;
        }
        applyVisibility();
    }

    private void removeLock() {
        handler.removeCallbacks(unlockRunnable);
        if (lockView != null) {
            safeRemove(lockView);
            lockView = null;
        }
    }
}
