package com.lsupra.screenbuff;

import android.app.Activity;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.*;
import android.webkit.*;
import java.util.Locale;
import org.json.JSONObject;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        w.setBackgroundColor(0xFF050305);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF050305));
        getWindow().setStatusBarColor(0xFFEEF0F4);
        getWindow().setNavigationBarColor(0xFFEEF0F4);
        w.setFitsSystemWindows(true);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        w.addJavascriptInterface(new Bridge(), "Android");
        w.loadUrl("file:///android_asset/index.html");
        setContentView(w);
        getSharedPreferences("s", 0).edit().remove("key").apply();
        // Lần trước chưa xác nhận độ phân giải thì khôi phục
        if (!Shell.pending && getSharedPreferences("s", 0).getBoolean("pending", false))
            rikka.shizuku.Shizuku.addBinderReceivedListenerSticky(new rikka.shizuku.Shizuku.OnBinderReceivedListener() {
                @Override public void onBinderReceived() {
                    rikka.shizuku.Shizuku.removeBinderReceivedListener(this);
                    new Thread(() -> Shell.resetRes(getApplicationContext())).start();
                }
            });
    }

    class Bridge {
        @JavascriptInterface public void setStr(String k, String v) {
            getSharedPreferences("s", 0).edit().putString(k, v).apply();
        }
        @JavascriptInterface public boolean cmOn() { return getSharedPreferences("s", 0).getInt("cm", 0) == 1; }
        @JavascriptInterface public String cmStatus() {
            if (CommentService.instance == null) return "Chưa bật quyền Trợ năng";
            String box = CommentService.seenBox ? "Đã thấy khung chat" : "Chưa thấy khung chat";
            return CommentService.last.isEmpty() ? box : box + "\nĐọc gần nhất: " + CommentService.last;
        }
        @JavascriptInterface public void cmAccess() {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
        @JavascriptInterface public void cmTest() {
            runOnUiThread(() -> {
                if (CommentService.instance != null) CommentService.instance.speak("Xin chào, đây là giọng đọc comment");
            });
        }
        @JavascriptInterface public boolean allowed() { return Settings.canDrawOverlays(MainActivity.this); }
        @JavascriptInterface public String state() { return OverlayService.active; }
        @JavascriptInterface public void grant() {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        }
        @JavascriptInterface public void send(String a, String text) {
            if (!allowed()) return;
            startForegroundService(new Intent(MainActivity.this, OverlayService.class)
                    .setAction(a).putExtra("text", text));
        }
        @JavascriptInterface public void set(String key, int v) {
            getSharedPreferences("s", 0).edit().putInt(key, v).apply();
        }
        @JavascriptInterface public boolean shizuku() { return Shell.ready(); }
        @JavascriptInterface public boolean pending() { return Shell.pending; }
        @JavascriptInterface public void connect() {
            runOnUiThread(() -> {
                try { rikka.shizuku.Shizuku.requestPermission(1); }
                catch (Exception e) {
                    android.widget.Toast.makeText(MainActivity.this, "Hãy mở Shizuku và bấm Start", 1).show();
                }
            });
        }
        @JavascriptInterface public String hz(int n) { return Shell.hz(n); }
        @JavascriptInterface public String res(int w, int h, int d) { return Shell.setRes(MainActivity.this, w, h, d); }
        @JavascriptInterface public void keep() { Shell.keep(MainActivity.this); }
        @JavascriptInterface public String reset() { return Shell.resetRes(MainActivity.this); }
        @JavascriptInterface public void stopAll() {
            stopService(new Intent(MainActivity.this, OverlayService.class));
        }
        @JavascriptInterface public String info() throws org.json.JSONException {
        Display d = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        Display.Mode m = d.getMode();
        DisplayMetrics dm = new DisplayMetrics();
        d.getRealMetrics(dm);
        int w = Math.min(m.getPhysicalWidth(), m.getPhysicalHeight());
        int h = Math.max(m.getPhysicalWidth(), m.getPhysicalHeight());
        float r = h * 9f / w;
        String type = r < 14 ? "Gập / Tablet" : r <= 16.5f ? "Cổ điển" : r <= 18.5f ? "Dài vừa" : "Tràn viền dài";
        String screen = Build.MANUFACTURER + " " + Build.MODEL + "\nAndroid " + Build.VERSION.RELEASE
                + "\nĐộ phân giải: " + w + " x " + h
                + String.format(Locale.US, "\nTỉ lệ màn: %.1f:9 (%s)", r, type)
                + "\nDPI: " + dm.densityDpi;
        StringBuilder s = new StringBuilder(String.format(Locale.US, "Hz hiện tại: %.0f", m.getRefreshRate()));
        for (Display.Mode x : d.getSupportedModes())
            s.append(String.format(Locale.US, "\n• %dx%d @ %.0f Hz",
                    x.getPhysicalWidth(), x.getPhysicalHeight(), x.getRefreshRate()));
        return new JSONObject().put("screen", screen).put("modes", s.toString()).toString();
        }
    }
}
