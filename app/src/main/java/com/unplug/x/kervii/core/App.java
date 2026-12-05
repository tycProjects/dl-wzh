package com.unplug.x.kervii.core;

import android.app.Application;
import android.content.Context;

import com.unplug.x.kervii.notifications.Notif;

public class App extends Application {
    private static Context ctx;

    public static Context ctx() { return ctx; }

    @Override
    public void onCreate() {
        super.onCreate();
        ctx = getApplicationContext();
        Prefs.init(ctx);
        Notif.channels(ctx);
    }
}
