package com.unplug.x.kervii.ui;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.unplug.x.kervii.analytics.Analytics;
import com.unplug.x.kervii.analytics.Discipline;
import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.intelligence.Analyzer;
import com.unplug.x.kervii.premium.Entitlements;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class AnalyticsScreen extends Screen {
    private static int period = 7;

    public AnalyticsScreen(Context c) { super(c); }

    @Override
    public void onShow() {
        super.onShow();
        Common.refreshAsync(c, new Runnable() { @Override public void run() { rebuild(); } });
    }

    private TextView seg(String t, final int p) {
        TextView ch = UI.chip(c, t, period == p, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (p == 30 && !Entitlements.has(Entitlements.Feature.ADVANCED_HISTORY)) { UI.toast(c, "30-day history is a premium feature."); return; }
                period = p; rebuild();
            }
        });
        return ch;
    }

    @Override
    protected void build() {
        col.addView(UI.mono(c, "ANALYTICS", 20, UI.TEXT));
        col.addView(UI.gap(c, 8));

        LinearLayout seg = UI.hbox(c);
        int[] ps = {1, 7, 30};
        String[] pn = {"Today", "7 days", "30 days"};
        for (int i = 0; i < 3; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.rightMargin = UI.dp(c, 6);
            seg.addView(seg(pn[i], ps[i]), lp);
        }
        UI.add(col, seg);

        Analytics.Summary s = Analytics.summary(c, period);
        List<Analyzer.Insight> insights = Analyzer.analyze(c);

        // summary + chart
        LinearLayout sum = UI.card(c);
        sum.addView(UI.tv(c, "SCREEN TIME (MEASURED)", 11, UI.MUTED, true));
        sum.addView(UI.mono(c, Util.dur(s.totalMs), 32, UI.TEXT));
        sum.addView(UI.tv(c, s.daysWithData == 0 ? "No recorded data yet."
                : "Avg " + Util.dur(s.avgMs) + " per day over " + s.daysWithData + " recorded day" + (s.daysWithData == 1 ? "" : "s")
                + (period > s.daysWithData ? " (history starts when UNPLUG X first ran)" : ""), 12, UI.MUTED, false));
        sum.addView(UI.gap(c, 8));
        if (period > 1) {
            BarChartView chart = new BarChartView(c);
            long max = 0;
            for (long v : s.series) max = Math.max(max, v);
            chart.set(s.series, s.labels, s.series.length - 1, Util.dur(max));
            UI.addTight(sum, chart);
        }
        UI.add(col, sum);

        // top apps
        if (!s.top.isEmpty()) {
            LinearLayout top = UI.card(c);
            top.addView(UI.tv(c, "MOST USED", 11, UI.MUTED, true));
            long max = s.top.get(0).ms;
            for (Analytics.AppUse a : s.top) {
                top.addView(UI.gap(c, 8));
                LinearLayout r = UI.hbox(c);
                r.addView(UI.icon(c, a.pkg, 26));
                LinearLayout m = UI.vbox(c);
                m.setPadding(UI.dp(c, 10), 0, UI.dp(c, 8), 0);
                m.addView(UI.tv(c, Util.label(c, a.pkg), 13, UI.TEXT, false));
                LinearLayout bar = UI.hbox(c);
                View fill = new View(c);
                fill.setBackground(UI.box(c, UI.ACCENT, 0, 3));
                bar.addView(fill, new LinearLayout.LayoutParams(0, UI.dp(c, 4), Math.max(1, a.ms * 100f / max)));
                bar.addView(new View(c), new LinearLayout.LayoutParams(0, UI.dp(c, 4), Math.max(1, 100f - a.ms * 100f / max)));
                m.addView(bar);
                r.addView(m, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                r.addView(UI.mono(c, Util.dur(a.ms), 12, UI.MUTED));
                top.addView(r);
            }
            UI.add(col, top);
        }

        // metrics
        LinearLayout met = UI.card(c);
        met.addView(UI.tv(c, "METRICS", 11, UI.MUTED, true));
        met.addView(UI.gap(c, 6));
        line(met, "App openings (measured)", String.valueOf(s.opens));
        line(met, "Restricted-app usage (measured)", Util.dur(s.restrictedMs));
        line(met, "Focus sessions", s.focusN + (s.focusN > 0 ? "  (" + Math.round(s.focusDone * 100.0 / s.focusN) + "% completed)" : ""));
        line(met, "Focus time completed", Util.dur(s.focusMs));
        line(met, "Detox sessions completed", s.detoxDone + "  (" + Util.dur(s.detoxMs) + ")");
        line(met, "Times blocked", String.valueOf(s.blocks));
        line(met, "Left during opening delay", String.valueOf(s.delayLeaves));
        line(met, "Time saved (ESTIMATED)", "~" + Util.dur(s.savedMs));
        met.addView(UI.tv(c, "Estimate: each blocked or abandoned opening is assumed to last that app's average measured session.", 11, UI.MUTED, false));
        UI.add(col, met);

        // distraction insights
        col.addView(UI.h(c, "Distraction detection"));
        if (!Entitlements.has(Entitlements.Feature.ADVANCED_DETECTION)) {
            col.addView(UI.tv(c, "Advanced detection is a premium feature.", 12, UI.MUTED, false));
        } else if (insights.isEmpty()) {
            col.addView(UI.tv(c, "Not enough measured usage yet. Apps need at least 10 minutes of recorded use in the last 7 days.", 12, UI.MUTED, false));
        } else {
            int n = 0;
            for (final Analyzer.Insight in : insights) {
                if (n++ >= 6) break;
                col.addView(insight(in));
            }
        }

        // peak hours + smart scheduling
        Set<String> focusSet = new HashSet<>();
        for (Analyzer.Insight in : insights) if (in.distracting) focusSet.add(in.pkg);
        if (focusSet.isEmpty()) focusSet = Db.get().targetSet();
        long[] hours = Analytics.hourly(focusSet, 7);
        long total = 0;
        for (long v : hours) total += v;
        LinearLayout ph = UI.card(c);
        ph.addView(UI.tv(c, "WHEN YOU GET DISTRACTED (7 DAYS, MEASURED)", 11, UI.MUTED, true));
        if (total < 20 * 60000L) {
            ph.addView(UI.tv(c, "Not enough data on distracting or restricted apps yet.", 12, UI.MUTED, false));
        } else {
            String[] lb = new String[24];
            long max = 0;
            for (int i = 0; i < 24; i++) { lb[i] = i % 6 == 0 ? String.valueOf(i) : ""; max = Math.max(max, hours[i]); }
            BarChartView bc = new BarChartView(c);
            bc.set(hours, lb, -1, Util.dur(max));
            UI.addTight(ph, bc);
            int bestStart = 0;
            long best = -1;
            for (int h = 0; h < 24; h++) {
                long v = hours[h] + hours[(h + 1) % 24];
                if (v > best) { best = v; bestStart = h; }
            }
            final int bs = bestStart;
            ph.addView(UI.gap(c, 6));
            ph.addView(UI.tv(c, String.format(Locale.US, "Peak window %02d:00–%02d:00 holds %d%% of this usage.", bs, (bs + 2) % 24, Math.round(best * 100.0 / total)), 13, UI.TEXT, false));
            if (Entitlements.has(Entitlements.Feature.SMART_SCHEDULING)) {
                ph.addView(UI.tv(c, "Suggestion: schedule a detox for that window. Nothing is added until you confirm.", 12, UI.MUTED, false));
                ph.addView(UI.gap(c, 8));
                UI.addTight(ph, UI.btn(c, "Review and add schedule", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Db.Schedule sc = new Db.Schedule();
                        sc.name = "Distraction window";
                        sc.startMin = bs * 60;
                        sc.endMin = ((bs + 2) % 24) * 60;
                        ScheduleDialog.show(c, sc, null);
                    }
                }));
            }
        }
        int af = Analytics.avgFocusMinutes();
        ph.addView(UI.gap(c, 8));
        ph.addView(UI.tv(c, af > 0 ? "Recommended focus length: " + af + " min (your average completed session)."
                : "Recommended focus length: 25 min until you have completed sessions.", 12, UI.MUTED, false));
        UI.add(col, ph);

        // discipline
        Discipline.Score ds = Discipline.compute();
        LinearLayout dc = UI.card(c);
        dc.addView(UI.tv(c, "DISCIPLINE SCORE · 7 DAYS", 11, UI.MUTED, true));
        dc.addView(UI.mono(c, ds.total + " / 100", 32, ds.total >= 60 ? UI.OK : UI.TEXT));
        if (Entitlements.has(Entitlements.Feature.DISCIPLINE_INSIGHTS)) {
            for (int i = 0; i < 5; i++) {
                dc.addView(UI.gap(c, 8));
                LinearLayout r = UI.hbox(c);
                r.addView(UI.tv(c, ds.names[i], 13, UI.TEXT, true), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                r.addView(UI.mono(c, ds.pts[i] + "/" + ds.max[i], 13, UI.ACCENT));
                dc.addView(r);
                dc.addView(UI.tv(c, ds.notes[i], 11, UI.MUTED, false));
            }
        }
        UI.add(col, dc);

        // weekly summary
        Analytics.Summary w = Analytics.summary(c, 7);
        StringBuilder sb = new StringBuilder();
        sb.append("Last 7 days: average ").append(Util.dur(w.avgMs)).append(" per day (measured). ");
        sb.append(w.focusDone).append(" focus session").append(w.focusDone == 1 ? "" : "s").append(" completed (").append(Util.dur(w.focusMs)).append("). ");
        sb.append(w.detoxDone).append(" detox completed. Blocked ").append(w.blocks).append(" time").append(w.blocks == 1 ? "" : "s").append(". ");
        if (!insights.isEmpty()) sb.append("Most distracting app: ").append(insights.get(0).label).append(" (score ").append(insights.get(0).score).append("). ");
        sb.append("Discipline score ").append(ds.total).append("/100.");
        LinearLayout wk = UI.card(c);
        wk.addView(UI.tv(c, "WEEKLY SUMMARY", 11, UI.MUTED, true));
        wk.addView(UI.tv(c, sb.toString(), 13, UI.TEXT, false));
        UI.add(col, wk);
    }

    private void line(LinearLayout p, String a, String b) {
        LinearLayout r = UI.hbox(c);
        r.setPadding(0, UI.dp(c, 4), 0, UI.dp(c, 4));
        r.addView(UI.tv(c, a, 13, UI.MUTED, false), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        r.addView(UI.mono(c, b, 13, UI.TEXT));
        p.addView(r);
    }

    private View insight(final Analyzer.Insight in) {
        final Db db = Db.get();
        LinearLayout card = UI.card(c);
        LinearLayout head = UI.hbox(c);
        head.addView(UI.icon(c, in.pkg, 30));
        LinearLayout t = UI.vbox(c);
        t.setPadding(UI.dp(c, 10), 0, UI.dp(c, 8), 0);
        t.addView(UI.tv(c, in.label, 14, UI.TEXT, true));
        t.addView(UI.tv(c, in.cat + (in.distracting ? "  ·  distracting" : "  ·  not flagged"), 11, in.distracting ? UI.WARN : UI.MUTED, false));
        head.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(UI.mono(c, String.valueOf(in.score), 20, in.distracting ? UI.WARN : UI.TEXT));
        card.addView(head);
        card.addView(UI.gap(c, 6));
        for (String r : in.reasons) card.addView(UI.tv(c, "• " + r, 11, UI.MUTED, false));
        if (in.distracting) {
            card.addView(UI.gap(c, 4));
            card.addView(UI.tv(c, "Suggested limit: " + in.recLimitMin + " min/day (60% of your average).", 12, UI.TEXT, false));
        }
        card.addView(UI.gap(c, 8));
        LinearLayout b = UI.hbox(c);
        Db.Rule rule = db.rule(in.pkg);
        if (!rule.restricted) {
            TextView add = UI.btn(c, "Add to allowance", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Db.Rule r = db.rule(in.pkg); r.restricted = true; db.saveRule(r); rebuild();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.rightMargin = UI.dp(c, 8);
            b.addView(add, lp);
        }
        TextView fix = UI.btn(c, in.distracting ? "Not distracting" : "Mark distracting", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Db.Rule r = db.rule(in.pkg); r.distract = in.distracting ? 2 : 1; db.saveRule(r); rebuild();
            }
        });
        b.addView(fix, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UI.dp(c, 12);
        card.setLayoutParams(lp);
        return card;
    }
}
