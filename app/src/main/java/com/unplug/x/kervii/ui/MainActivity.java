package com.unplug.x.kervii.ui;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.permissions.Perms;
import com.unplug.x.kervii.scheduler.Scheduler;
import com.unplug.x.kervii.services.MonitorService;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout content;
    private Screen[] screens;
    private TextView[] tabs;
    private int current = -1;
    private static final String[] NAMES = {"Home", "Usage", "Focus", "Detox", "Analytics", "Settings"};
    private static final String[] GLYPH = {"⌂", "◔", "◎", "☾", "▥", "⚙"};

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (current >= 0) screens[current].tick();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        screens = new Screen[]{new HomeScreen(this), new UsageScreen(this), new FocusScreen(this),
                new DetoxScreen(this), new AnalyticsScreen(this), new SettingsScreen(this)};

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setFitsSystemWindows(true);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        View line = new View(this);
        line.setBackgroundColor(0x1FFFFFFF);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UI.dp(this, 1)));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(Color.BLACK);
        tabs = new TextView[6];
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(GLYPH[i] + "\n" + NAMES[i]);
            t.setTextSize(10);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, UI.dp(this, 8), 0, UI.dp(this, 8));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { select(idx); }
            });
            tabs[i] = t;
            nav.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        root.addView(nav, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
        select(0);
    }

    private void select(int i) {
        current = i;
        content.removeAllViews();
        content.addView(screens[i].view(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        for (int k = 0; k < tabs.length; k++) tabs[k].setTextColor(k == i ? UI.ACCENT : UI.MUTED);
        screens[i].onShow();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Perms.requestNotifications(this);
        if (Prefs.monitoring() && Perms.usageAccess(this)) MonitorService.start(this);
        Scheduler.rescheduleAll(this);
        Scheduler.reconcile(this);
        if (current >= 0) screens[current].rebuild();
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 1000);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        super.onPause();
    }
}
