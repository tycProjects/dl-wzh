package com.hb.gamespace;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Dark rounded "Allow / Don't allow" pop-up in the style of Android's own permission dialog.
 * Android only shows its real pop-up for runtime permissions (Notifications) and the battery question;
 * for overlay, usage access and similar it must open a Settings page, so this dialog explains it first.
 */
public final class PermissionDialog {

    private PermissionDialog() {
    }

    private static final class IconView extends View {
        private final int type;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconView(Context c, int type) {
            super(c);
            this.type = type;
            float d = c.getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.6f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(Skin.ACCENT);
        }

        @Override
        protected void onDraw(Canvas c) {
            Icons.draw(c, type, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) * 0.8f, p);
        }
    }

    public static void show(Activity a, int iconType, String title, String note,
                            final Runnable onAllow, final Runnable onDeny) {
        float d = a.getResources().getDisplayMetrics().density;
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF343434);
        bg.setCornerRadius(28f * d);
        card.setBackground(bg);

        IconView icon = new IconView(a, iconType);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d));
        ip.topMargin = Math.round(26 * d);
        card.addView(icon, ip);

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(19f);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Math.round(24 * d), Math.round(14 * d), Math.round(24 * d), Math.round(10 * d));
        card.addView(t);

        if (note != null && note.length() > 0) {
            TextView n = new TextView(a);
            n.setText(note);
            n.setTextColor(0xFFB8B8B8);
            n.setTextSize(13f);
            n.setGravity(Gravity.CENTER);
            n.setPadding(Math.round(24 * d), 0, Math.round(24 * d), Math.round(14 * d));
            card.addView(n);
        }

        card.addView(divider(a, d));
        card.addView(option(a, d, "Allow", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (onAllow != null) onAllow.run();
            }
        }));
        card.addView(divider(a, d));
        card.addView(option(a, d, "Don't allow", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (onDeny != null) onDeny.run();
            }
        }));

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = a.getResources().getDisplayMetrics();
            w.setLayout((int) (dm.widthPixels * 0.88f), WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private static View divider(Context c, float d) {
        View v = new View(c);
        v.setBackgroundColor(0xFF4A4A4A);
        v.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(d))));
        return v;
    }

    private static TextView option(Context c, float d, String label, View.OnClickListener l) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextColor(Skin.ACCENT);
        t.setTextSize(19f);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Math.round(20 * d), 0, Math.round(20 * d));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }
}
