package com.unplug.x.kervii.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.blocking.Grants;
import com.unplug.x.kervii.blocking.Launcher;
import com.unplug.x.kervii.blocking.Restrictions;
import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;

/** The opening delay: a breathing screen, a real countdown, then Continue or Leave. */
public class DelayActivity extends Activity {
    private String pkg;
    private TextView count, ask;
    private LinearLayout buttons;
    private CountDownTimer timer;
    private boolean left;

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

        TextView t = UI.tv(this, "Take a breath", 24, UI.TEXT, true);
        t.setGravity(Gravity.CENTER);
        root.addView(t);
        ask = UI.tv(this, "Do you really need " + Util.label(this, pkg == null ? "" : pkg) + " right now?", 14, UI.MUTED, false);
        ask.setGravity(Gravity.CENTER);
        root.addView(ask);
        root.addView(UI.gap(this, 20));
        root.addView(new BreathView(this), new LinearLayout.LayoutParams(UI.dp(this, 220), UI.dp(this, 220)));
        count = UI.mono(this, "", 44, UI.ACCENT);
        count.setGravity(Gravity.CENTER);
        root.addView(count);
        root.addView(UI.gap(this, 20));

        buttons = UI.hbox(this);
        buttons.setVisibility(View.INVISIBLE);
        TextView leave = UI.btn(this, "Leave", true, new View.OnClickListener() {
            @Override public void onClick(View v) { leave(); }
        });
        TextView go = UI.btn(this, "Continue", false, new View.OnClickListener() {
            @Override public void onClick(View v) { proceed(); }
        });
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        l1.rightMargin = UI.dp(this, 8);
        buttons.addView(leave, l1);
        buttons.addView(go, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        root.addView(buttons);
        setContentView(root);

        long total = Prefs.delaySec() * 1000L;
        timer = new CountDownTimer(total, 250) {
            @Override public void onTick(long ms) { count.setText(String.valueOf((ms + 999) / 1000)); }
            @Override public void onFinish() { count.setText("0"); buttons.setVisibility(View.VISIBLE); }
        };
        timer.start();
    }

    private void leave() {
        left = true;
        if (pkg != null) Db.get().event("DELAY_LEAVE", pkg);
        Launcher.goHome(this);
        finish();
    }

    private void proceed() {
        if (pkg == null) { finish(); return; }
        if (Restrictions.reason(this, pkg) != Restrictions.NONE) {
            Launcher.showBlock(this, pkg);
            finish();
            return;
        }
        Grants.grant(pkg);
        Intent li = getPackageManager().getLaunchIntentForPackage(pkg);
        if (li != null) startActivity(li);
        finish();
    }

    @Override public void onBackPressed() { leave(); }

    @Override
    protected void onDestroy() {
        if (timer != null) timer.cancel();
        super.onDestroy();
    }
}
