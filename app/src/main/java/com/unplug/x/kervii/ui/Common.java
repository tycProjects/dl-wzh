package com.unplug.x.kervii.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.database.Cursor;
import android.os.Handler;
import android.os.Looper;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.detox.DetoxManager;
import com.unplug.x.kervii.usage.Apps;
import com.unplug.x.kervii.usage.Snapshotter;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Shared UI helpers: strict-mode guard, async snapshot refresh, confirmations, app picker. */
public final class Common {
    public interface Picked { void picked(Set<String> s); }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void refreshAsync(final Context c, final Runnable done) {
        new Thread(new Runnable() {
            @Override public void run() {
                try { Snapshotter.snapshot(c, 1); } catch (Throwable ignored) { }
                MAIN.post(done);
            }
        }).start();
    }

    public static long todayMs() {
        Cursor q = Db.get().getReadableDatabase().rawQuery("SELECT SUM(fg_ms) FROM usage_daily WHERE day=?", new String[]{Util.day(System.currentTimeMillis())});
        long v = q.moveToFirst() ? q.getLong(0) : 0;
        q.close();
        return v;
    }

    public static int todayOpens() {
        Cursor q = Db.get().getReadableDatabase().rawQuery("SELECT SUM(opens) FROM usage_daily WHERE day=?", new String[]{Util.day(System.currentTimeMillis())});
        int v = q.moveToFirst() ? q.getInt(0) : 0;
        q.close();
        return v;
    }

    /** Returns false (and tells the user) if a lock/detox/limit is active and the change would loosen restrictions. */
    public static boolean allowLoosen(Context c) {
        if (Prefs.strictActive()) {
            UI.toast(c, "Locked. Restrictions can't be loosened until the countdown ends.");
            return false;
        }
        return true;
    }

    public static void confirmDetox(final Context c, final int minutes, final Runnable after) {
        new AlertDialog.Builder(c)
                .setTitle("Start " + minutes + " min detox?")
                .setMessage("Once started it cannot be cancelled. Blocked apps stay unavailable until the countdown ends.")
                .setPositiveButton("Start", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        DetoxManager.start(c, minutes * 60000L, "Manual");
                        after.run();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void pickApps(final Context c, String title, final Set<String> current, final Picked cb) {
        final List<String> pk = Apps.launchable(c);
        String[] names = new String[pk.size()];
        final boolean[] checked = new boolean[pk.size()];
        for (int i = 0; i < pk.size(); i++) {
            names[i] = Util.label(c, pk.get(i));
            checked[i] = current.contains(pk.get(i));
        }
        new AlertDialog.Builder(c)
                .setTitle(title)
                .setMultiChoiceItems(names, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int i, boolean b) { checked[i] = b; }
                })
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Set<String> out = new HashSet<>(current);
                        out.removeAll(pk);
                        for (int i = 0; i < pk.size(); i++) if (checked[i]) out.add(pk.get(i));
                        cb.picked(out);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
