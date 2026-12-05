package com.unplug.x.kervii.ui;

import android.content.Context;
import android.database.Cursor;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.intelligence.Classifier;
import com.unplug.x.kervii.permissions.Perms;
import com.unplug.x.kervii.usage.Apps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UsageScreen extends Screen {
    private boolean rulesOnly;

    public UsageScreen(Context c) { super(c); }

    @Override
    public void onShow() {
        super.onShow();
        Common.refreshAsync(c, new Runnable() { @Override public void run() { rebuild(); } });
    }

    @Override
    protected void build() {
        col.addView(UI.mono(c, "USAGE", 20, UI.TEXT));
        col.addView(UI.gap(c, 8));
        if (!Perms.usageAccess(c)) {
            LinearLayout b = UI.card(c);
            b.addView(UI.tv(c, "Usage access is off. No usage can be measured.", 14, UI.WARN, true));
            b.addView(UI.gap(c, 8));
            UI.addTight(b, UI.btn(c, "Grant usage access", true, new View.OnClickListener() {
                @Override public void onClick(View v) { Perms.openUsageAccess(c); }
            }));
            UI.add(col, b);
        }

        final Map<String, long[]> today = new HashMap<>();
        Cursor q = Db.get().getReadableDatabase().rawQuery("SELECT pkg,fg_ms,opens FROM usage_daily WHERE day=?", new String[]{Util.day(System.currentTimeMillis())});
        while (q.moveToNext()) today.put(q.getString(0), new long[]{q.getLong(1), q.getLong(2)});
        q.close();

        LinearLayout f = UI.hbox(c);
        TextView all = UI.chip(c, "All apps", !rulesOnly, new View.OnClickListener() {
            @Override public void onClick(View v) { rulesOnly = false; rebuild(); }
        });
        TextView rules = UI.chip(c, "With rules", rulesOnly, new View.OnClickListener() {
            @Override public void onClick(View v) { rulesOnly = true; rebuild(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = UI.dp(c, 8);
        f.addView(all, lp);
        f.addView(rules);
        UI.add(col, f);
        col.addView(UI.tv(c, "Tap an app to set its rules. R = shared allowance, D = opening delay, B = detox/focus block, A = allowlist.", 11, UI.MUTED, false));
        col.addView(UI.gap(c, 10));

        final Map<String, Db.Rule> rm = Db.get().allRules();
        List<String> pk = new ArrayList<>(Apps.launchable(c));
        Collections.sort(pk, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                long x = today.containsKey(a) ? today.get(a)[0] : 0, y = today.containsKey(b) ? today.get(b)[0] : 0;
                if (x != y) return x < y ? 1 : -1;
                return Util.label(c, a).compareToIgnoreCase(Util.label(c, b));
            }
        });
        for (final String pkg : pk) {
            Db.Rule r = rm.get(pkg);
            boolean has = r != null && (r.restricted || r.flagged || r.detox || r.allow);
            if (rulesOnly && !has) continue;
            long[] u = today.get(pkg);
            LinearLayout row = UI.hbox(c);
            row.setPadding(UI.dp(c, 12), UI.dp(c, 10), UI.dp(c, 12), UI.dp(c, 10));
            row.setBackground(UI.box(c, UI.CARD, UI.STROKE, 16));
            row.addView(UI.icon(c, pkg, 38));
            LinearLayout mid = UI.vbox(c);
            mid.setPadding(UI.dp(c, 12), 0, UI.dp(c, 8), 0);
            mid.addView(UI.tv(c, Util.label(c, pkg), 14, UI.TEXT, true));
            mid.addView(UI.tv(c, Classifier.category(c, pkg, r) + (u == null ? "" : "  ·  " + u[1] + " opens"), 11, UI.MUTED, false));
            row.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            LinearLayout right = UI.vbox(c);
            right.setGravity(android.view.Gravity.END);
            right.addView(UI.mono(c, u == null ? "0m" : Util.dur(u[0]), 14, u == null ? UI.MUTED : UI.TEXT));
            StringBuilder fl = new StringBuilder();
            if (r != null) {
                if (r.restricted) fl.append("R ");
                if (r.flagged) fl.append("D ");
                if (r.detox) fl.append("B ");
                if (r.allow) fl.append("A");
            }
            if (fl.length() > 0) right.addView(UI.tv(c, fl.toString().trim(), 11, UI.ACCENT, true));
            row.addView(right);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    AppRuleDialog.show(c, pkg, new Runnable() { @Override public void run() { rebuild(); } });
                }
            });
            UI.add(col, row);
        }
    }
}
