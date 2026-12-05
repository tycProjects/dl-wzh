package com.unplug.x.kervii.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.permissions.Perms;
import com.unplug.x.kervii.profiles.Profiles;
import com.unplug.x.kervii.scheduler.Scheduler;
import com.unplug.x.kervii.services.MonitorService;

import java.util.List;

public class SettingsScreen extends Screen {
    public SettingsScreen(Context c) { super(c); }

    @Override
    protected String sig() {
        return Perms.usageAccess(c) + "|" + Perms.overlay(c) + "|" + Perms.notifications(c) + "|" + Perms.exactAlarm(c) + "|"
                + Perms.batteryUnrestricted(c) + "|" + Db.get().profiles().size() + "|" + Prefs.activeProfile();
    }

    private void permRow(LinearLayout p, String name, String why, boolean ok, View.OnClickListener grant) {
        LinearLayout r = UI.hbox(c);
        r.setPadding(0, UI.dp(c, 6), 0, UI.dp(c, 6));
        LinearLayout l = UI.vbox(c);
        l.addView(UI.tv(c, name, 14, UI.TEXT, true));
        l.addView(UI.tv(c, why, 11, UI.MUTED, false));
        r.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (ok) r.addView(UI.tv(c, "On", 13, UI.OK, true));
        else {
            TextView b = UI.btn(c, "Grant", true, grant);
            b.setPadding(UI.dp(c, 14), UI.dp(c, 8), UI.dp(c, 14), UI.dp(c, 8));
            r.addView(b);
        }
        p.addView(r);
    }

