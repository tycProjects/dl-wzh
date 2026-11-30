package com.hb.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Locale;

/**
 * Right-half settings sheet drawn over the game (title bar, rows with toggles / choices / colours / sliders,
 * and a CLOSE button). Used by Keymap Settings, Virtual crosshair settings and the keymap Configuration screens.
 */
public class OverlaySheet {

    public interface BoolCb {
        void on(boolean v);
    }

    public interface IntCb {
        void on(int v);
    }

    public interface FloatCb {
        void on(float v);
    }

    public interface TextCb {
        void on(String s);
    }

    private static final int PURPLE = 0xFF6A2BD6;

    private final OverlayService svc;
    private final WindowManager wm;
    private final Context ui;
    private FrameLayout root;
    private TextView titleView;
    private LinearLayout rows;
    private Runnable onClose;
    private View popup;

    public OverlaySheet(OverlayService svc) {
        this.svc = svc;
        this.wm = svc.wmgr();
        this.ui = svc.ui();
    }

    public boolean showing() {
        return root != null;
    }

    private int dp(int v) {
        return svc.dp(v);
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(ui);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    // ------------------------------------------------------------------ window

    public void show(String title, Runnable closeCb) {
        onClose = closeCb;
        if (root != null) {
            titleView.setText(title);
            rows.removeAllViews();
            return;
        }
        boolean land = svc.screenW() > svc.screenH();
        int panelW = land ? Math.min(svc.screenW() * 55 / 100, dp(560)) : svc.screenW();

        root = new FrameLayout(ui);
        root.setBackgroundColor(0x77000000);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hide();
            }
        });

        LinearLayout panel = new LinearLayout(ui);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundResource(R.drawable.bg_macro_panel);
        panel.setClickable(true);
        root.addView(panel, new FrameLayout.LayoutParams(panelW, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END));

        titleView = text(title, 20f, 0xFFFFFFFF, true);
        titleView.setGravity(Gravity.CENTER);
        titleView.setBackgroundColor(0x66000000);
        titleView.setPadding(dp(12), dp(16), dp(12), dp(16));
        panel.addView(titleView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(ui);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rows = new LinearLayout(ui);
        rows.setOrientation(LinearLayout.VERTICAL);
        sv.addView(rows);
        panel.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView close = text("CLOSE", 16f, PURPLE, true);
        close.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFFFFFF);
        g.setCornerRadius(dp(10));
        close.setBackground(g);
        close.setPadding(dp(36), dp(14), dp(36), dp(14));
        close.setClickable(true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hide();
            }
        });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cl.gravity = Gravity.END;
        cl.setMargins(dp(16), dp(10), dp(16), dp(14));
        panel.addView(close, cl);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        try {
            wm.addView(root, lp);
        } catch (Exception e) {
            root = null;
            svc.toast("Could not open the settings screen.");
            return;
        }
        panel.setTranslationX(panelW);
        panel.animate().translationX(0f).setDuration(260L).setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    public void hide() {
        closePopup();
        if (root == null) return;
        try {
            wm.removeView(root);
        } catch (Exception ignored) {
            // already removed
        }
        root = null;
        Runnable cb = onClose;
        onClose = null;
        if (cb != null) cb.run();
    }

    public void clear() {
        if (rows != null) rows.removeAllViews();
    }

    // ------------------------------------------------------------------ rows

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(ui);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(18), dp(12), dp(14), dp(12));
        return r;
    }

    private void commit(View row) {
        if (rows == null) return;
        rows.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        View line = new View(ui);
        line.setBackgroundColor(0x55FFFFFF);
        rows.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));
    }

    private TextView label(String s) {
        TextView t = text(s, 16f, 0xFFFFFFFF, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    public void addHeading(String s) {
        TextView t = text(s, 20f, 0xFFFFFFFF, false);
        t.setPadding(dp(18), dp(14), dp(18), dp(6));
        rows.addView(t);
    }

    public void addInfo(String s) {
        TextView t = text(s, 14f, 0xFFF1E6FF, false);
        t.setPadding(dp(18), dp(4), dp(18), dp(10));
        t.setLineSpacing(dp(2), 1f);
        rows.addView(t);
    }

    public void addDashed() {
        View v = new View(ui);
        v.setBackgroundResource(R.drawable.bg_dashed);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2));
        lp.setMargins(dp(18), dp(2), dp(18), dp(6));
        rows.addView(v, lp);
    }

    public void addToggle(String label, boolean value, final BoolCb cb) {
        LinearLayout r = row();
        r.addView(label(label));
        Switch sw = new Switch(ui);
        sw.setChecked(value);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                cb.on(on);
            }
        });
        r.addView(sw);
        commit(r);
    }

    /** Segmented choice. helpText (optional) adds a ? button. */
    public void addChoice(String label, String[] options, int selected, final IntCb cb, final String helpText) {
        LinearLayout r = row();
        TextView l = text(label, 16f, 0xFFFFFFFF, false);
        l.setMinWidth(dp(96));
        l.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        r.addView(l);

        HorizontalScrollView hs = new HorizontalScrollView(ui);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout seg = new LinearLayout(ui);
        GradientDrawable segBg = new GradientDrawable();
        segBg.setColor(0x44FFFFFF);
        segBg.setCornerRadius(dp(12));
        seg.setBackground(segBg);
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            TextView t = text(options[i], 14f, i == selected ? PURPLE : 0xFFFFFFFF, i == selected);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(14), dp(9), dp(14), dp(9));
            if (i == selected) {
                GradientDrawable on = new GradientDrawable();
                on.setColor(0xFFFFFFFF);
                on.setCornerRadius(dp(10));
                t.setBackground(on);
            }
            t.setClickable(true);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cb.on(idx);
                }
            });
            seg.addView(t);
        }
        hs.addView(seg);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        hp.leftMargin = dp(8);
        r.addView(hs, hp);

        if (helpText != null) {
            TextView q = text("?", 16f, 0xFFFFFFFF, true);
            q.setGravity(Gravity.CENTER);
            GradientDrawable qb = new GradientDrawable();
            qb.setShape(GradientDrawable.OVAL);
            qb.setColor(0x66FFFFFF);
            q.setBackground(qb);
            q.setClickable(true);
            q.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showMessage("Help", helpText);
                }
            });
            LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(dp(32), dp(32));
            ql.leftMargin = dp(8);
            r.addView(q, ql);
        }
        commit(r);
    }

    public void addColors(String label, int[] colors, int selectedColor, final IntCb cb) {
        LinearLayout r = row();
        r.addView(label(label));
        HorizontalScrollView hs = new HorizontalScrollView(ui);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout box = new LinearLayout(ui);
        for (int i = 0; i < colors.length; i++) {
            final int idx = i;
            FrameLayout cell = new FrameLayout(ui);
            if (colors[i] == selectedColor) cell.setBackgroundColor(0x77FFFFFF);
            View sw = new View(ui);
            sw.setBackgroundColor(colors[i]);
            cell.addView(sw, new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
            cell.setClickable(true);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cb.on(idx);
                }
            });
            box.addView(cell, new LinearLayout.LayoutParams(dp(42), dp(42)));
        }
        hs.addView(box);
        r.addView(hs, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        commit(r);
    }

    private TextView circleButton(String s) {
        TextView t = text(s, 18f, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(dp(2), 0xFFFFFFFF);
        g.setColor(0x00000000);
        t.setBackground(g);
        t.setClickable(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        return t;
    }

    /** Slider with - and + buttons and the value shown above it. */
    public void addSlider(String label, final float min, float max, float value, final float step, final FloatCb cb) {
        LinearLayout r = row();
        r.addView(label(label));
        LinearLayout right = new LinearLayout(ui);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER_HORIZONTAL);
        final TextView valueText = text(String.format(Locale.US, "%.1f", value), 13f, 0xFFFFFFFF, false);
        valueText.setGravity(Gravity.CENTER);
        right.addView(valueText);

        LinearLayout line = new LinearLayout(ui);
        line.setGravity(Gravity.CENTER_VERTICAL);
        final SeekBar sb = new SeekBar(ui);
        sb.setMax(Math.round((max - min) / step));
        sb.setProgress(Math.round((value - min) / step));
        TextView minus = circleButton("-");
        TextView plus = circleButton("+");
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                float v = min + p * step;
                valueText.setText(String.format(Locale.US, "%.1f", v));
                if (fromUser) cb.on(v);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        minus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sb.setProgress(Math.max(0, sb.getProgress() - 1));
                cb.on(min + sb.getProgress() * step);
            }
        });
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sb.setProgress(Math.min(sb.getMax(), sb.getProgress() + 1));
                cb.on(min + sb.getProgress() * step);
            }
        });
        line.addView(minus);
        line.addView(sb, new LinearLayout.LayoutParams(dp(150), LinearLayout.LayoutParams.WRAP_CONTENT));
        line.addView(plus);
        right.addView(line);
        r.addView(right);
        commit(r);
    }

    private TextView whiteButton(String s, final Runnable action) {
        TextView b = text(s, 14f, PURPLE, true);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFFFFFF);
        g.setCornerRadius(dp(8));
        b.setBackground(g);
        b.setPadding(dp(18), dp(12), dp(18), dp(12));
        b.setClickable(true);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return b;
    }

    public void addNameRow(String label, String value, String buttonText, Runnable action) {
        LinearLayout r = row();
        TextView l = text(label, 16f, 0xFFFFFFFF, false);
        l.setPadding(0, 0, dp(16), 0);
        r.addView(l);
        TextView v = text(value, 16f, 0xFFFFFFFF, false);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(v);
        r.addView(whiteButton(buttonText, action));
        commit(r);
    }

    public void addPlusHeader(String label, final Runnable plus) {
        LinearLayout r = row();
        r.addView(label(label));
        TextView p = text("+", 24f, 0xFFFFFFFF, true);
        p.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFF34C759);
        p.setBackground(g);
        p.setClickable(true);
        p.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                plus.run();
            }
        });
        r.addView(p, new LinearLayout.LayoutParams(dp(42), dp(42)));
        commit(r);
    }

    public void addListRow(String label, String b1, Runnable a1, String b2, Runnable a2) {
        LinearLayout r = row();
        r.addView(label(label));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        r.addView(whiteButton(b1, a1), lp);
        r.addView(whiteButton(b2, a2), lp);
        commit(r);
    }

    /** Light and dark boxes with a dashed circle in the chosen colour, like the indicator in play. */
    public void addPreviewRow(final int color, final int alphaPercent) {
        LinearLayout r = row();
        r.addView(label("Indicator example"));
        commit(r);
        LinearLayout boxes = new LinearLayout(ui);
        boxes.setPadding(dp(18), dp(6), dp(18), dp(16));
        int[] bgs = {0xFF9A9A9A, 0xFF404040};
        for (int i = 0; i < 2; i++) {
            Preview p = new Preview(ui, bgs[i], color, alphaPercent);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(100), dp(100));
            lp.rightMargin = dp(14);
            boxes.addView(p, lp);
        }
        rows.addView(boxes);
    }

    private static final class Preview extends View {
        private final int bg;
        private final int color;
        private final int alpha;
        private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);

        Preview(Context c, int bg, int color, int alphaPercent) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            this.bg = bg;
            this.color = color;
            this.alpha = Math.max(0, Math.min(100, alphaPercent));
            dash.setStyle(Paint.Style.STROKE);
            dash.setStrokeWidth(2.5f * d);
            dash.setPathEffect(new DashPathEffect(new float[]{8f * d, 6f * d}, 0));
            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTextSize(11f * d);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(bg);
            int a = Math.round(255 * alpha / 100f);
            int col = (a << 24) | (color & 0x00FFFFFF);
            dash.setColor(col);
            txt.setColor(col);
            float r = Math.min(getWidth(), getHeight()) / 2f - 6f;
            c.drawCircle(getWidth() / 2f, getHeight() / 2f, r, dash);
            c.drawText("Trigger Area", getWidth() / 2f, getHeight() / 2f + 4f, txt);
        }
    }

    // ------------------------------------------------------------------ small pop-ups

    private void closePopup() {
        if (popup != null) {
            try {
                wm.removeView(popup);
            } catch (Exception ignored) {
                // already removed
            }
            popup = null;
        }
    }

    private WindowManager.LayoutParams popupParams(boolean focusable) {
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        if (!focusable) flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        if (focusable) {
            lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE;
        }
        return lp;
    }

    private LinearLayout card(String title) {
        FrameLayout dim = new FrameLayout(ui);
        dim.setBackgroundColor(0xAA000000);
        LinearLayout c = new LinearLayout(ui);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF2A1450);
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), 0xFFB14CFF);
        c.setBackground(g);
        c.setPadding(dp(20), dp(18), dp(20), dp(16));
        c.setClickable(true);
        TextView t = text(title, 18f, 0xFFFFFFFF, true);
        t.setPadding(0, 0, 0, dp(10));
        c.addView(t);
        int w = Math.min(svc.screenW() - dp(40), dp(420));
        dim.addView(c, new FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        popup = dim;
        return c;
    }

    public void showMessage(String title, String message) {
        closePopup();
        LinearLayout c = card(title);
        TextView m = text(message, 14f, 0xFFF1E6FF, false);
        m.setLineSpacing(dp(2), 1f);
        c.addView(m);
        TextView ok = whiteButton("OK", new Runnable() {
            @Override
            public void run() {
                closePopup();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.END;
        lp.topMargin = dp(14);
        c.addView(ok, lp);
        try {
            wm.addView(popup, popupParams(false));
        } catch (Exception e) {
            popup = null;
        }
    }

    /** Text box (the window takes focus so the keyboard can open). */
    public void promptText(String title, String initial, final TextCb cb) {
        closePopup();
        LinearLayout c = card(title);
        final EditText et = new EditText(ui);
        et.setText(initial);
        et.setSelectAllOnFocus(true);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setTextColor(0xFFFFFFFF);
        c.addView(et);
        LinearLayout row = new LinearLayout(ui);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(10);
        row.addView(whiteButton("CANCEL", new Runnable() {
            @Override
            public void run() {
                closePopup();
            }
        }), lp);
        row.addView(whiteButton("OK", new Runnable() {
            @Override
            public void run() {
                String s = et.getText().toString().trim();
                closePopup();
                cb.on(s);
            }
        }), lp);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rl.topMargin = dp(14);
        c.addView(row, rl);
        try {
            wm.addView(popup, popupParams(true));
            et.requestFocus();
        } catch (Exception e) {
            popup = null;
        }
    }
}
