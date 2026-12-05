package com.unplug.x.kervii.analytics;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;

import java.util.Map;
import java.util.Set;

/**
 * Discipline score (0-100) over the last 7 days. Built only from behaviour:
 * completed focus, completed detox, staying inside your daily budget on restricted apps,
 * reducing that usage versus the previous week, and consistency. Opening the app earns nothing.
 */
public final class Discipline {

    public static final class Score {
        public int total;
        public String[] names = {"Focus", "Detox", "Budget adherence", "Reduction", "Consistency"};
        public int[] pts = new int[5];
        public int[] max = {20, 15, 20, 20, 25};
        public String[] notes = new String[5];
    }

    public static Score compute() {
        Score s = new Score();
        long from7 = Util.dayStart(6);
        String d7 = Util.day(from7), d8 = Util.day(Util.dayStart(7)), d14 = Util.day(Util.dayStart(13));

        long[] f = Analytics.sessionStats(Db.get().getReadableDatabase(), "focus", from7);
        double focusMinPerDay = f[2] / 60000.0 / 7.0;
        s.pts[0] = (int) Math.round(Math.min(1.0, focusMinPerDay / 45.0) * 20);
        s.notes[0] = Math.round(focusMinPerDay) + " min/day completed (target 45)";

        long[] x = Analytics.sessionStats(Db.get().getReadableDatabase(), "detox", from7);
        s.pts[1] = (int) Math.round(Math.min(1.0, x[1] / 7.0) * 15);
        s.notes[1] = x[1] + " detox sessions completed (target 7/week)";

        Set<String> target = Db.get().targetSet();
        if (target.isEmpty()) {
            s.pts[2] = 0; s.pts[3] = 0;
            s.notes[2] = "Select restricted apps to be scored";
            s.notes[3] = "Select restricted apps to be scored";
        } else {
            Map<String, Long> thisWeek = Analytics.dailyFor(target, d7, null);
            int dataDays = Analytics.daysWithData(d7, Util.day(System.currentTimeMillis() + 86400000L));
            long budget = Prefs.dailyBudgetMin() * 60000L;
            int under = 0;
            for (int i = 0; i < 7; i++) {
                Long v = thisWeek.get(Util.day(Util.dayStart(i)));
                if (v == null || v <= budget) under++;
            }
            if (dataDays == 0) {
                s.pts[2] = 0;
                s.notes[2] = "No measured usage yet";
            } else {
                s.pts[2] = (int) Math.round(under / 7.0 * 20);
                s.notes[2] = under + "/7 days within " + Prefs.dailyBudgetMin() + " min on restricted apps";
            }

            Map<String, Long> prior = Analytics.dailyFor(target, d14, d8);
            int priorDays = Analytics.daysWithData(d14, d8);
            long thisSum = 0, priorSum = 0;
            for (long v : thisWeek.values()) thisSum += v;
            for (long v : prior.values()) priorSum += v;
            if (priorDays < 3 || priorSum == 0) {
                s.pts[3] = 10;
                s.notes[3] = "Neutral until 2 weeks of data exist";
            } else {
                double ratio = thisSum / (double) priorSum;
                s.pts[3] = (int) Math.round(Math.max(0, Math.min(1, (1.2 - ratio) / 0.7)) * 20);
                s.notes[3] = "Restricted-app usage " + (ratio <= 1 ? "down " : "up ") + Math.abs(Math.round((1 - ratio) * 100)) + "% vs last week";
            }
        }

        int active = Analytics.activeDays(from7);
        s.pts[4] = (int) Math.round(active / 7.0 * 25);
        s.notes[4] = active + "/7 days with a completed focus or detox session";

        for (int p : s.pts) s.total += p;
        return s;
    }
}
