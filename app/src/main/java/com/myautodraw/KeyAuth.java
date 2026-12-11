package com.myautodraw;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * He thong key cua app.
 *
 *  - Key duoc tao tren web admin, co: so ngay + so thiet bi.
 *  - Moi lan dang nhap app se hoi server:
 *      key con ton tai? dang bat? con han? thiet bi nay da dung chua?
 *      - chua dung va con slot  -> ghi nhan thiet bi, cho vao
 *      - chua dung va het slot  -> bao "da du thiet bi", khong cho vao
 *  - ADMIN_KEY: key vinh vien, khong can server.
 */
public final class KeyAuth {

    /** Trang lay key mien phi. */
    public static final String GETKEY_URL = "https://khuy-keys-7m4q.web.zaka.live/getkey/";

    private static final String BASE = "https://khuy-keys-7m4q.web.zaka.live";

    /** Key admin - dung mai mai. */
    private static final String ADMIN_KEY =
            "5f8e2c1a9d0b4f7a6c3e8d2b1a9f0e4c5b7a8d2e1f9c0b4a7d6e5f8b9a0c1d2e3f4a";

    private static final String PREFS = "autodraw_prefs";
    private static final String PREF_DEVICE = "device_id";

    private static final int TIMEOUT = 12000;

    public interface Callback {
        void onResult(boolean ok, String message);
    }

    private KeyAuth() {}

    /* ============================================================ */

    public static void verify(final Context ctx, final String rawKey, final Callback cb) {
        final Handler ui = new Handler(Looper.getMainLooper());

        if (rawKey == null || rawKey.trim().length() == 0) {
            ui.post(new Runnable() {
                @Override public void run() { cb.onResult(false, "Vui lòng nhập key!"); }
            });
            return;
        }

        final String key = rawKey.trim().replace(" ", "").toUpperCase(Locale.US);

        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok;
                String msg;
                try {
                    if (key.equals(ADMIN_KEY)) {
                        ok = true;
                        msg = "Key ADMIN · hợp lệ vĩnh viễn";
                    } else {
                        Result r = onlineCheck(ctx, key);
                        ok = r.ok;
                        msg = r.msg;
                    }
                } catch (Exception e) {
                    ok = false;
                    msg = "Không kết nối được server. Kiểm tra mạng (4G/WiFi) rồi thử lại!";
                }
                final boolean fok = ok;
                final String fmsg = msg;
                ui.post(new Runnable() {
                    @Override public void run() { cb.onResult(fok, fmsg); }
                });
            }
        }).start();
    }

    /* ============================================================ */

    private static class Result {
        boolean ok;
        String msg;
        Result(boolean ok, String msg) { this.ok = ok; this.msg = msg; }
    }

    private static Result onlineCheck(Context ctx, String key) throws Exception {
        String dev = deviceId(ctx);

        // 1) key co ton tai khong
        String f = enc("(key='" + key + "')");
        JSONObject kl = getJson(BASE + "/api/collections/keys/records?perPage=1&filter=" + f);
        JSONArray items = kl.optJSONArray("items");
        if (items == null || items.length() == 0) {
            return new Result(false, "Key không tồn tại! Bấm GETKEY để lấy key mới.");
        }
        JSONObject rec = items.getJSONObject(0);

        String status = rec.optString("status", "active");
        if (!"active".equals(status)) {
            return new Result(false, "Key đã bị khoá. Liên hệ admin!");
        }

        long expires = (long) rec.optDouble("expires", 0);
        long left = expires - System.currentTimeMillis();
        if (left <= 0) {
            return new Result(false, "Key đã hết hạn! Bấm GETKEY lấy key mới.");
        }

        int max = rec.optInt("maxDevices", 1);
        if (max < 1) max = 1;

        // 2) thiet bi nay da dung key chua
        JSONObject dl = getJson(BASE + "/api/collections/devices/records?perPage=500&filter=" + f);
        JSONArray ditems = dl.optJSONArray("items");
        boolean found = false;
        int used = 0;
        if (ditems != null) {
            used = ditems.length();
            for (int i = 0; i < ditems.length(); i++) {
                if (dev.equals(ditems.getJSONObject(i).optString("deviceId"))) {
                    found = true;
                    break;
                }
            }
        }

        if (!found) {
            if (used >= max) {
                return new Result(false, "Key đã dùng đủ " + used + "/" + max
                        + " thiết bị! Mua key mới hoặc nhờ admin reset máy.");
            }
            JSONObject body = new JSONObject();
            body.put("key", key);
            body.put("deviceId", dev);
            body.put("info", deviceInfo());
            postJson(BASE + "/api/collections/devices/records", body.toString());
            used = used + 1;
        }

        long h = left / 3600000L;
        long m = (left % 3600000L) / 60000L;
        String t;
        if (h >= 24) t = (h / 24) + " ngày " + (h % 24) + "h";
        else if (h >= 1) t = h + "h " + m + "p";
        else t = (m < 1 ? "dưới 1 phút" : m + " phút");

        return new Result(true, "Key hợp lệ · còn " + t + " · " + used + "/" + max + " thiết bị");
    }

    /* ============================================================ */

    /** Ma thiet bi on dinh (16 hex). */
    public static String deviceId(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String d = sp.getString(PREF_DEVICE, null);
        if (d != null && d.length() > 0) return d;

        String raw = "";
        try {
            raw = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.ANDROID_ID);
        } catch (Exception e) {
        }
        if (raw == null) raw = "";
        raw = raw + "|" + Build.MANUFACTURER + "|" + Build.MODEL + "|" + Build.FINGERPRINT;

        String h = sha256Hex(raw);
        if (h == null || h.length() < 16) h = "0000000000000000";
        d = h.substring(0, 16).toUpperCase(Locale.US);
        sp.edit().putString(PREF_DEVICE, d).apply();
        return d;
    }

    private static String deviceInfo() {
        String s = Build.MANUFACTURER + " " + Build.MODEL;
        return s.trim();
    }

    /* ---------------- http ---------------- */

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private static JSONObject getJson(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(TIMEOUT);
        c.setReadTimeout(TIMEOUT);
        c.setRequestMethod("GET");
        c.setRequestProperty("Accept", "application/json");
        try {
            int code = c.getResponseCode();
            InputStream in = (code >= 200 && code < 300) ? c.getInputStream() : c.getErrorStream();
            String body = read(in);
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            return new JSONObject(body);
        } finally {
            c.disconnect();
        }
    }

    private static String postJson(String url, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(TIMEOUT);
        c.setReadTimeout(TIMEOUT);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Accept", "application/json");
        try {
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.flush();
            os.close();
            int code = c.getResponseCode();
            InputStream in = (code >= 200 && code < 300) ? c.getInputStream() : c.getErrorStream();
            String res = read(in);
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            return res;
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        if (in == null) return "";
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        return sb.toString();
    }

    private static String sha256Hex(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) {
                String h = Integer.toHexString(b & 0xff);
                if (h.length() == 1) sb.append('0');
                sb.append(h);
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /* ---------------- getkey ---------------- */

    public static void openGetKey(Context ctx) {
        if (GETKEY_URL == null || GETKEY_URL.length() == 0) {
            Toast.makeText(ctx, "Chức năng GetKey sắp ra mắt!", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(GETKEY_URL));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(ctx, "Không mở được link GetKey", Toast.LENGTH_SHORT).show();
        }
    }
}
