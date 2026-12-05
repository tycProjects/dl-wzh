package com.unplug.x.kervii.intelligence;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Local distraction scoring from measured usage. Every score comes with its reasons. */
public final class Analyzer {

    public static final class Insight {
        public String pkg, label, cat;
        public int score, recLimitMin;
        public boolean distracting, forced;
        public double avgMin, opensPerDay;
        public List<String> reasons = new ArrayList<>();
    }

    public static List<Insight> analyze(Context c) {
        List<Insight> out = new ArrayList<>();
        SQLiteDatabase d = Db.get().getReadableDatabase();
        String from7 = Util.day(Util.dayStart(6));
        String from14 = Util.day(Util.dayStart(13));

        int days = 0;
        Cursor q = d.rawQuery("SELECT COUNT(DISTINCT day) FROM usage_daily WHERE day>=?", new String[]{from7});
        if (q.moveToFirst()) days = q.getInt(0);
        q.close();
        if (days == 0) return out;

        Map<String, Long> prior = new HashMap<>();
        q = d.rawQuery("SELECT pkg,SUM(fg_ms) FROM usage_daily WHERE day>=? AND day<? GROUP BY pkg", new String[]{from14, from7});
        while (q.moveToNext()) prior.put(q.getString(0), q.getLong(1));
        q.close();

        Map<String, Integer> blocks = new HashMap<>();
        long since = Util.dayStart(6);
        q = d.rawQuery("SELECT pkg,COUNT(*) FROM events WHERE type='BLOCK' AND ts>=? AND pkg IS NOT NULL GROUP BY pkg",
                new String[]{String.valueOf(since)});
        while (q.moveToNext()) blocks.put(q.getString(0), q.getInt(1));
        q.close();

        Map<String, Db.Rule> rules = Db.get().allRules();
        q = d.rawQuery("SELECT pkg,SUM(fg_ms),SUM(opens) FROM usage_daily WHERE day>=? GROUP BY pkg", new String[]{from7});
        while (q.moveToNext()) {
            String pkg = q.getString(0);
            long ms = q.getLong(1);
            int opens = q.getInt(2);
            if (ms < 10 * 60000L) continue; // not enough measured usage to judge
            Db.Rule r = rules.get(pkg);
            String cat = Classifier.category(c, pkg, r);
            double w = Classifier.weight(cat);
            double avg = ms / 60000.0 / days;
            double opd = opens / (double) days;

            Insight in = new Insight();
            in.pkg = pkg; in.label = Util.label(c, pkg); in.cat = cat; in.avgMin = avg; in.opensPerDay = opd;
            double raw = Math.min(40, avg / 90.0 * 40) + Math.min(25, opd / 40.0 * 25);
            in.reasons.add("Avg " + Math.round(avg) + " min/day (measured, last 7 days)");
            if (opd >= 1) in.reasons.add("Opened ~" + Math.round(opd) + " times/day");
            Long pr = prior.get(pkg);
            if (pr != null && pr > 30 * 60000L) {
                double ratio = ms / (double) pr;
                if (ratio > 1.2) {
                    raw += Math.min(10, (ratio - 1) * 20);
                    in.reasons.add("Usage up " + Math.round((ratio - 1) * 100) + "% vs previous week");
                }
            }
            Integer b = blocks.get(pkg);
            if (b != null && b > 0) {
                raw += Math.min(15, b * 3);
                in.reasons.add("Hit a restriction " + b + "x this week");
            }
            if (avg > 0 && opd / (avg / 60.0) > 20) {
                raw += 10;
                in.reasons.add("Frequent short checks (more than 20 opens per hour of use)");
            }
            in.reasons.add("Category: " + cat);
            in.score = (int) Math.round(Math.min(100, raw * (0.4 + 0.6 * w)));
            in.distracting = in.score >= Prefs.threshold();
            if (r != null && r.distract == 1) { in.distracting = true; in.forced = true; in.reasons.add("Marked distracting by you"); }
            else if (r != null && r.distract == 2) { in.distracting = false; in.forced = true; in.reasons.add("Marked not distracting by you"); }
            in.recLimitMin = (int) Math.max(10, Math.round(avg * 0.6 / 5.0) * 5);
            out.add(in);
        }
        q.close();
        Collections.sort(out, new Comparator<Insight>() {
            @Override public int compare(Insight a, Insight b) { return b.score - a.score; }
        });
        return out;
    }
}
