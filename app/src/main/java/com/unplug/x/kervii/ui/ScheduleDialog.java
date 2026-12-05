package com.unplug.x.kervii.ui;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.scheduler.Scheduler;

import java.util.List;

/** Create / edit / delete a recurring detox window. */
public final class ScheduleDialog {

    public static void show(final Context c, final Db.Schedule s, final Runnable done) {
        final Db db = Db.get();
        final boolean isNew = s.id == 0;
        LinearLayout box = UI.vbox(c);
        box.setPadding(UI.dp(c, 22), UI.dp(c, 8), UI.dp(c, 22), UI.dp(c, 4));

        final EditText name = new EditText(c);
        name.setText(s.name);
        name.setTextColor(UI.TEXT);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setHint("Name");
        box.addView(name);
        box.addView(UI.gap(c, 8));

        final TextView start = UI.btn(c, "Start  " + Util.hhmm(s.startMin), false, null);
        final TextView end = UI.btn(c, "End  " + Util.hhmm(s.endMin), false, null);
        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new TimePickerDialog(c, new TimePickerDialog.OnTimeSetListener() {
                    @Override public void onTimeSet(TimePicker p, int h, int m) { s.startMin = h * 60 + m; start.setText("Start  " + Util.hhmm(s.startMin)); }
                }, s.startMin / 60, s.startMin % 60, true).show();
            }
        });
        end.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new TimePickerDialog(c, new TimePickerDialog.OnTimeSetListener() {
                    @Override public void onTimeSet(TimePicker p, int h, int m) { s.endMin = h * 60 + m; end.setText("End  " + Util.hhmm(s.endMin)); }
                }, s.endMin / 60, s.endMin % 60, true).show();
            }
        });
        UI.addTight(box, start);
        box.addView(UI.gap(c, 8));
        UI.addTight(box, end);
        box.addView(UI.gap(c, 10));

        LinearLayout days = UI.hbox(c);
        String[] dn = {"M", "T", "W", "T", "F", "S", "S"};
        for (int i = 0; i < 7; i++) {
            final int bit = i;
            final TextView ch = UI.chip(c, dn[i], (s.days & (1 << i)) != 0, null);
            ch.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    s.days ^= (1 << bit);
                    boolean on = (s.days & (1 << bit)) != 0;
                    ch.setBackground(on ? UI.box(c, UI.ACCENT, 0, 20) : UI.box(c, UI.FILL, UI.STROKE, 20));
                    ch.setTextColor(on ? 0xFF000000 : UI.TEXT);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.rightMargin = UI.dp(c, 4);
            days.addView(ch, lp);
        }
        box.addView(days);
        box.addView(UI.gap(c, 10));

        final List<Db.Profile> profiles = db.profiles();
        String cur = "No profile";
        for (Db.Profile p : profiles) if (p.id == s.profile) cur = p.name;
        final TextView prof = UI.btn(c, "Profile: " + cur, false, null);
        prof.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String[] items = new String[profiles.size() + 1];
                items[0] = "No profile";
                for (int i = 0; i < profiles.size(); i++) items[i + 1] = profiles.get(i).name;
                new AlertDialog.Builder(c).setTitle("Apply profile at start").setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        s.profile = which == 0 ? 0 : profiles.get(which - 1).id;
                        prof.setText("Profile: " + items[which]);
                    }
                }).show();
            }
        });
        UI.addTight(box, prof);

        AlertDialog.Builder b = new AlertDialog.Builder(c).setTitle(isNew ? "New schedule" : "Edit schedule").setView(box)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (s.days == 0) { UI.toast(c, "Pick at least one day."); return; }
                        if (s.startMin == s.endMin) { UI.toast(c, "Start and end must differ."); return; }
                        String n = name.getText().toString().trim();
                        s.name = n.isEmpty() ? "Detox" : n;
                        db.saveSchedule(s);
                        Scheduler.rescheduleAll(c);
                        Scheduler.reconcile(c);
                        if (done != null) done.run();
                    }
                })
                .setNegativeButton("Cancel", null);
        if (!isNew) b.setNeutralButton("Delete", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                if (Scheduler.activeEnd(s, System.currentTimeMillis()) > 0) { UI.toast(c, "Can't delete a schedule while its detox is running."); return; }
                db.deleteSchedule(s.id);
                Scheduler.rescheduleAll(c);
                if (done != null) done.run();
            }
        });
        b.show();
    }
}
