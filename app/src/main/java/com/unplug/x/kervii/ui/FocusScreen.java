package com.unplug.x.kervii.ui;

import android.content.Context;
import android.database.Cursor;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.analytics.Analytics;
import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.focus.FocusManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FocusScreen extends Screen {
    private static int selMin = -1;
    private TextView timer, status;

    public FocusScreen(Context c) { super(c); }

    @Override protected String sig() { return FocusManager.state() + "|" + FocusManager.blocking(); }

    @Override
    protected void build() {
        if (selMin < 0) selMin = Prefs.defFocusMin();
        col.addView(UI.mono(c, "FOCUS", 20, UI.TEXT));
        col.addView(UI.gap(c, 8));

        LinearLayout card = UI.card(c);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        if (FocusManager.state() == 0) {
            final TextView big = UI.mono(c, selMin + " min", 40, UI.TEXT);
            big.setGravity(Gravity.CENTER);
            card.addView(big);
            LinearLayout steps = UI.hbox(c);
            steps.setGravity(Gravity.CENTER);
            steps.addView(UI.btn(c, "−5", false, new View.OnClickListener() {
                @Override public void onClick(View v) { selMin = Math.max(5, selMin - 5); big.setText(selMin + " min"); }
            }));
            steps.addView(UI.gap(c, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UI.dp(c, 12), 1);
            steps.addView(new View(c), lp);
            steps.addView(UI.btn(c, "+5", false, new View.OnClickListener() {
                @Override public void onClick(View v) { selMin = Math.min(180, selMin + 5); big.setText(selMin + " min"); }
            }));
            card.addView(steps);
            card.addView(UI.gap(c, 10));
            LinearLayout presets = UI.hbox(c);
            presets.setGravity(Gravity.CENTER);
            int[] ps = {15, 25, 45, 60};
            for (final int p : ps) {
                TextView ch = UI.chip(c, p + "m", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { selMin = p; big.setText(selMin + " min"); }
                });
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                l.leftMargin = UI.dp(c, 4); l.rightMargin = UI.dp(c, 4);
                presets.addView(ch, l);
            }
            card.addView(presets);
            card.addView(UI.sw(c, "Block my detox-list apps during focus", Prefs.focusBlock(), new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                    if (!on && !Common.allowLoosen(c)) { b.setChecked(true); return; }
                    Prefs.setFocusBlock(on);
                }
            }));
            card.addView(UI.gap(c, 6));
            UI.addTight(card, UI.btn(c, "Start focus", true, new View.OnClickListener() {
                @Override public void onClick(View v) { FocusManager.start(c, selMin, Prefs.focusBlock()); rebuild(); }
            }));
        } else {
            status = UI.tv(c, "", 12, UI.MUTED, false);
            status.setGravity(Gravity.CENTER);
            timer = UI.mono(c, "", 52, UI.TEXT);
            timer.setGravity(Gravity.CENTER);
            card.addView(status);
            card.addView(timer);
            card.addView(UI.gap(c, 12));
            LinearLayout b = UI.hbox(c);
            TextView pr = UI.btn(c, FocusManager.running() ? "Pause" : "Resume", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (FocusManager.running()) FocusManager.pause(); else FocusManager.resume();
                    rebuild();
                }
            });
            TextView fin = UI.btn(c, "Finish", true, new View.OnClickListener() {
                @Override public void onClick(View v) { FocusManager.finish(c, false); rebuild(); }
            });
            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            l1.rightMargin = UI.dp(c, 8);
            b.addView(pr, l1);
            b.addView(fin, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            card.addView(b);
        }
        UI.add(col, card);

        // stats
        long from = Util.dayStart(6);
        long[] s = Analytics.sessionStats(Db.get().getReadableDatabase(), "focus", from);
        LinearLayout st = UI.card(c);
        st.addView(UI.tv(c, "LAST 7 DAYS", 11, UI.MUTED, true));
        st.addView(UI.tv(c, s[0] + " sessions  ·  " + s[1] + " completed" + (s[0] > 0 ? " (" + Math.round(s[1] * 100.0 / s[0]) + "%)" : ""), 14, UI.TEXT, false));
        st.addView(UI.tv(c, Util.dur(s[2]) + " of completed focus time", 12, UI.MUTED, false));
        UI.add(col, st);

        // history
        col.addView(UI.h(c, "History"));
        Cursor q = Db.get().getReadableDatabase().rawQuery(
                "SELECT start,planned_ms,actual_ms,completed FROM sessions WHERE kind='focus' ORDER BY start DESC LIMIT 12", null);
        boolean any = false;
        SimpleDateFormat f = new SimpleDateFormat("EEE d MMM, HH:mm", Locale.US);
        while (q.moveToNext()) {
            any = true;
            LinearLayout r = UI.hbox(c);
            r.setPadding(UI.dp(c, 14), UI.dp(c, 10), UI.dp(c, 14), UI.dp(c, 10));
            r.setBackground(UI.box(c, UI.CARD, UI.STROKE, 14));
            LinearLayout l = UI.vbox(c);
            l.addView(UI.tv(c, f.format(new Date(q.getLong(0))), 13, UI.TEXT, false));
            l.addView(UI.tv(c, "planned " + Util.dur(q.getLong(1)), 11, UI.MUTED, false));
            r.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            boolean done = q.getInt(3) == 1;
            r.addView(UI.mono(c, Util.dur(q.getLong(2)) + (done ? "  ✓" : "  early"), 13, done ? UI.OK : UI.MUTED));
            UI.add(col, r);
        }
        q.close();
        if (!any) col.addView(UI.tv(c, "No focus sessions yet.", 12, UI.MUTED, false));
        update();
    }

    @Override
    protected void update() {
        if (timer == null || FocusManager.state() == 0) return;
        timer.setText(Util.clock(FocusManager.remaining()));
        status.setText(FocusManager.running() ? (FocusManager.blocking() ? "FOCUSING · BLOCKING ON" : "FOCUSING") : "PAUSED");
    }
}
