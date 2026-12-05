package com.unplug.x.kervii.profiles;

import android.content.Context;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.intelligence.Classifier;
import com.unplug.x.kervii.usage.Apps;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Routine profiles. Applying one rewrites the rule sets and defaults; nothing is changed silently. */
public final class Profiles {

    public static void applyById(Context c, long id) {
        Db.Profile p = Db.get().profile(id);
        if (p != null) apply(c, p);
    }

    public static void apply(Context c, Db.Profile p) {
        Db db = Db.get();
        Set<String> r = Util.parse(p.restricted), f = Util.parse(p.flagged), d = Util.parse(p.detoxApps), a = Util.parse(p.allow);
        boolean empty = r.isEmpty() && f.isEmpty() && d.isEmpty() && a.isEmpty();
        boolean touchRules = true;
        if (p.builtin && empty) {
            if ("Custom Mode".equals(p.name)) touchRules = false;
            else autoFill(c, p.name, r, f, d, a);
        }
        if (touchRules) {
            Map<String, Db.Rule> existing = db.allRules();
            Set<String> all = new HashSet<>(r);
            all.addAll(f); all.addAll(d); all.addAll(a);
            db.clearFlags();
            List<Db.Rule> save = new ArrayList<>();
            for (String pkg : all) {
                Db.Rule x = existing.containsKey(pkg) ? existing.get(pkg) : new Db.Rule(pkg);
                x.restricted = r.contains(pkg); x.flagged = f.contains(pkg); x.detox = d.contains(pkg); x.allow = a.contains(pkg);
                save.add(x);
            }
            db.saveRules(save);
        }
        Prefs.setRuleLimitMin(p.limitMin);
        Prefs.setDetoxAll(p.allMode);
        Prefs.setFocusBlock(p.focusBlock);
        Prefs.sp().edit().putInt("def_detox_min", p.detoxMin).putInt("def_focus_min", p.focusMin)
                .putLong("active_profile", p.id).apply();
    }

    /** Built-in profiles start empty and pick apps from measured categories the first time they are applied. */
    private static void autoFill(Context c, String name, Set<String> r, Set<String> f, Set<String> d, Set<String> a) {
        Map<String, Db.Rule> rules = Db.get().allRules();
        for (String pkg : Apps.launchable(c)) {
            String cat = Classifier.category(c, pkg, rules.get(pkg));
            boolean social = cat.equals(Classifier.SOCIAL), games = cat.equals(Classifier.GAMES), ent = cat.equals(Classifier.ENTERTAINMENT);
            switch (name) {
                case "Study Mode":
                    if (social || games || ent) { d.add(pkg); f.add(pkg); }
                    if (cat.equals(Classifier.EDUCATION) || cat.equals(Classifier.PRODUCTIVITY)) a.add(pkg);
                    break;
                case "Work Mode":
                    if (social || games || ent) d.add(pkg);
                    if (social) r.add(pkg);
                    if (cat.equals(Classifier.PRODUCTIVITY) || cat.equals(Classifier.COMMUNICATION)) a.add(pkg);
                    break;
                case "Sleep Mode":
                    if (cat.equals(Classifier.COMMUNICATION)) a.add(pkg);
                    break;
                case "Gym Mode":
                    if (social || games) d.add(pkg);
                    break;
                case "Personal Mode":
                    if (social || games || ent) { r.add(pkg); f.add(pkg); }
                    break;
                default:
                    break;
            }
        }
    }

    /** Stores the current rule sets and defaults as a new custom profile. Returns its id. */
    public static long saveCurrent(Context c, String name) {
        Db db = Db.get();
        Db.Profile p = new Db.Profile();
        p.name = name; p.builtin = false;
        p.limitMin = Prefs.ruleLimitMin(); p.detoxMin = Prefs.defDetoxMin(); p.focusMin = Prefs.defFocusMin();
        p.focusBlock = Prefs.focusBlock(); p.allMode = Prefs.detoxAll();
        p.restricted = Util.csv(db.restricted()); p.flagged = Util.csv(db.flagged());
        p.detoxApps = Util.csv(db.detox()); p.allow = Util.csv(db.allow());
        return db.saveProfile(p);
    }
}
