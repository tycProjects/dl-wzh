package com.unplug.x.kervii.services;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

import com.unplug.x.kervii.blocking.Grants;
import com.unplug.x.kervii.blocking.Launcher;
import com.unplug.x.kervii.blocking.Restrictions;
import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.detox.DetoxManager;
import com.unplug.x.kervii.focus.FocusManager;
import com.unplug.x.kervii.notifications.Notif;
import com.unplug.x.kervii.permissions.Perms;
import com.unplug.x.kervii.scheduler.Scheduler;
import com.unplug.x.kervii.usage.Snapshotter;
import com.unplug.x.kervii.usage.UsageRepo;

/**
 * The engine. A foreground service ticking once per second on its own thread:
 * detects the foreground app, accumulates the shared allowance, enforces locks/detox/focus blocking,
 * triggers the opening delay, finishes timers, and snapshots usage into the database.
 */
public class MonitorService extends Service {
    private HandlerThread ht;
    private Handler h;
    private PowerManager pm;
    private boolean running, primed;
    private String fg, prevFg, lastNotif = "";
    private long lastTick, lastPoll, lastLaunch;
    private int ticks;

    public static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, MonitorService.class));
        } catch (Exception ignored) {
            // Android may refuse a foreground-service start from the background; the app will retry when opened.
        }
    }

    public static void stop(Context c) { c.stopService(new Intent(c, MonitorService.class)); }

    @Override
    public void onCreate() {
        super.onCreate();
        Prefs.init(this);
        Notif.channels(this);
        pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(Notif.ID_SERVICE, Notif.service(this, "Starting…"), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else
            startForeground(Notif.ID_SERVICE, Notif.service(this, "Starting…"));
        ht = new HandlerThread("unplugx-monitor");
        ht.start();
        h = new Handler(ht.getLooper());
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        if (!Prefs.monitoring()) { stopSelf(); return START_NOT_STICKY; }
        if (!running) {
            running = true;
            Scheduler.reconcile(this);
            h.post(tickRunnable);
        }
        return START_STICKY;
    }

    private final Runnable tickRunnable = new Runnable() {
        @Override public void run() {
            try { tick(); } catch (Throwable ignored) { }
            if (running) h.postDelayed(this, 1000);
        }
    };

    private void tick() {
        long nowE = SystemClock.elapsedRealtime();
        long delta = lastTick == 0 ? 1000 : Math.min(nowE - lastTick, 5000);
        lastTick = nowE;

        if (!Prefs.monitoring() && !Prefs.strictActive()) { stopSelf(); return; }

        pollForeground();
        Prefs.rollover();
        Restrictions.tickLock(this);
        DetoxManager.checkExpiry(this);
        FocusManager.tick(this);

        String pkg = fg;
        boolean changed = pkg != null && !pkg.equals(prevFg);
        if (pkg != null && pm.isInteractive() && !Util.isEssential(this, pkg)) handle(pkg, changed, delta);
        prevFg = pkg;

        if (ticks % 60 == 0) Snapshotter.snapshot(this, ticks == 0 ? 8 : 1);
        if (ticks % 3600 == 1800) Scheduler.rescheduleAll(this);
        ticks++;
        updateNotification();
    }

    private void pollForeground() {
        if (!Perms.usageAccess(this)) return;
        long now = System.currentTimeMillis();
        if (!primed) {
            fg = UsageRepo.latestResumed(this, now - 15 * 60000L, now);
            prevFg = fg; // no transition on startup
            lastPoll = now;
            primed = true;
            return;
        }
        String p = UsageRepo.latestResumed(this, lastPoll - 500, now);
        if (p != null) fg = p;
        lastPoll = now;
    }

    private void handle(String pkg, boolean changed, long delta) {
        int r = Restrictions.reason(this, pkg);
        if (r != Restrictions.NONE) {
            if (changed) Db.get().event("BLOCK", pkg);
            launch(pkg, false);
            return;
        }
        Db db = Db.get();
        boolean restricted = db.restricted().contains(pkg);
        if (db.flagged().contains(pkg)) {
            if (Grants.valid(pkg)) Grants.touch(pkg);
            else if (changed) { launch(pkg, true); return; }
            else Grants.grant(pkg); // resumed after screen-off: not a fresh opening
        }
        if (restricted) {
            Prefs.addPool(delta);
            if (Prefs.poolMs() >= Prefs.ruleLimitMin() * 60000L) {
                Restrictions.onLimitReached(this);
                Db.get().event("BLOCK", pkg);
                launch(pkg, false);
            }
        }
    }

    private void launch(String pkg, boolean delay) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastLaunch < 1500) return;
        lastLaunch = now;
        if (delay) Launcher.showDelay(this, pkg);
        else Launcher.showBlock(this, pkg);
    }

    private String statusText() {
        if (!Perms.usageAccess(this)) return "Usage access missing: tap to fix";
        if (Restrictions.lockActive()) return "Locked: " + mins(Restrictions.lockRemaining()) + " left";
        if (Prefs.pending()) return "10-minute limit reached: choose a detox";
        if (DetoxManager.active()) return "Detox: " + mins(DetoxManager.remaining()) + " left";
        if (FocusManager.running()) return "Focus: " + mins(FocusManager.remaining()) + " left";
        if (FocusManager.paused()) return "Focus paused";
        if (Db.get().restricted().isEmpty()) return "Monitoring. No restricted apps yet.";
        return Prefs.ruleLimitMin() + "-min rule: " + Util.dur(Prefs.poolMs()) + " used";
    }

    private static String mins(long ms) { return Math.max(1, (ms + 59999) / 60000) + " min"; }

    private void updateNotification() {
        String t = statusText();
        if (!t.equals(lastNotif)) { lastNotif = t; Notif.updateService(this, t); }
    }

    @Override
    public void onDestroy() {
        running = false;
        if (h != null) h.removeCallbacksAndMessages(null);
        if (ht != null) ht.quitSafely();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
