package com.vexora.chat;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.webkit.JavascriptInterface;

public class WebAppBridge {
    private final Context context;

    public WebAppBridge(Context context) {
        this.context = context;
    }

    @JavascriptInterface
    public String getDeviceInfo() {
        return Build.MANUFACTURER + " " + Build.MODEL + " (Android " + Build.VERSION.RELEASE + ")";
    }

    @JavascriptInterface
    public boolean isOnline() {
        return NetworkManager.isNetworkConnected(context);
    }

    @JavascriptInterface
    public void triggerLocalNotification(String title, String body) {
        Intent intent = new Intent(context, NotificationService.class);
        intent.putExtra("title", title);
        intent.putExtra("body", body);
        context.startService(intent);
    }
}
