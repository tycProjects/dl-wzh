package com.unplug.x.kervii.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.detox.DetoxManager;
import com.unplug.x.kervii.scheduler.Scheduler;

import java.util.List;
import java.util.Set;

public class DetoxScreen extends Screen {
    private static int sel = -1;
    private TextView timer;

    public DetoxScreen(Context c) { super(c); }

    @Override
    protected String sig() {
        StringBuilder b = new StringBuilder();
        b.append(DetoxManager.active()).append('|').append(Prefs.detoxAll()).append('|');
        for (Db.Schedule s : Db.get().schedules())
            b.append(s.id).append(':').append(s.enabled).append(':').append(s.startMin).append(':').append(s.endMin).append(':').append(s.days).append(';');
        b.append(Db.get().detox().size()).append('|').append(Db.get().allow().size());
        return b.toString();
    }

    @Override
    protected void build() {
        if (sel < 0) sel = Prefs.defDetoxMin() / 5 * 5;
        if (sel < 5 || sel > 30) sel = 10;
        col.addView(UI.mono(c, "DETOX", 20, UI.TEXT));
        col.addView(UI.gap(c, 8));

        LinearLayout card = UI.card(c);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        if (DetoxManager.active()) {
            TextView s = UI.tv(c, "DETOX IN PROGRESS", 11, UI.WARN, true);
            s.setGravity(Gravity.CENTER);
            card.addView(s);
            timer = UI.mono(c, "", 52, UI.TEXT);
            timer.setGravity(Gravity.CENTER);
            card.addView(timer);
            String src = DetoxManager.source();
            TextView n = UI.tv(c, (src.isEmpty() ? "" : src + "  ·  ") + "cannot be cancelled", 12, UI.MUTED, false);
            n.setGravity(Gravity.CENTER);
            card.addView(n);
        } else {
            card.addView(UI.tv(c, "START A DETOX", 11, UI.MUTED, true));
            card.addView(UI.gap(c, 8));
            LinearLayout chips = UI.hbox(c);
            for (int m = 5; m <= 30; m += 5) {
                final int mm = m;
                final TextView ch = UI.chip(c, m + "m", m == sel, null);
                ch.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { sel = mm; rebuild(); }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
                lp.rightMargin = UI.dp(c, 4);
                chips.addView(ch, lp);
            }
            card.addView(chips);
            card.addView(UI.gap(c, 12));
            UI.addTight(card, UI.btn(c, "Start " + sel + " min detox", true, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Common.confirmDetox(c, sel, new Runnable() { @Override public void run() { rebuild(); } });
                }
            }));
        }
        UI.add(col, card);

        // what gets blocked
        LinearLayout mode = UI.card(c);
        mode.addView(UI.tv(c, "WHAT GETS BLOCKED", 11, UI.MUTED, true));
        mode.addView(UI.sw(c, "Block everything except the allowlist", Prefs.detoxAll(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (!on && !Common.allowLoosen(c)) { b.setChecked(true); return; }
                Prefs.setDetoxAll(on);
                rebuild();
            }
        }));
        mode.addView(UI.tv(c, Prefs.detoxAll()
                ? "Everything is blocked during detox except your allowlist, calls and system settings."
                : "Only the apps on your block list are blocked during detox and focus.", 12, UI.MUTED, false));
        mode.addView(UI.gap(c, 10));
        UI.addTight(mode, UI.btn(c, "Block list (" + Db.get().detox().size() + " apps)", false, new View.OnClickListener() {
            @Override public void onClick(View v) { edit(true); }
        }));
        mode.addView(UI.gap(c, 8));
        UI.addTight(mode, UI.btn(c, "Allowlist (" + Db.get().allow().size() + " apps)", false, new View.OnClickListener() {
            @Override public void onClick(View v) { edit(false); }
        }));
        UI.add(col, mode);

        // schedules
        col.addView(UI.h(c, "Schedules"));
        col.addView(UI.tv(c, Scheduler.nextText(), 12, UI.MUTED, false));
        col.addView(UI.gap(c, 8));
        List<Db.Schedule> list = Db.get().schedules();
        String[] dn = {"Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"};
        for (final Db.Schedule s : list) {
            LinearLayout r = UI.hbox(c);
            r.setPadding(UI.dp(c, 14), UI.dp(c, 10), UI.dp(c, 8), UI.dp(c, 10));
            r.setBackground(UI.box(c, UI.CARD, UI.STROKE, 16));
            LinearLayout l = UI.vbox(c);
            l.addView(UI.tv(c, s.name, 14, UI.TEXT, true));
            l.addView(UI.mono(c, Util.hhmm(s.startMin) + " → " + Util.hhmm(s.endMin), 13, UI.ACCENT));
            StringBuilder d = new StringBuilder();
            for (int i = 0; i < 7; i++) if ((s.days & (1 << i)) != 0) d.append(dn[i]).append(' ');
            l.addView(UI.tv(c, d.toString().trim(), 11, UI.MUTED, false));
            r.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            final android.widget.Switch sw = UI.sw(c, "", s.enabled, null);
            sw.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean on = sw.isChecked();
                    if (!on && Scheduler.activeEnd(s, System.currentTimeMillis()) > 0) {
                        sw.setChecked(true);
                        UI.toast(c, "Can't switch off a schedule while its detox is running.");
                        return;
                    }
                    s.enabled = on;
                    Db.get().saveSchedule(s);
                    Scheduler.rescheduleAll(c);
                    Scheduler.reconcile(c);
                    rebuild();
                }
            });
            r.addView(sw);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ScheduleDialog.show(c, s, new Runnable() { @Override public void run() { rebuild(); } });
                }
            });
            UI.add(col, r);
        }
        UI.add(col, UI.btn(c, "Add schedule", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                ScheduleDialog.show(c, new Db.Schedule(), new Runnable() { @Override public void run() { rebuild(); } });
            }
        }));
        update();
    }

    private void edit(final boolean blockList) {
        final Set<String> cur = blockList ? Db.get().detox() : Db.get().allow();
        Common.pickApps(c, blockList ? "Block list" : "Allowlist", cur, new Common.Picked() {
            @Override public void picked(Set<String> s) {
                // While locked the list may grow (stricter) for the block list, but never shrink.
                boolean loosening = blockList ? !s.containsAll(cur) : !cur.containsAll(s);
                if (loosening && !Common.allowLoosen(c)) return;
                for (String p : cur) if (!s.contains(p)) set(p, blockList, false);
                for (String p : s) set(p, blockList, true);
                rebuild();
            }
        });
    }

    private void set(String pkg, boolean blockList, boolean on) {
        Db.Rule r = Db.get().rule(pkg);
        if (blockList) r.detox = on; else r.allow = on;
        Db.get().saveRule(r);
    }

    @Override
    protected void update() {
        if (timer != null && DetoxManager.active()) timer.setText(Util.clock(DetoxManager.remaining()));
    }
}
