package com.hb.gamespace;

import android.app.Application;
import android.content.Intent;

import java.io.PrintWriter;
import java.io.StringWriter;

/** Catches crashes and opens a screen with the error text so it can be screenshotted and fixed. */
public class HBApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        final String proc = Application.getProcessName();
        final boolean inCrashProcess = proc != null && proc.endsWith(":crash");
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                if (!inCrashProcess) {
                    try {
                        StringWriter sw = new StringWriter();
                        e.printStackTrace(new PrintWriter(sw));
                        String trace = sw.toString();
                        if (trace.length() > 7000) trace = trace.substring(0, 7000);
                        Intent i = new Intent(HBApp.this, CrashActivity.class);
                        i.putExtra("trace", trace);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                        Thread.sleep(500L);
                    } catch (Throwable ignored) {
                        // nothing more we can do
                    }
                }
                android.os.Process.killProcess(android.os.Process.myPid());
                System.exit(10);
            }
        });
    }
}
