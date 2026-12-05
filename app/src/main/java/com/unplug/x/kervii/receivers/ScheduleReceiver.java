package com.unplug.x.kervii.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.detox.DetoxManager;
import com.unplug.x.kervii.notifications.Notif;
import com.unplug.x.kervii.scheduler.Scheduler;
import com.unplug.x.kervii.services.MonitorService;

public class ScheduleReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Prefs.init(c);
        String a = i.getAction();
        if (a == null) return;
        long id = i.getLongExtra("id", 0);
        if (Scheduler.A_START.equals(a)) {
            Scheduler.reconcile(c);
            MonitorService.start(c);
        } else if (Scheduler.A_END.equals(a)) {
            DetoxManager.checkExpiry(c);
        } else if (Scheduler.A_UP.equals(a)) {
            for (Db.Schedule s : Db.get().schedules()) {
                if (s.id == id && s.enabled)
                    Notif.alert(c, 2100 + (int) id, "Detox starting soon",
                            s.name + " begins at " + Util.hhmm(s.startMin) + ".");
            }
        }
        Scheduler.rescheduleAll(c);
    }
}
