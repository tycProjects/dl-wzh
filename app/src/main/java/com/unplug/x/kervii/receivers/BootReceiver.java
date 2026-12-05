package com.unplug.x.kervii.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.scheduler.Scheduler;
import com.unplug.x.kervii.services.MonitorService;

/** Restores monitoring, scheduled alarms and any in-progress session after reboot / app update / clock change. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Prefs.init(c);
        Scheduler.rescheduleAll(c);
        Scheduler.reconcile(c);
        if (Prefs.monitoring()) MonitorService.start(c);
    }
}
