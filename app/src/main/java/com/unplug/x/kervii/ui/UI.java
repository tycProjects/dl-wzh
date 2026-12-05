package com.unplug.x.kervii.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.unplug.x.kervii.usage.Apps;

/** Tiny programmatic UI kit: AMOLED black, hairline strokes, mono numerals. */
public final class UI {
    public static final int BG = 0xFF000000, CARD = 0xFF0C0C0F, STROKE = 0x24FFFFFF, TEXT = 0xFFF4F4F6,
            MUTED = 0xFF8C8C96, ACCENT = 0xFF9BF0D0, WARN = 0xFFFF6B6B, OK = 0xFF7CE38B, FILL = 0xFF17171C;

    public static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    public static GradientDrawable box(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(dp(c, 1), stroke);
        return g;
    }

    public static TextView tv(Context c, String t, float sp, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return v;
    }

    public static TextView mono(Context c, String t, float sp, int color) {
        TextView v = tv(c, t, sp, color, true);
        v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        return v;
    }

    public static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout hbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = vbox(c);
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        l.setBackground(box(c, CARD, STROKE, 20));
        return l;
    }

    public static View gap(Context c, int dpv) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, dpv)));
        return v;
    }

    /** Adds with 12dp bottom margin. */
    public static void add(LinearLayout p, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(p.getContext(), 12);
        p.addView(v, lp);
    }

    public static void addTight(LinearLayout p, View v) {
        p.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public static TextView h(Context c, String t) {
        TextView v = tv(c, t.toUpperCase(), 11, MUTED, true);
        v.setLetterSpacing(0.12f);
        v.setPadding(dp(c, 4), dp(c, 8), 0, dp(c, 8));
        return v;
    }

    public static TextView btn(Context c, String t, boolean primary, View.OnClickListener l) {
        TextView b = tv(c, t, 14, primary ? 0xFF000000 : TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13));
        b.setBackground(primary ? box(c, ACCENT, 0, 16) : box(c, FILL, STROKE, 16));
        b.setOnClickListener(l);
        return b;
    }

    public static TextView chip(Context c, String t, boolean selected, View.OnClickListener l) {
        TextView b = tv(c, t, 13, selected ? 0xFF000000 : TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 14), dp(c, 9), dp(c, 14), dp(c, 9));
        b.setBackground(selected ? box(c, ACCENT, 0, 20) : box(c, FILL, STROKE, 20));
        if (l != null) b.setOnClickListener(l);
        return b;
    }

    public static TextView badge(Context c, String t, int color) {
        TextView b = tv(c, t, 10, color, true);
        b.setPadding(dp(c, 6), dp(c, 2), dp(c, 6), dp(c, 2));
        b.setBackground(box(c, 0x14FFFFFF, 0, 8));
        return b;
    }

    public static Switch sw(Context c, String label, boolean on, android.widget.CompoundButton.OnCheckedChangeListener l) {
        Switch s = new Switch(c);
        s.setText(label);
        s.setTextColor(TEXT);
        s.setTextSize(14);
        s.setChecked(on);
        s.setPadding(0, dp(c, 8), 0, dp(c, 8));
        s.setOnCheckedChangeListener(l);
        return s;
    }

    public static ImageView icon(Context c, String pkg, int sizeDp) {
        ImageView v = new ImageView(c);
        Drawable d = Apps.icon(c, pkg);
        if (d != null) v.setImageDrawable(d);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0x14FFFFFF);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    public static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); }

    public static Button plainButton(Context c, String t, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(t);
        b.setOnClickListener(l);
        return b;
    }

    public static int rgbAlpha(int color, int alpha) { return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)); }
}
