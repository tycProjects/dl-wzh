package com.unplug.x.kervii.core;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Local SQLite storage. Plain framework SQLite, no ORM, no annotation processing. */
public final class Db extends SQLiteOpenHelper {

    public static class Rule {
        public String pkg;
        public boolean restricted, flagged, detox, allow;
        public String cat = "";
        public int distract; // 0 auto, 1 always distracting, 2 never distracting
        public Rule(String p) { pkg = p; }
    }

    public static class Schedule {
        public long id;
        public String name = "Detox";
        public int startMin = 22 * 60, endMin = 7 * 60, days = 127; // bit0 = Monday
        public boolean enabled = true;
        public long profile = 0;
    }

    public static class Profile {
        public long id;
        public String name = "";
        public boolean builtin, focusBlock, allMode;
        public int limitMin = 10, detoxMin = 10, focusMin = 25;
        public String restricted = "", flagged = "", detoxApps = "", allow = "";
    }

    private static Db inst;
    private static volatile Set<String> cR = new HashSet<>(), cF = new HashSet<>(), cD = new HashSet<>(), cA = new HashSet<>();
    private static volatile boolean loaded;

    public static synchronized Db get() {
        if (inst == null) inst = new Db(App.ctx());
        return inst;
    }

    private Db(Context c) { super(c, "unplugx.db", null, 1); }

