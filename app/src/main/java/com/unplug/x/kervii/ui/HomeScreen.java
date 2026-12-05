package com.unplug.x.kervii.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.analytics.Discipline;
import com.unplug.x.kervii.blocking.Restrictions;
import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.TimeLock;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.detox.DetoxManager;
import com.unplug.x.kervii.focus.FocusManager;
import com.unplug.x.kervii.permissions.Perms;
import com.unplug.x.kervii.services.MonitorService;

public class HomeScreen extends Screen {
    private RingView ring;
    private TextView ringStatus, detoxLine, focusLine;

    public HomeScreen(Context c) { super(c); }

    @Override
    public void onShow() {
        super.onShow();
        Common.refreshAsync(c, new Runnable() { @Override public void run() { rebuild(); } });
    }

    @Override
    protected String sig() {
        return Perms.usageAccess(c) + "|" + Perms.overlay(c) + "|" + Restrictions.lockActive() + "|" + Prefs.pending() + "|"
                + DetoxManager.active() + "|" + FocusManager.state() + "|" + Db.get().restricted().size() + "|"
                + Prefs.monitoring() + "|" + (Common.todayMs() / 60000);
    }

    @Override
    protected void build() {
        LinearLayout head = UI.vbox(c);
        head.addView(UI.mono(c, "UNPLUG X", 22, UI.TEXT));
        head.addView(UI.tv(c, "Control your attention. Take back your time.", 12, UI.MUTED, false));
        head.setPadding(UI.dp(c, 4), 0, 0, UI.dp(c, 12));
        UI.addTight(col, head);

        if (!Perms.usageAccess(c)) {
            LinearLayout b = UI.card(c);
            b.setBackground(UI.box(c, 0xFF1A0C0C, 0x55FF6B6B, 20));
            b.addView(UI.tv(c, "Usage access is required", 15, UI.WARN, true));
            b.addView(UI.tv(c, "Without it nothing can be measured or blocked.", 12, UI.MUTED, false));
            b.addView(UI.gap(c, 8));
            UI.addTight(b, UI.btn(c, "Grant usage access", true, new View.OnClickListener() {
                @Override public void onClick(View v) { Perms.openUsageAccess(c); }
            }));
            UI.add(col, b);
        } else if (!Perms.overlay(c)) {
            LinearLayout b = UI.card(c);
            b.addView(UI.tv(c, "Allow display over other apps", 14, UI.TEXT, true));
            b.addView(UI.tv(c, "Recommended: lets the block screen appear reliably over a restricted app.", 12, UI.MUTED, false));
            b.addView(UI.gap(c, 8));
            UI.addTight(b, UI.btn(c, "Open settings", false, new View.OnClickListener() {
                @Override public void onClick(View v) { Perms.openOverlay(c); }
            }));
            UI.add(col, b);
        }

        // Screen time
        LinearLayout st = UI.card(c);
        st.addView(UI.tv(c, "SCREEN TIME TODAY (MEASURED)", 11, UI.MUTED, true));
        st.addView(UI.mono(c, Util.dur(Common.todayMs()), 34, UI.TEXT));
        st.addView(UI.tv(c, Common.todayOpens() + " app openings", 12, UI.MUTED, false));
        UI.add(col, st);

        // 10-minute rule
        LinearLayout rule = UI.card(c);
        rule.addView(UI.tv(c, Prefs.ruleLimitMin() + "-MINUTE RULE", 11, UI.MUTED, true));
        LinearLayout row = UI.hbox(c);
        ring = new RingView(c);
        row.addView(ring, new LinearLayout.LayoutParams(UI.dp(c, 140), UI.dp(c, 140)));
        LinearLayout side = UI.vbox(c);
        side.setPadding(UI.dp(c, 16), 0, 0, 0);
        ringStatus = UI.tv(c, "", 13, UI.TEXT, false);
        side.addView(ringStatus);
        row.addView(side, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        rule.addView(row);
        if (Prefs.pending()) {
            rule.addView(UI.gap(c, 8));
            rule.addView(UI.tv(c, "Choose your detox:", 12, UI.WARN, true));
            LinearLayout chips = UI.hbox(c);
            for (int m = 5; m <= 30; m += 5) {
                final int mm = m;
                TextView ch = UI.chip(c, m + "m", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { Restrictions.startLock(c, mm); rebuild(); }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
                lp.rightMargin = UI.dp(c, 4);
                chips.addView(ch, lp);
            }
            rule.addView(chips);
        }
        UI.add(col, rule);

        // active sessions
        LinearLayout act = UI.card(c);
        act.addView(UI.tv(c, "ACTIVE", 11, UI.MUTED, true));
        detoxLine = UI.tv(c, "", 14, UI.TEXT, false);
        focusLine = UI.tv(c, "", 14, UI.TEXT, false);
        act.addView(UI.gap(c, 4));
        act.addView(detoxLine);
        act.addView(UI.gap(c, 4));
        act.addView(focusLine);
        act.addView(UI.gap(c, 4));
        act.addView(UI.tv(c, "Monitoring: " + (Prefs.monitoring() ? "on" : "off") + "  ·  Restricted apps: " + Db.get().restricted().size(), 12, UI.MUTED, false));
        UI.add(col, act);

        // quick actions
        LinearLayout qa = UI.hbox(c);
        TextView f = UI.btn(c, "Start focus", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (FocusManager.state() != 0) { UI.toast(c, "A focus session is already open."); return; }
                FocusManager.start(c, Prefs.defFocusMin(), Prefs.focusBlock());
                rebuild();
            }
        });
        TextView d = UI.btn(c, "Start detox", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (DetoxManager.active()) { UI.toast(c, "A detox is already running."); return; }
                Common.confirmDetox(c, Prefs.defDetoxMin(), new Runnable() { @Override public void run() { rebuild(); } });
            }
        });
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        l1.rightMargin = UI.dp(c, 8);
        qa.addView(f, l1);
        qa.addView(d, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        UI.add(col, qa);

        // discipline
        Discipline.Score s = Discipline.compute();
        LinearLayout dc = UI.card(c);
        dc.addView(UI.tv(c, "DISCIPLINE SCORE · 7 DAYS", 11, UI.MUTED, true));
        LinearLayout dr = UI.hbox(c);
        dr.addView(UI.mono(c, String.valueOf(s.total), 40, s.total >= 60 ? UI.OK : UI.TEXT));
        TextView of = UI.tv(c, " / 100", 14, UI.MUTED, false);
        of.setGravity(Gravity.BOTTOM);
        dr.addView(of);
        dc.addView(dr);
        dc.addView(UI.tv(c, "Built from completed focus and detox, budget adherence, reduction and consistency. Details in Analytics.", 12, UI.MUTED, false));
        UI.add(col, dc);

        refresh();
    }

    private void refresh() {
        if (ring == null) return;
        long limMs = Prefs.ruleLimitMin() * 60000L;
        if (Restrictions.lockActive()) {
            long rem = Restrictions.lockRemaining(), dur = TimeLock.duration("lock");
            ring.set(dur == 0 ? 0 : rem / (float) dur, Util.clock(rem), "locked", UI.WARN);
            ringStatus.setText("Restricted apps are locked until the countdown ends.");
        } else if (Prefs.pending()) {
            ring.set(1f, "LIMIT", "reached", UI.WARN);
            ringStatus.setText("Allowance used up. Pick a detox length to continue.");
        } else {
            long used = Prefs.poolMs();
            ring.set(used / (float) limMs, Util.clock(Math.max(0, limMs - used)), "left", UI.ACCENT);
            int n = Db.get().restricted().size();
            ringStatus.setText(n == 0 ? "No restricted apps yet. Pick some in Usage."
                    : Util.dur(used) + " used across " + n + " restricted app" + (n == 1 ? "" : "s") + ".");
        }
        detoxLine.setText(DetoxManager.active() ? "Detox: " + Util.clock(DetoxManager.remaining()) + " left" : "Detox: none running");
        String fs = FocusManager.running() ? "Focus: " + Util.clock(FocusManager.remaining()) + " left"
                : FocusManager.paused() ? "Focus: paused at " + Util.clock(FocusManager.remaining()) : "Focus: none running";
        focusLine.setText(fs);
    }

    @Override
    protected void update() { refresh(); }

    /** Make sure the engine runs when this tab is shown. */
    public void ensureService() {
        if (Prefs.monitoring() && Perms.usageAccess(c)) MonitorService.start(c);
    }
}
