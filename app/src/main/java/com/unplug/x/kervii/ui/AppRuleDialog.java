package com.unplug.x.kervii.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.intelligence.Classifier;

/** Per-app rules. While locked, rules can be added but never removed. */
public final class AppRuleDialog {

    public static void show(final Context c, final String pkg, final Runnable changed) {
        final Db db = Db.get();
        LinearLayout box = UI.vbox(c);
        box.setPadding(UI.dp(c, 22), UI.dp(c, 8), UI.dp(c, 22), UI.dp(c, 4));

        LinearLayout head = UI.hbox(c);
        head.addView(UI.icon(c, pkg, 40));
        LinearLayout t = UI.vbox(c);
        t.setPadding(UI.dp(c, 12), 0, 0, 0);
        t.addView(UI.tv(c, Util.label(c, pkg), 17, UI.TEXT, true));
        t.addView(UI.tv(c, Classifier.category(c, pkg, db.rule(pkg)), 12, UI.MUTED, false));
        head.addView(t);
        box.addView(head);
        box.addView(UI.gap(c, 8));

        box.addView(toggle(c, db, pkg, "Shared allowance (10-minute rule)", 0));
        box.addView(toggle(c, db, pkg, "10-second opening delay", 1));
        box.addView(toggle(c, db, pkg, "Block during detox and focus", 2));
        box.addView(toggle(c, db, pkg, "Allowlist (stays open in detox-everything mode)", 3));

        final Db.Rule r0 = db.rule(pkg);
        final TextView catBtn = UI.btn(c, "Category: " + (r0.cat.isEmpty() ? "Auto" : r0.cat), false, null);
        catBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String[] items = new String[Classifier.ALL.length + 1];
                items[0] = "Auto";
                System.arraycopy(Classifier.ALL, 0, items, 1, Classifier.ALL.length);
                new AlertDialog.Builder(c).setTitle("Category").setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Db.Rule r = db.rule(pkg);
                        r.cat = which == 0 ? "" : items[which];
                        db.saveRule(r);
                        catBtn.setText("Category: " + items[which]);
                    }
                }).show();
            }
        });
        final String[] dn = {"Auto", "Always distracting", "Never distracting"};
        final TextView disBtn = UI.btn(c, "Distraction: " + dn[r0.distract], false, null);
        disBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Db.Rule r = db.rule(pkg);
                r.distract = (r.distract + 1) % 3;
                db.saveRule(r);
                disBtn.setText("Distraction: " + dn[r.distract]);
            }
        });
        box.addView(UI.gap(c, 6));
        UI.addTight(box, catBtn);
        box.addView(UI.gap(c, 8));
        UI.addTight(box, disBtn);

        new AlertDialog.Builder(c).setView(box).setPositiveButton("Done", null)
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override public void onDismiss(DialogInterface d) { if (changed != null) changed.run(); }
                }).show();
    }

    private static Switch toggle(final Context c, final Db db, final String pkg, String label, final int which) {
        Db.Rule r = db.rule(pkg);
        boolean on = which == 0 ? r.restricted : which == 1 ? r.flagged : which == 2 ? r.detox : r.allow;
        final Switch s = UI.sw(c, label, on, null);
        s.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = s.isChecked();
                if (!now && !Common.allowLoosen(c)) { s.setChecked(true); return; }
                Db.Rule r = db.rule(pkg);
                if (which == 0) r.restricted = now; else if (which == 1) r.flagged = now; else if (which == 2) r.detox = now; else r.allow = now;
                db.saveRule(r);
            }
        });
        return s;
    }
}
