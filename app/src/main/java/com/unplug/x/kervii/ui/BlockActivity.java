package com.unplug.x.kervii.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.blocking.Launcher;
import com.unplug.x.kervii.blocking.Restrictions;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.detox.DetoxManager;
import com.unplug.x.kervii.focus.FocusManager;

/**
 * Full-screen interception. No bypass button: the only controls are "choose detox length" (when the
 * allowance is used up) and "Leave". It closes by itself the moment nothing is blocking any more.
 */
public class BlockActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private String pkg;
    private TextView title, sub, timer;
    private LinearLayout choice;

    private final Runnable loop = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 500); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        pkg = getIntent().getStringExtra("pkg");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(UI.dp(this, 28), UI.dp(this, 28), UI.dp(this, 28), UI.dp(this, 28));

        TextView tag = UI.tv(this, "UNPLUG X", 12, UI.MUTED, true);
        tag.setLetterSpacing(0.2f);
        tag.setGravity(Gravity.CENTER);
        root.addView(tag);
        root.addView(UI.gap(this, 24));
        title = UI.tv(this, "", 24, UI.TEXT, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        root.addView(UI.gap(this, 8));
        sub = UI.tv(this, "", 14, UI.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub);
        root.addView(UI.gap(this, 20));
        timer = UI.mono(this, "", 56, UI.WARN);
        timer.setGravity(Gravity.CENTER);
        root.addView(timer);

        choice = UI.vbox(this);
        LinearLayout r1 = UI.hbox(this), r2 = UI.hbox(this);
        for (int m = 5; m <= 30; m += 5) {
            final int mm = m;
            TextView ch = UI.chip(this, m + " min", false, new View.OnClickListener() {
                @Override public void onClick(View v) { Restrictions.startLock(BlockActivity.this, mm); refresh(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(UI.dp(this, 4), UI.dp(this, 4), UI.dp(this, 4), UI.dp(this, 4));
            (m <= 15 ? r1 : r2).addView(ch, lp);
        }
        choice.addView(r1);
        choice.addView(r2);
        root.addView(choice);

        root.addView(UI.gap(this, 28));
        root.addView(UI.btn(this, "Leave", false, new View.OnClickListener() {
            @Override public void onClick(View v) { leave(); }
        }));
        setContentView(root);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        pkg = i.getStringExtra("pkg");
        refresh();
    }

    @Override protected void onResume() { super.onResume(); refresh(); h.removeCallbacks(loop); h.postDelayed(loop, 500); }
    @Override protected void onPause() { h.removeCallbacks(loop); super.onPause(); }
    @Override public void onBackPressed() { leave(); }

    private void leave() {
        Launcher.goHome(this);
        finish();
    }

    private int reason() {
        return pkg == null ? Restrictions.anyReason() : Restrictions.reason(this, pkg);
    }

    private void refresh() {
        int r = reason();
        if (r == Restrictions.NONE) { finish(); return; }
        String app = pkg == null ? "" : Util.label(this, pkg);
        choice.setVisibility(r == Restrictions.LIMIT ? View.VISIBLE : View.GONE);
        timer.setVisibility(r == Restrictions.LIMIT ? View.GONE : View.VISIBLE);
        switch (r) {
            case Restrictions.LIMIT:
                title.setText(Prefs.ruleLimitMin() + " minutes used");
                sub.setText("Your shared allowance is gone. Choose how long to detox. Restricted apps stay locked until it ends.");
                break;
            case Restrictions.LOCK:
                title.setText("Detox in progress");
                sub.setText(app.isEmpty() ? "Restricted apps are locked." : app + " is locked until the countdown ends.");
                timer.setText(Util.clock(Restrictions.lockRemaining()));
                break;
            case Restrictions.DETOX:
                title.setText("Detox session");
                sub.setText(app.isEmpty() ? "Blocked during detox." : app + " is blocked during detox.");
                timer.setText(Util.clock(DetoxManager.remaining()));
                break;
            default:
                title.setText("Focus session");
                sub.setText(app.isEmpty() ? "Blocked while you focus." : app + " is blocked while you focus.");
                timer.setText(Util.clock(FocusManager.remaining()));
                break;
        }
    }
}