    @Override
    public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE rules(pkg TEXT PRIMARY KEY,restricted INTEGER DEFAULT 0,flagged INTEGER DEFAULT 0,detox INTEGER DEFAULT 0,allow INTEGER DEFAULT 0,cat TEXT DEFAULT '',distract INTEGER DEFAULT 0)");
        d.execSQL("CREATE TABLE usage_daily(day TEXT,pkg TEXT,fg_ms INTEGER,opens INTEGER,PRIMARY KEY(day,pkg))");
        d.execSQL("CREATE TABLE usage_hour(day TEXT,hour INTEGER,pkg TEXT,fg_ms INTEGER,PRIMARY KEY(day,hour,pkg))");
        d.execSQL("CREATE TABLE sessions(id INTEGER PRIMARY KEY AUTOINCREMENT,kind TEXT,start INTEGER,planned_ms INTEGER,actual_ms INTEGER,completed INTEGER,meta TEXT)");
        d.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT,ts INTEGER,type TEXT,pkg TEXT)");
        d.execSQL("CREATE INDEX ev_ts ON events(ts)");
        d.execSQL("CREATE TABLE schedules(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT,start_min INTEGER,end_min INTEGER,days INTEGER,enabled INTEGER,profile INTEGER)");
        d.execSQL("CREATE TABLE profiles(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT,builtin INTEGER,limit_min INTEGER,detox_min INTEGER,focus_min INTEGER,focus_block INTEGER,all_mode INTEGER,restricted TEXT,flagged TEXT,detox_apps TEXT,allow TEXT)");
        seed(d, "Study Mode", 10, 25, 45, 1, 0);
        seed(d, "Work Mode", 10, 15, 50, 1, 0);
        seed(d, "Sleep Mode", 10, 30, 25, 0, 1);
        seed(d, "Gym Mode", 10, 10, 25, 0, 0);
        seed(d, "Personal Mode", 10, 10, 25, 0, 0);
        seed(d, "Custom Mode", 10, 10, 25, 1, 0);
    }

    private void seed(SQLiteDatabase d, String name, int lim, int detox, int focus, int fb, int all) {
        ContentValues v = new ContentValues();
        v.put("name", name); v.put("builtin", 1); v.put("limit_min", lim); v.put("detox_min", detox);
        v.put("focus_min", focus); v.put("focus_block", fb); v.put("all_mode", all);
        v.put("restricted", ""); v.put("flagged", ""); v.put("detox_apps", ""); v.put("allow", "");
        d.insert("profiles", null, v);
    }

    @Override
    public void onUpgrade(SQLiteDatabase d, int o, int n) { }

    // ---------------- rules ----------------
    public synchronized void reload() {
        Set<String> r = new HashSet<>(), f = new HashSet<>(), dx = new HashSet<>(), a = new HashSet<>();
        Cursor q = getReadableDatabase().rawQuery("SELECT pkg,restricted,flagged,detox,allow FROM rules", null);
        while (q.moveToNext()) {
            String p = q.getString(0);
            if (q.getInt(1) == 1) r.add(p);
            if (q.getInt(2) == 1) f.add(p);
            if (q.getInt(3) == 1) dx.add(p);
            if (q.getInt(4) == 1) a.add(p);
        }
        q.close();
        cR = r; cF = f; cD = dx; cA = a;
        loaded = true;
    }

    public Set<String> restricted() { if (!loaded) reload(); return cR; }
    public Set<String> flagged() { if (!loaded) reload(); return cF; }
    public Set<String> detox() { if (!loaded) reload(); return cD; }
    public Set<String> allow() { if (!loaded) reload(); return cA; }

    /** Union of every app the user has put under some restriction. */
    public Set<String> targetSet() {
        Set<String> s = new HashSet<>(restricted());
        s.addAll(flagged());
        s.addAll(detox());
        return s;
    }

    private static ContentValues values(Rule r) {
        ContentValues v = new ContentValues();
        v.put("pkg", r.pkg);
        v.put("restricted", r.restricted ? 1 : 0);
        v.put("flagged", r.flagged ? 1 : 0);
        v.put("detox", r.detox ? 1 : 0);
        v.put("allow", r.allow ? 1 : 0);
        v.put("cat", r.cat == null ? "" : r.cat);
        v.put("distract", r.distract);
        return v;
    }

    private static Rule read(Cursor q) {
        Rule r = new Rule(q.getString(0));
        r.restricted = q.getInt(1) == 1;
        r.flagged = q.getInt(2) == 1;
        r.detox = q.getInt(3) == 1;
        r.allow = q.getInt(4) == 1;
        r.cat = q.getString(5);
        r.distract = q.getInt(6);
        return r;
    }

    public Rule rule(String pkg) {
        Cursor q = getReadableDatabase().rawQuery("SELECT pkg,restricted,flagged,detox,allow,cat,distract FROM rules WHERE pkg=?", new String[]{pkg});
        Rule r = q.moveToFirst() ? read(q) : new Rule(pkg);
        q.close();
        return r;
    }

    public Map<String, Rule> allRules() {
        Map<String, Rule> m = new HashMap<>();
        Cursor q = getReadableDatabase().rawQuery("SELECT pkg,restricted,flagged,detox,allow,cat,distract FROM rules", null);
        while (q.moveToNext()) { Rule r = read(q); m.put(r.pkg, r); }
        q.close();
        return m;
    }

    public void saveRule(Rule r) {
        getWritableDatabase().insertWithOnConflict("rules", null, values(r), SQLiteDatabase.CONFLICT_REPLACE);
        reload();
    }

    public void saveRules(Collection<Rule> rs) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (Rule r : rs) d.insertWithOnConflict("rules", null, values(r), SQLiteDatabase.CONFLICT_REPLACE);
            d.setTransactionSuccessful();
        } finally { d.endTransaction(); }
        reload();
    }

    public void clearFlags() {
        getWritableDatabase().execSQL("UPDATE rules SET restricted=0,flagged=0,detox=0,allow=0");
        reload();
    }

    // ---------------- history ----------------
    public void addSession(String kind, long start, long planned, long actual, boolean completed, String meta) {
        ContentValues v = new ContentValues();
        v.put("kind", kind); v.put("start", start); v.put("planned_ms", planned);
        v.put("actual_ms", actual); v.put("completed", completed ? 1 : 0); v.put("meta", meta);
        getWritableDatabase().insert("sessions", null, v);
    }

    public void event(String type, String pkg) {
        ContentValues v = new ContentValues();
        v.put("ts", System.currentTimeMillis()); v.put("type", type); v.put("pkg", pkg);
        getWritableDatabase().insert("events", null, v);
    }

    /** hours key format: "hour|pkg". */
    public void replaceDay(String day, Map<String, long[]> apps, Map<String, Long> hours) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            d.delete("usage_daily", "day=?", new String[]{day});
            d.delete("usage_hour", "day=?", new String[]{day});
            for (Map.Entry<String, long[]> e : apps.entrySet()) {
                ContentValues v = new ContentValues();
                v.put("day", day); v.put("pkg", e.getKey());
                v.put("fg_ms", e.getValue()[0]); v.put("opens", e.getValue()[1]);
                d.insert("usage_daily", null, v);
            }
            for (Map.Entry<String, Long> e : hours.entrySet()) {
                String[] k = e.getKey().split("\\|", 2);
                ContentValues v = new ContentValues();
                v.put("day", day); v.put("hour", Integer.parseInt(k[0])); v.put("pkg", k[1]); v.put("fg_ms", e.getValue());
                d.insert("usage_hour", null, v);
            }
            d.setTransactionSuccessful();
        } finally { d.endTransaction(); }
    }

    public void wipeHistory() {
        SQLiteDatabase d = getWritableDatabase();
        d.execSQL("DELETE FROM usage_daily");
        d.execSQL("DELETE FROM usage_hour");
        d.execSQL("DELETE FROM sessions");
        d.execSQL("DELETE FROM events");
        Prefs.sp().edit().clear().apply();
    }

    // ---------------- schedules ----------------
    public List<Schedule> schedules() {
        List<Schedule> out = new ArrayList<>();
        Cursor q = getReadableDatabase().rawQuery("SELECT id,name,start_min,end_min,days,enabled,profile FROM schedules ORDER BY start_min", null);
        while (q.moveToNext()) {
            Schedule s = new Schedule();
            s.id = q.getLong(0); s.name = q.getString(1); s.startMin = q.getInt(2); s.endMin = q.getInt(3);
            s.days = q.getInt(4); s.enabled = q.getInt(5) == 1; s.profile = q.getLong(6);
            out.add(s);
        }
        q.close();
        return out;
    }

    public long saveSchedule(Schedule s) {
        ContentValues v = new ContentValues();
        v.put("name", s.name); v.put("start_min", s.startMin); v.put("end_min", s.endMin);
        v.put("days", s.days); v.put("enabled", s.enabled ? 1 : 0); v.put("profile", s.profile);
        if (s.id > 0) {
            getWritableDatabase().update("schedules", v, "id=?", new String[]{String.valueOf(s.id)});
            return s.id;
        }
        return getWritableDatabase().insert("schedules", null, v);
    }

    public void deleteSchedule(long id) {
        getWritableDatabase().delete("schedules", "id=?", new String[]{String.valueOf(id)});
    }

    // ---------------- profiles ----------------
    private static Profile readProfile(Cursor q) {
        Profile p = new Profile();
        p.id = q.getLong(0); p.name = q.getString(1); p.builtin = q.getInt(2) == 1;
        p.limitMin = q.getInt(3); p.detoxMin = q.getInt(4); p.focusMin = q.getInt(5);
        p.focusBlock = q.getInt(6) == 1; p.allMode = q.getInt(7) == 1;
        p.restricted = q.getString(8); p.flagged = q.getString(9); p.detoxApps = q.getString(10); p.allow = q.getString(11);
        return p;
    }

    private static final String PCOLS = "id,name,builtin,limit_min,detox_min,focus_min,focus_block,all_mode,restricted,flagged,detox_apps,allow";

    public List<Profile> profiles() {
        List<Profile> out = new ArrayList<>();
        Cursor q = getReadableDatabase().rawQuery("SELECT " + PCOLS + " FROM profiles ORDER BY builtin DESC,id", null);
        while (q.moveToNext()) out.add(readProfile(q));
        q.close();
        return out;
    }

    public Profile profile(long id) {
        Cursor q = getReadableDatabase().rawQuery("SELECT " + PCOLS + " FROM profiles WHERE id=?", new String[]{String.valueOf(id)});
        Profile p = q.moveToFirst() ? readProfile(q) : null;
        q.close();
        return p;
    }

    public long saveProfile(Profile p) {
        ContentValues v = new ContentValues();
        v.put("name", p.name); v.put("builtin", p.builtin ? 1 : 0); v.put("limit_min", p.limitMin);
        v.put("detox_min", p.detoxMin); v.put("focus_min", p.focusMin); v.put("focus_block", p.focusBlock ? 1 : 0);
        v.put("all_mode", p.allMode ? 1 : 0); v.put("restricted", p.restricted); v.put("flagged", p.flagged);
        v.put("detox_apps", p.detoxApps); v.put("allow", p.allow);
        if (p.id > 0) {
            getWritableDatabase().update("profiles", v, "id=?", new String[]{String.valueOf(p.id)});
            return p.id;
        }
        return getWritableDatabase().insert("profiles", null, v);
    }

    public void deleteProfile(long id) {
        getWritableDatabase().delete("profiles", "id=? AND builtin=0", new String[]{String.valueOf(id)});
    }
}
