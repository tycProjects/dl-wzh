package com.hb.gamespace;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Optional macro engine.
 *
 * What it does:
 *  - RECORD: shows a translucent overlay so the user can place taps/swipes (numbered markers).
 *  - REPLAY: dispatches those taps/swipes, but ONLY while the macro's chosen game is in the foreground.
 *
 * What it does NOT do: it never reads screen content (canRetrieveWindowContent is off), never touches
 * other apps' data, and always shows a floating STOP button while a macro runs.
 */
public class MacroAccessibilityService extends AccessibilityService {

    public interface StatusListener {
        void onStatus(String text);
    }

    public static volatile MacroAccessibilityService instance;
    public static StatusListener statusListener;

    private static final int MAX_STEPS = 300;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private String foregroundPkg = "";

    // recording state
    private FrameLayout recOverlay;
    private String recMacroId;
    private List<Macro.Step> recSteps;
    private long recLastEnd;
    private float downX, downY;
    private long downTime;

    // replay state
    private boolean replaying;
    private Macro current;
    private int stepIndex;
    private int loopIndex;
    private View stopPanel;

    private final Runnable stepRunnable = new Runnable() {
        @Override
        public void run() {
            runStep();
        }
    };

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = e.getPackageName();
        if (p == null) return;
        String pkg = p.toString();
        // Status bar / volume panel popups should not count as "leaving the game".
        if (pkg.equals("com.android.systemui")) return;
        if (pkg.equals(getPackageName())) {
            // Our own overlay views are not Activities; only real HB GAME SPACE screens count.
            CharSequence cn = e.getClassName();
            if (cn == null || !cn.toString().endsWith("Activity")) return;
        }
        foregroundPkg = pkg;
    }

    @Override
    public void onInterrupt() {
        stopReplay("Interrupted by the system.");
    }

    @Override
    public boolean onUnbind(Intent intent) {
        cleanup();
        instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        cleanup();
        instance = null;
        super.onDestroy();
    }

    private void cleanup() {
        handler.removeCallbacksAndMessages(null);
        replaying = false;
        active.clear();
        oneShots.clear();
        touchInFlight = false;
        removeView(recOverlay);
        recOverlay = null;
        removeView(stopPanel);
        stopPanel = null;
    }

    /** Package of the app currently in front (used by the bubble to know when the game is left). */
    public String getForegroundPkg() {
        return foregroundPkg;
    }

    public static boolean isEnabledInSettings(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (s == null) return false;
        String full = c.getPackageName() + "/" + MacroAccessibilityService.class.getName();
        String shortName = c.getPackageName() + "/." + MacroAccessibilityService.class.getSimpleName();
        return s.contains(full) || s.contains(shortName);
    }

    // ------------------------------------------------------------------ helpers

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void status(String s) {
        StatusListener l = statusListener;
        if (l != null) l.onStatus(s);
    }

    private void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        status(s);
    }

    private void removeView(View v) {
        if (v == null || wm == null) return;
        try {
            wm.removeView(v);
        } catch (Exception ignored) {
            // already removed
        }
    }

    private WindowManager.LayoutParams overlayParams(int w, int h, int flags) {
        return new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                flags, PixelFormat.TRANSLUCENT);
    }

    // ------------------------------------------------------------------ recording

    /** Starts the recording overlay after a short delay (time for the game to open). */
    public boolean startRecording(final String macroId, long delayMs) {
        if (replaying || recOverlay != null) return false;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                beginRecording(macroId);
            }
        }, delayMs);
        status("Recording overlay opens shortly…");
        return true;
    }

    private void beginRecording(String macroId) {
        if (recOverlay != null || replaying) return;
        recMacroId = macroId;
        recSteps = new ArrayList<Macro.Step>();
        recLastEnd = 0L;

        recOverlay = new FrameLayout(this);
        recOverlay.setBackgroundColor(0x33A020F0);

        TextView hint = new TextView(this);
        hint.setText("● RECORDING — tap or swipe where the macro should act.\nYour taps are not sent to the game while recording.");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(13f);
        hint.setPadding(dp(12), dp(10), dp(12), dp(10));
        hint.setBackgroundResource(R.drawable.bg_banner);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        hp.setMargins(dp(12), dp(40), dp(12), 0);
        recOverlay.addView(hint, hp);

        Button stop = new Button(this);
        stop.setText("■ STOP & SAVE");
        stop.setTextColor(Color.WHITE);
        stop.setBackgroundResource(R.drawable.bg_button_danger);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        sp.setMargins(0, 0, 0, dp(48));
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopRecording();
            }
        });
        recOverlay.addView(stop, sp);

        recOverlay.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                handleRecordTouch(ev);
                return true;
            }
        });

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        try {
            wm.addView(recOverlay, overlayParams(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT, flags));
            status("Recording… tap on the game, then press STOP & SAVE.");
        } catch (Exception ex) {
            recOverlay = null;
            say("Could not show the recording overlay.");
        }
    }

    private void handleRecordTouch(MotionEvent ev) {
        if (recSteps == null) return;
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = ev.getRawX();
            downY = ev.getRawY();
            downTime = SystemClock.uptimeMillis();
        } else if (action == MotionEvent.ACTION_UP) {
            long now = SystemClock.uptimeMillis();
            Macro.Step s = new Macro.Step();
            s.x1 = downX;
            s.y1 = downY;
            s.x2 = ev.getRawX();
            s.y2 = ev.getRawY();
            s.durationMs = Math.max(40L, Math.min(now - downTime, 3000L));
            if (recSteps.isEmpty()) {
                s.delayMs = 400L;
            } else {
                s.delayMs = Math.min(Math.max(downTime - recLastEnd, 50L), 15000L);
            }
            recLastEnd = now;
            recSteps.add(s);
            addMarker(s.x1, s.y1, recSteps.size());
            if (recSteps.size() >= MAX_STEPS) stopRecording();
        }
    }

    private void addMarker(float x, float y, int number) {
        if (recOverlay == null) return;
        int size = dp(34);
        TextView m = new TextView(this);
        m.setText(String.valueOf(number));
        m.setTextColor(Color.WHITE);
        m.setTextSize(12f);
        m.setGravity(Gravity.CENTER);
        m.setBackgroundResource(R.drawable.bg_marker);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
        lp.leftMargin = Math.max(0, Math.round(x) - size / 2);
        lp.topMargin = Math.max(0, Math.round(y) - size / 2);
        recOverlay.addView(m, lp);
    }

    private void stopRecording() {
        removeView(recOverlay);
        recOverlay = null;
        List<Macro.Step> steps = recSteps;
        String id = recMacroId;
        recSteps = null;
        recMacroId = null;
        if (steps == null || steps.isEmpty() || id == null) {
            say("Nothing recorded.");
            return;
        }
        Macro m = MacroStore.find(this, id);
        if (m == null) {
            say("Macro profile no longer exists.");
            return;
        }
        m.steps = steps;
        MacroStore.update(this, m);
        say("Saved " + steps.size() + " step(s) to \"" + m.name + "\".");
    }

    // ------------------------------------------------------------------ keymap: key events + touches

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        try {
            return KeymapEngine.handle(this, event);
        } catch (Throwable t) {
            return false;
        }
    }

    private static final long SEG_MS = 120L;

    private static final class Active {
        float x, y;
        GestureDescription.StrokeDescription stroke;
        boolean releasing;
    }

    private final java.util.LinkedHashMap<String, Active> active = new java.util.LinkedHashMap<String, Active>();
    private final java.util.ArrayList<float[]> oneShots = new java.util.ArrayList<float[]>();
    private boolean touchInFlight;

    public void touchTap(float x, float y) {
        oneShots.add(new float[]{x, y});
        pumpTouches();
    }

    public void touchDown(String id, float x, float y) {
        if (active.containsKey(id)) return;
        Active a = new Active();
        a.x = x;
        a.y = y;
        active.put(id, a);
        pumpTouches();
    }

    public void touchUp(String id) {
        Active a = active.get(id);
        if (a != null) {
            a.releasing = true;
            pumpTouches();
        }
    }

    public boolean touchIsDown(String id) {
        Active a = active.get(id);
        return a != null && !a.releasing;
    }

    public void releaseAllTouches() {
        if (active.isEmpty()) return;
        for (Active a : active.values()) a.releasing = true;
        pumpTouches();
    }

    private void pumpTouches() {
        if (!touchInFlight) dispatchTouches();
    }

    /**
     * One gesture holds every touch that is currently down. Held touches are re-sent in short
     * segments (continueStroke) so the finger stays down until the key is released.
     * Android cancels any running gesture when a new one is sent, so everything goes in one gesture.
     */
    private void dispatchTouches() {
        if (active.isEmpty() && oneShots.isEmpty()) return;
        GestureDescription.Builder b = new GestureDescription.Builder();
        int count = 0;
        final java.util.ArrayList<String> ending = new java.util.ArrayList<String>();
        for (java.util.Map.Entry<String, Active> e : active.entrySet()) {
            if (count >= 9) break;
            Active a = e.getValue();
            Path p = new Path();
            p.moveTo(Math.max(0f, a.x), Math.max(0f, a.y));
            try {
                if (a.stroke == null) {
                    a.stroke = new GestureDescription.StrokeDescription(p, 0L, a.releasing ? 10L : SEG_MS, !a.releasing);
                } else {
                    a.stroke = a.stroke.continueStroke(p, 0L, a.releasing ? 10L : SEG_MS, !a.releasing);
                }
            } catch (Exception ex) {
                ending.add(e.getKey());
                continue;
            }
            b.addStroke(a.stroke);
            count++;
            if (a.releasing) ending.add(e.getKey());
        }
        java.util.ArrayList<float[]> shots = new java.util.ArrayList<float[]>(oneShots);
        oneShots.clear();
        for (float[] s : shots) {
            if (count >= 10) break;
            Path p = new Path();
            p.moveTo(Math.max(0f, s[0]), Math.max(0f, s[1]));
            b.addStroke(new GestureDescription.StrokeDescription(p, 0L, 40L, false));
            count++;
        }
        if (count == 0) {
            for (int i = 0; i < ending.size(); i++) active.remove(ending.get(i));
            return;
        }
        touchInFlight = true;
        boolean ok = dispatchGesture(b.build(), new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) {
                touchInFlight = false;
                for (int i = 0; i < ending.size(); i++) active.remove(ending.get(i));
                if (!active.isEmpty() || !oneShots.isEmpty()) dispatchTouches();
            }

            @Override
            public void onCancelled(GestureDescription g) {
                // something else touched the screen: restart the held touches shortly
                touchInFlight = false;
                for (int i = 0; i < ending.size(); i++) active.remove(ending.get(i));
                for (Active a : active.values()) a.stroke = null;
                if (!active.isEmpty() || !oneShots.isEmpty()) {
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            pumpTouches();
                        }
                    }, 120L);
                }
            }
        }, null);
        if (!ok) {
            touchInFlight = false;
            for (int i = 0; i < ending.size(); i++) active.remove(ending.get(i));
        }
    }

    // ------------------------------------------------------------------ replay

    /** Replays the macro after its start delay. Returns false if something else is running. */
    public boolean play(Macro m) {
        return play(m, m.startDelaySec);
    }

    public boolean isReplaying() {
        return replaying;
    }

    /** Replays the macro after delaySec seconds (0 = right away). */
    public boolean play(Macro m, final int delaySec) {
        if (replaying || recOverlay != null) return false;
        current = m;
        replaying = true;
        stepIndex = 0;
        loopIndex = 0;
        showStopPanel();
        status(delaySec > 0 ? "Starting in " + delaySec + "s…" : "Starting…");
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!replaying) return;
                if (!targetInForeground()) {
                    stopReplay("Stopped: the target game is not in the foreground.");
                    return;
                }
                status("Running \"" + current.name + "\"…");
                runStep();
            }
        }, delaySec * 1000L);
        return true;
    }

    private boolean targetInForeground() {
        return current != null && current.pkg != null
                && (current.pkg.equals(foregroundPkg) || current.pkg.equals(OverlayService.fgPkgStatic));
    }

    private void runStep() {
        if (!replaying || current == null) return;
        if (!targetInForeground()) {
            stopReplay("Stopped: you left the game.");
            return;
        }
        if (stepIndex >= current.steps.size()) {
            loopIndex++;
            if (loopIndex >= current.loops) {
                stopReplay("Finished " + current.loops + " run(s).");
                return;
            }
            stepIndex = 0;
            status("Run " + (loopIndex + 1) + " of " + current.loops);
            handler.postDelayed(stepRunnable, current.gapMs);
            return;
        }
        final Macro.Step s = current.steps.get(stepIndex);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                fire(s);
            }
        }, s.delayMs);
    }

    private void fire(Macro.Step s) {
        if (!replaying) return;
        if (!targetInForeground()) {
            stopReplay("Stopped: you left the game.");
            return;
        }
        Path p = new Path();
        p.moveTo(Math.max(0f, s.x1), Math.max(0f, s.y1));
        if (s.isSwipe()) p.lineTo(Math.max(0f, s.x2), Math.max(0f, s.y2));
        long dur = Math.max(1L, Math.min(s.durationMs, 5000L));
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(p, 0L, dur);
        GestureDescription gesture = new GestureDescription.Builder().addStroke(stroke).build();
        boolean accepted = dispatchGesture(gesture, new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) {
                stepIndex++;
                runStep();
            }

            @Override
            public void onCancelled(GestureDescription g) {
                stepIndex++;
                runStep();
            }
        }, null);
        if (!accepted) stopReplay("Stopped: Android rejected the gesture.");
    }

    public void stopReplay(String why) {
        boolean wasRunning = replaying;
        replaying = false;
        handler.removeCallbacksAndMessages(null);
        removeView(stopPanel);
        stopPanel = null;
        if (wasRunning) say(why);
    }

    private void showStopPanel() {
        if (stopPanel != null) return;
        Button b = new Button(this);
        b.setText("■ STOP MACRO");
        b.setTextColor(Color.WHITE);
        b.setBackgroundResource(R.drawable.bg_button_danger);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopReplay("Stopped by you.");
            }
        });
        stopPanel = b;
        WindowManager.LayoutParams lp = overlayParams(WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = dp(8);
        lp.y = dp(120);
        try {
            wm.addView(stopPanel, lp);
        } catch (Exception ex) {
            stopPanel = null;
        }
    }
}
