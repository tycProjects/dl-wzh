package com.hb.gamespace;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.TrafficStats;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Overlays that live as long as the game session: crosshair, vision tint, info bar, keymap trigger areas,
 * the quick enable panel and macro trigger buttons.
 * Pass-through ones are NOT_TOUCHABLE and kept under Android 12's 0.8 opacity limit so touches reach the game.
 */
public class GameOverlays {

    private final OverlayService svc;
    private final WindowManager wm;
    private final Context ui;

    private View crossView;
    private View visionView;
    private TextView hudView;
    private View quickView;
    private final List<View> areaViews = new ArrayList<View>();
    private final Map<String, View> triggerViews = new HashMap<String, View>();
    private long lastBytes = -1L;
    private long lastTime;

    private final Runnable hudTick = new Runnable() {
        @Override
        public void run() {
            if (hudView == null) return;
            hudView.setText(buildHud());
            svc.hnd().postDelayed(this, 1000L);
        }
    };

    GameOverlays(OverlayService svc) {
        this.svc = svc;
        this.wm = svc.wmgr();
        this.ui = svc.ui();
    }

    // ------------------------------------------------------------------ helpers

    private WindowManager.LayoutParams passThrough(int w, int h) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.alpha = 0.8f;
        return lp;
    }

    private WindowManager.LayoutParams touchable(int w, int h) {
        return new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
    }

    private void kill(View v) {
        if (v == null) return;
        try {
            wm.removeView(v);
        } catch (Exception ignored) {
            // already removed
        }
    }

    public void applyAll(String pkg) {
        applyCrosshair();
        applyVision();
        applyHud();
        applyAreas(pkg);
        applyQuickPanel();
        applyTriggers(pkg);
    }

    public void removeAll() {
        svc.hnd().removeCallbacks(hudTick);
        kill(crossView);
        crossView = null;
        kill(visionView);
        visionView = null;
        kill(hudView);
        hudView = null;
        kill(quickView);
        quickView = null;
        for (int i = 0; i < areaViews.size(); i++) kill(areaViews.get(i));
        areaViews.clear();
        for (View v : triggerViews.values()) kill(v);
        triggerViews.clear();
    }

    // ------------------------------------------------------------------ crosshair

    public void applyCrosshair() {
        kill(crossView);
        crossView = null;
        SharedPreferences p = Prefs.get(svc);
        if (!p.getBoolean("cross_on", false)) return;
        int size = svc.dp(p.getInt("cross_size", 30));
        int style = p.getInt("cross_style", 0);
        int color = p.getInt("cross_color", 0xFFFFFFFF);
        crossView = new CrosshairView(ui, style, color);
        WindowManager.LayoutParams lp = passThrough(size, size);
        lp.gravity = Gravity.CENTER;
        lp.x = svc.dp(p.getInt("cross_dx", 0));
        lp.y = svc.dp(p.getInt("cross_dy", 0));
        try {
            wm.addView(crossView, lp);
        } catch (Exception e) {
            crossView = null;
        }
    }

    // ------------------------------------------------------------------ vision booster

    public void applyVision() {
        kill(visionView);
        visionView = null;
        int level = Prefs.get(svc).getInt("vision_level", 0);
        if (level <= 0) return;
        int[] alpha = {0, 0x1C, 0x30, 0x48};
        visionView = new View(ui);
        visionView.setBackgroundColor((alpha[Math.min(3, level)] << 24) | 0x00FFFFFF);
        try {
            wm.addView(visionView, passThrough(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT));
        } catch (Exception e) {
            visionView = null;
        }
    }

    // ------------------------------------------------------------------ info bar

    private long totalBytes() {
        long rx = TrafficStats.getTotalRxBytes();
        long tx = TrafficStats.getTotalTxBytes();
        if (rx == TrafficStats.UNSUPPORTED || tx == TrafficStats.UNSUPPORTED) return -1L;
        return rx + tx;
    }

    private String buildHud() {
        long now = SystemClock.elapsedRealtime();
        long b = totalBytes();
        String net = "n/a";
        if (b >= 0 && lastBytes >= 0) {
            double secs = Math.max(0.5, (now - lastTime) / 1000.0);
            net = String.format(Locale.US, "%.1f KB/s", (b - lastBytes) / 1024.0 / secs);
        }
        lastBytes = b;
        lastTime = now;
        long[] ram = SystemStats.ram(svc);
        Intent bi = SystemStats.battery(svc);
        float t = SystemStats.batteryTempC(bi);
        return "⇅ " + net + "   RAM " + SystemStats.ramUsedPercent(ram) + "%   BAT "
                + Math.max(0, SystemStats.batteryPercent(bi)) + "%"
                + (t >= 0 ? "   " + String.format(Locale.US, "%.0f°C", t) : "")
                + "   ⏱ " + String.format(Locale.US, "%.2fh", svc.sessionElapsed() / 3600000.0);
    }

    public void applyHud() {
        svc.hnd().removeCallbacks(hudTick);
        kill(hudView);
        hudView = null;
        if (!Prefs.get(svc).getBoolean("hud_on", false)) return;
        TextView t = new TextView(ui);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(11f);
        t.setBackgroundResource(R.drawable.bg_banner);
        t.setPadding(svc.dp(10), svc.dp(5), svc.dp(10), svc.dp(5));
        WindowManager.LayoutParams lp = passThrough(WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.START;
        lp.x = svc.dp(16);
        lp.y = svc.dp(24);
        hudView = t;
        try {
            wm.addView(t, lp);
        } catch (Exception e) {
            hudView = null;
            return;
        }
        lastBytes = totalBytes();
        lastTime = SystemClock.elapsedRealtime();
        t.setText(buildHud());
        svc.hnd().postDelayed(hudTick, 1000L);
    }

    // ------------------------------------------------------------------ keymap: touch trigger areas

    private static final class AreaView extends View {
        private final KeymapStore.Area area;
        private final OverlayService svc;
        private final boolean showIndicator;
        private final int color;
        private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean down;

        AreaView(Context c, OverlayService svc, KeymapStore.Area area, boolean showIndicator, int color, int alphaPercent) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            this.svc = svc;
            this.area = area;
            this.showIndicator = showIndicator;
            int a = Math.round(255 * Math.max(0, Math.min(100, alphaPercent)) / 100f);
            this.color = (a << 24) | (color & 0x00FFFFFF);
            dash.setStyle(Paint.Style.STROKE);
            dash.setStrokeWidth(2.5f * d);
            dash.setPathEffect(new DashPathEffect(new float[]{9f * d, 7f * d}, 0));
            dash.setColor(this.color);
            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTextSize(12f * d);
            txt.setColor(this.color);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (!showIndicator) return;
            float r = Math.min(getWidth(), getHeight()) / 2f - 3f;
            c.drawCircle(getWidth() / 2f, getHeight() / 2f, r, dash);
            c.drawText(area.name, getWidth() / 2f, getHeight() / 2f + 4f, txt);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    float dx = e.getX() - getWidth() / 2f;
                    float dy = e.getY() - getHeight() / 2f;
                    if (Math.hypot(dx, dy) > getWidth() / 2f) return false;
                    MacroAccessibilityService s = MacroAccessibilityService.instance;
                    if (s == null) {
                        svc.toast("Turn on the accessibility service first.");
                        return true;
                    }
                    down = true;
                    KeymapEngine.begin(s, area, true);
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (down) {
                        down = false;
                        MacroAccessibilityService s = MacroAccessibilityService.instance;
                        if (s != null) KeymapEngine.end(s, area, true);
                    }
                    return true;
                default:
                    return true;
            }
        }
    }

    public void applyAreas(String pkg) {
        for (int i = 0; i < areaViews.size(); i++) kill(areaViews.get(i));
        areaViews.clear();
        if (pkg == null || !KeymapStore.enabled(svc) || KeymapEngine.editing) return;
        List<KeymapStore.Area> list = KeymapStore.load(svc, pkg);
        boolean ind = KeymapStore.indicator(svc);
        int color = KeymapStore.indicatorColor(svc);
        int alpha = KeymapStore.indicatorAlpha(svc);
        for (int i = 0; i < list.size(); i++) {
            KeymapStore.Area a = list.get(i);
            if (a.mode == KeymapStore.M_VOLUME || a.actions.isEmpty()) continue;
            int size = Math.round(a.r * 2f);
            AreaView v = new AreaView(ui, svc, a, ind, color, alpha);
            WindowManager.LayoutParams lp = touchable(size, size);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = Math.round(a.cx - a.r);
            lp.y = Math.round(a.cy - a.r);
            try {
                wm.addView(v, lp);
                areaViews.add(v);
            } catch (Exception ignored) {
                // overlay blocked
            }
        }
    }

    // ------------------------------------------------------------------ keymap: quick enable panel

    private TextView quickChip(String s, boolean selected, View.OnClickListener l) {
        TextView t = new TextView(ui);
        t.setText(s);
        t.setTextSize(12f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(svc.dp(10), svc.dp(6), svc.dp(10), svc.dp(6));
        t.setTextColor(selected ? 0xFF6A2BD6 : 0xFFFFFFFF);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        if (selected) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xFFFFFFFF);
            g.setCornerRadius(svc.dp(6));
            t.setBackground(g);
        }
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    public void applyQuickPanel() {
        kill(quickView);
        quickView = null;
        if (!KeymapStore.quickPanel(svc)) return;
        final boolean on = KeymapStore.enabled(svc);
        LinearLayout bar = new LinearLayout(ui);
        bar.setBackgroundResource(R.drawable.bg_toolbar);
        bar.setPadding(svc.dp(4), svc.dp(3), svc.dp(4), svc.dp(3));
        bar.addView(quickChip("Edit keymap", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                svc.openEditor();
            }
        }));
        bar.addView(quickChip("Enable", on, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setKeymapEnabled(true);
            }
        }));
        bar.addView(quickChip("Disable", !on, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setKeymapEnabled(false);
            }
        }));
        WindowManager.LayoutParams lp = touchable(WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = svc.dp(16);
        lp.y = svc.dp(28);
        quickView = bar;
        try {
            wm.addView(bar, lp);
        } catch (Exception e) {
            quickView = null;
        }
    }

    private void setKeymapEnabled(boolean on) {
        Prefs.get(svc).edit().putBoolean("km_enabled", on).apply();
        applyQuickPanel();
        applyAreas(svc.sessionPkg());
        svc.toast(on ? "Keymap enabled" : "Keymap disabled");
    }

    // ------------------------------------------------------------------ macro triggers

    public void applyTriggers(String pkg) {
        for (View v : triggerViews.values()) kill(v);
        triggerViews.clear();
        if (pkg == null) return;
        List<Macro> all = MacroStore.load(svc);
        for (int i = 0; i < all.size(); i++) {
            Macro m = all.get(i);
            if (m.triggerEnabled && pkg.equals(m.pkg)) addTrigger(m);
        }
    }

    private void addTrigger(Macro m) {
        final String id = m.id;
        final int size = svc.dp(48);
        TextView t = new TextView(ui);
        t.setText("▶");
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(18f);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xCC7B2FF7);
        g.setStroke(svc.dp(2), Skin.ACCENT);
        t.setBackground(g);

        final WindowManager.LayoutParams lp = touchable(size, size);
        lp.gravity = Gravity.TOP | Gravity.START;
        float cx = m.triggerX >= 0 ? m.triggerX : svc.screenW() - svc.dp(50);
        float cy = m.triggerY >= 0 ? m.triggerY : svc.screenH() / 2f;
        lp.x = Math.round(cx - size / 2f);
        lp.y = Math.round(cy - size / 2f);

        final int slop = Math.max(ViewConfiguration.get(ui).getScaledTouchSlop() * 2, svc.dp(12));
        t.setOnTouchListener(new View.OnTouchListener() {
            private float sx, sy;
            private int ox, oy;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = e.getRawX();
                        sy = e.getRawY();
                        ox = lp.x;
                        oy = lp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - sx;
                        float dy = e.getRawY() - sy;
                        if (!moved && Math.hypot(dx, dy) > slop) moved = true;
                        if (moved) {
                            lp.x = Math.max(0, Math.min(svc.screenW() - size, ox + Math.round(dx)));
                            lp.y = Math.max(0, Math.min(svc.screenH() - size, oy + Math.round(dy)));
                            try {
                                wm.updateViewLayout(v, lp);
                            } catch (Exception ignored) {
                                // detached
                            }
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP: {
                        Macro mm = MacroStore.find(svc, id);
                        if (mm == null) return true;
                        if (moved) {
                            mm.triggerX = lp.x + size / 2f;
                            mm.triggerY = lp.y + size / 2f;
                            MacroStore.update(svc, mm);
                        } else {
                            svc.runMacroNow(mm);
                        }
                        return true;
                    }
                    default:
                        return true;
                }
            }
        });
        try {
            wm.addView(t, lp);
            triggerViews.put(id, t);
        } catch (Exception ignored) {
            // overlay blocked
        }
    }
}