    private void stepper(LinearLayout p, String label, final int[] val, final int min, final int max, final int step, final java.lang.Runnable save, final String unit) {
        LinearLayout r = UI.hbox(c);
        r.setPadding(0, UI.dp(c, 6), 0, UI.dp(c, 6));
        r.addView(UI.tv(c, label, 14, UI.TEXT, false), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        final TextView v = UI.mono(c, val[0] + " " + unit, 14, UI.ACCENT);
        v.setGravity(Gravity.CENTER);
        TextView minus = UI.chip(c, "−", false, new View.OnClickListener() {
            @Override public void onClick(View x) {
                if (!Common.allowLoosen(c)) return;
                val[0] = Math.max(min, val[0] - step); save.run(); v.setText(val[0] + " " + unit);
            }
        });
        TextView plus = UI.chip(c, "+", false, new View.OnClickListener() {
            @Override public void onClick(View x) {
                if (!Common.allowLoosen(c)) return;
                val[0] = Math.min(max, val[0] + step); save.run(); v.setText(val[0] + " " + unit);
            }
        });
        r.addView(minus);
        r.addView(v, new LinearLayout.LayoutParams(UI.dp(c, 76), LinearLayout.LayoutParams.WRAP_CONTENT));
        r.addView(plus);
        p.addView(r);
    }

    @Override
    protected void build() {
        col.addView(UI.mono(c, "SETTINGS", 20, UI.TEXT));
        col.addView(UI.gap(c, 8));

        LinearLayout perms = UI.card(c);
        perms.addView(UI.tv(c, "PERMISSIONS", 11, UI.MUTED, true));
        permRow(perms, "Usage access", "Required. Measures and detects apps.", Perms.usageAccess(c), new View.OnClickListener() {
            @Override public void onClick(View v) { Perms.openUsageAccess(c); } });
        permRow(perms, "Display over other apps", "Lets the block screen open over a restricted app.", Perms.overlay(c), new View.OnClickListener() {
            @Override public void onClick(View v) { Perms.openOverlay(c); } });
        permRow(perms, "Notifications", "Service status and session alerts.", Perms.notifications(c), new View.OnClickListener() {
            @Override public void onClick(View v) { if (c instanceof android.app.Activity) Perms.requestNotifications((android.app.Activity) c); } });
        permRow(perms, "Exact alarms", "Starts scheduled detox on time.", Perms.exactAlarm(c), new View.OnClickListener() {
            @Override public void onClick(View v) { Perms.openExactAlarm(c); } });
        permRow(perms, "Unrestricted battery", "Keeps the monitor alive on aggressive devices.", Perms.batteryUnrestricted(c), new View.OnClickListener() {
            @Override public void onClick(View v) { Perms.openBattery(c); } });
        UI.add(col, perms);

        LinearLayout rule = UI.card(c);
        rule.addView(UI.tv(c, "RULES", 11, UI.MUTED, true));
        rule.addView(UI.sw(c, "Monitoring and blocking", Prefs.monitoring(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (!on && !Common.allowLoosen(c)) { b.setChecked(true); return; }
                Prefs.setMonitoring(on);
                if (on) MonitorService.start(c); else MonitorService.stop(c);
            }
        }));
        final int[] lim = {Prefs.ruleLimitMin()};
        stepper(rule, "Shared allowance", lim, 1, 120, 1, new Runnable() { @Override public void run() { Prefs.setRuleLimitMin(lim[0]); } }, "min");
        final int[] bud = {Prefs.dailyBudgetMin()};
        stepper(rule, "Daily budget (scoring)", bud, 5, 600, 5, new Runnable() { @Override public void run() { Prefs.setDailyBudgetMin(bud[0]); } }, "min");
        final int[] thr = {Prefs.threshold()};
        stepper(rule, "Distraction threshold", thr, 20, 90, 5, new Runnable() { @Override public void run() { Prefs.setThreshold(thr[0]); } }, "pts");
        UI.add(col, rule);

        col.addView(UI.h(c, "Profiles"));
        List<Db.Profile> ps = Db.get().profiles();
        for (final Db.Profile p : ps) {
            LinearLayout r = UI.hbox(c);
            r.setPadding(UI.dp(c, 14), UI.dp(c, 10), UI.dp(c, 10), UI.dp(c, 10));
            r.setBackground(UI.box(c, UI.CARD, UI.STROKE, 16));
            LinearLayout l = UI.vbox(c);
            l.addView(UI.tv(c, p.name + (Prefs.activeProfile() == p.id ? "  ·  active" : ""), 14, Prefs.activeProfile() == p.id ? UI.ACCENT : UI.TEXT, true));
            l.addView(UI.tv(c, p.limitMin + " min allowance · focus " + p.focusMin + " · detox " + p.detoxMin + (p.allMode ? " · block all" : ""), 11, UI.MUTED, false));
            r.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView ap = UI.chip(c, "Apply", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!Common.allowLoosen(c)) return;
                    Profiles.apply(c, p);
                    UI.toast(c, p.name + " applied");
                    rebuild();
                }
            });
            r.addView(ap);
            if (!p.builtin) {
                TextView del = UI.chip(c, "Delete", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { Db.get().deleteProfile(p.id); rebuild(); }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.leftMargin = UI.dp(c, 6);
                r.addView(del, lp);
            }
            UI.add(col, r);
        }
        UI.add(col, UI.btn(c, "Save current setup as profile", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                final EditText name = new EditText(c);
                name.setInputType(InputType.TYPE_CLASS_TEXT);
                name.setTextColor(UI.TEXT);
                name.setHint("Profile name");
                new AlertDialog.Builder(c).setTitle("Save profile").setView(name)
                        .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                String n = name.getText().toString().trim();
                                if (n.isEmpty()) return;
                                Profiles.saveCurrent(c, n);
                                rebuild();
                            }
                        }).setNegativeButton("Cancel", null).show();
            }
        }));
        col.addView(UI.tv(c, "Built-in profiles pick apps from measured categories the first time you apply them. Review the lists in Usage and Detox afterwards.", 11, UI.MUTED, false));

        col.addView(UI.h(c, "Data"));
        UI.add(col, UI.btn(c, "Reset all data", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!Common.allowLoosen(c)) return;
                new AlertDialog.Builder(c).setTitle("Reset everything?")
                        .setMessage("Deletes recorded usage, sessions and settings on this device. Rules and schedules are kept.")
                        .setPositiveButton("Reset", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                Db.get().wipeHistory();
                                Scheduler.rescheduleAll(c);
                                UI.toast(c, "History reset");
                                rebuild();
                            }
                        }).setNegativeButton("Cancel", null).show();
            }
        }));

        LinearLayout about = UI.card(c);
        about.addView(UI.tv(c, "ABOUT & LIMITS", 11, UI.MUTED, true));
        about.addView(UI.tv(c, "UNPLUG X 1.0.0 · offline, no account, data stays on this device.\n\n"
                + "Honest limits: Android lets you force-stop, uninstall or revoke permissions for any app, including this one, so no ordinary app can make blocking unbreakable. "
                + "Strict mode only removes the easy ways out inside UNPLUG X. History older than a few days exists only from when the app first ran.", 12, UI.MUTED, false));
        UI.add(col, about);
    }
}
