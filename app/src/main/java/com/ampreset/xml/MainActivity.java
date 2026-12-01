package com.ampreset.xml;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

public class MainActivity extends Activity {
    private static final long MAX_BYTES = 5L * 1024L * 1024L;
    private static final int REQ_WRITE = 81;
    private WebView web;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setUserAgentString("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "AMX");
        web.loadDataWithBaseURL("https://app.local/", HTML, "text/html", "UTF-8", null);
        setContentView(web);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    public class Bridge {
        @JavascriptInterface
        public String convert(String link) {
            try {
                if (link == null) return error("Masukkan link preset.");
                String clean = link.trim();
                URI parsed = new URI(clean);
                if (!"https".equalsIgnoreCase(parsed.getScheme()) || !isAllowedHost(parsed.getHost())) {
                    return error("Gunakan link HTTPS alight.link atau alightcreative.com.");
                }

                String page = fetchFollowingRedirects(clean);
                if (page == null) return error("Tidak bisa mengambil halaman. Periksa koneksi atau link.");
                String payload = scrapePayload(page);
                if (payload == null) return error("Data preset tidak ditemukan. Struktur halaman mungkin berubah atau link tidak publik.");

                String xml = decodeXml(payload);
                if (xml == null) return error("Data ditemukan, tetapi format XML tidak dikenali.");

                SavedFile saved = saveXml(xml);
                if (saved == null) return error("Gagal menyimpan file XML.");
                JSONObject result = new JSONObject();
                result.put("status", "ok");
                result.put("name", saved.name);
                result.put("uri", saved.uri.toString());
                result.put("bytes", xml.getBytes(StandardCharsets.UTF_8).length);
                return result.toString();
            } catch (Exception e) {
                return error("Proses gagal: " + e.getClass().getSimpleName());
            }
        }

        @JavascriptInterface
        public void share(String uriText) {
            try {
                Uri uri = Uri.parse(uriText);
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("application/xml");
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> startActivity(Intent.createChooser(send, "Bagikan file XML")));
            } catch (Exception e) {
                toast("Tidak bisa membuka menu berbagi.");
            }
        }

        @JavascriptInterface
        public void toast(String message) {
            MainActivity.this.runOnUiThread(() ->
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show());
        }

        private String error(String message) {
            try {
                JSONObject j = new JSONObject();
                j.put("status", "error");
                j.put("error", message);
                return j.toString();
            } catch (Exception ignored) {
                return "{\"status\":\"error\",\"error\":\"unknown\"}";
            }
        }
    }

    private boolean isAllowedHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        return h.equals("alight.link") || h.endsWith(".alight.link")
            || h.equals("alightcreative.com") || h.endsWith(".alightcreative.com");
    }

    private String fetchFollowingRedirects(String initial) {
        String current = initial;
        for (int hop = 0; hop < 8; hop++) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(current).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(15000);
                c.setReadTimeout(20000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
                c.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*");
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String location = c.getHeaderField("Location");
                    if (location == null) return null;
                    URI next = URI.create(current).resolve(location);
                    if (!"https".equalsIgnoreCase(next.getScheme()) || !isAllowedHost(next.getHost())) return null;
                    current = next.toString();
                    continue;
                }
                if (code < 200 || code >= 300) return null;
                try (InputStream in = c.getInputStream();
                     ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192];
                    int n;
                    long count = 0;
                    while ((n = in.read(buffer)) != -1) {
                        count += n;
                        if (count > MAX_BYTES) return null;
                        out.write(buffer, 0, n);
                    }
                    return out.toString("UTF-8");
                }
            } catch (Exception e) {
                return null;
            } finally {
                if (c != null) c.disconnect();
            }
        }
        return null;
    }

    private String scrapePayload(String html) {
        String[] patterns = {
            "\"preset\"\\s*:\\s*\"([A-Za-z0-9+/=_-]{80,})\"",
            "data-preset\\s*=\\s*\"([A-Za-z0-9+/=_-]{80,})\"",
            "window\\.__PRESET__\\s*=\\s*\"([A-Za-z0-9+/=_-]{80,})\"",
            "\"xml\"\\s*:\\s*\"([A-Za-z0-9+/=_-]{80,})\"",
            "\"data\"\\s*:\\s*\"([A-Za-z0-9+/=_-]{80,})\""
        };
        for (String p : patterns) {
            Matcher m = Pattern.compile(p).matcher(html);
            if (m.find()) return m.group(1);
        }
        return null;
    }

    private String decodeXml(String payload) {
        try {
            byte[] first = Base64.decode(normalizeBase64(payload), Base64.DEFAULT);
            String direct = new String(first, StandardCharsets.UTF_8);
            if (looksLikeXml(direct)) return direct;

            try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(first));
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] b = new byte[8192];
                int n;
                while ((n = gzip.read(b)) != -1) {
                    if (out.size() + n > 20 * 1024 * 1024) return null;
                    out.write(b, 0, n);
                }
                String unpacked = out.toString("UTF-8");
                if (looksLikeXml(unpacked)) return unpacked;
            } catch (Exception ignored) {}

            String inner = new String(first, StandardCharsets.UTF_8).trim();
            byte[] second = Base64.decode(normalizeBase64(inner), Base64.DEFAULT);
            String nested = new String(second, StandardCharsets.UTF_8);
            if (looksLikeXml(nested)) return nested;
        } catch (Exception ignored) {}
        return null;
    }

    private String normalizeBase64(String value) {
        return value.replace("\/", "/").replace("\\u003d", "=")
            .replace("\\n", "").replace("\\r", "").trim();
    }

    private boolean looksLikeXml(String value) {
        if (value == null || value.length() < 20) return false;
        String start = value.substring(0, Math.min(500, value.length())).trim().toLowerCase(Locale.ROOT);
        return start.startsWith("<?xml") || start.startsWith("<am") || start.startsWith("<project");
    }

    private static class SavedFile {
        String name;
        Uri uri;
        SavedFile(String n, Uri u) { name = n; uri = u; }
    }

    private SavedFile saveXml(String xml) {
        String name = "AM_Preset_" + System.currentTimeMillis() + ".xml";
        byte[] data = xml.getBytes(StandardCharsets.UTF_8);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "application/xml");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) return null;
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) return null;
                    out.write(data);
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
                return new SavedFile(name, uri);
            }

            File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!dir.exists() && !dir.mkdirs()) return null;
            File file = new File(dir, name);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(data);
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            return new SavedFile(name, uri);
        } catch (Exception e) {
            try {
                File file = new File(getCacheDir(), name);
                try (FileOutputStream out = new FileOutputStream(file)) { out.write(data); }
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
                return new SavedFile(name, uri);
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    private static final String HTML =
        "<!doctype html><html lang='id'><head><meta charset='utf-8'>" +
        "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'>" +
        "<meta name='theme-color' content='#f4efdf'>" +
        "<style>" +
        "*{box-sizing:border-box}body{margin:0;background:#f4efdf;color:#171717;font-family:Arial,Helvetica,sans-serif;padding:22px 18px 34px}" +
        ".top{display:flex;justify-content:space-between;align-items:center;margin-bottom:28px}" +
        ".mark{font-size:12px;font-weight:900;letter-spacing:1.4px}.pill{border:2px solid #171717;padding:7px 10px;font-size:10px;font-weight:900;background:#b8f36b;box-shadow:3px 3px 0 #171717}" +
        "h1{font-size:34px;line-height:.98;letter-spacing:-1.7px;margin:0 0 12px;font-weight:1000;text-transform:uppercase}" +
        ".accent{color:#6747ff}.desc{font-size:13px;line-height:1.55;max-width:310px;margin:0 0 25px;color:#424242;font-weight:600}" +
        ".panel{background:#fff;border:3px solid #171717;box-shadow:6px 6px 0 #171717;padding:17px;margin-bottom:18px}" +
        "label{display:block;font-size:11px;font-weight:1000;letter-spacing:1px;text-transform:uppercase;margin-bottom:9px}" +
        "input{width:100%;height:52px;border:3px solid #171717;background:#f8f7f1;padding:0 12px;font-size:14px;font-weight:700;outline:none;border-radius:0;color:#171717}" +
        "input:focus{box-shadow:4px 4px 0 #b8f36b}" +
        "button{width:100%;border:3px solid #171717;border-radius:0;background:#6747ff;color:white;padding:16px 12px;margin-top:14px;font-size:14px;font-weight:1000;letter-spacing:.4px;text-transform:uppercase;box-shadow:5px 5px 0 #171717}" +
        "button:active{transform:translate(3px,3px);box-shadow:2px 2px 0 #171717}button:disabled{background:#aaa;color:#444;box-shadow:3px 3px 0 #171717}" +
        ".result{background:#b8f36b;border:3px solid #171717;box-shadow:5px 5px 0 #171717;padding:15px;font-size:13px;font-weight:800;line-height:1.5;min-height:70px;overflow-wrap:anywhere}" +
        ".error{background:#ffb2a8}.small{font-size:10px;line-height:1.5;color:#555;font-weight:700;margin-top:18px}" +
        ".steps{display:grid;grid-template-columns:1fr 1fr;gap:9px;margin-top:18px}.step{border:2px solid #171717;background:#ffe16b;padding:11px;font-size:11px;font-weight:900;box-shadow:3px 3px 0 #171717}" +
        ".step:nth-child(2){background:#aee8ff}.step:nth-child(3){background:#ffc3e4}.step:nth-child(4){background:#d8caff}" +
        ".footer{text-align:center;font-size:10px;font-weight:900;letter-spacing:1px;margin-top:27px;color:#666}" +
        "</style></head><body>" +
        "<div class='top'><div class='mark'>AMX / TOOLKIT</div><div class='pill'>PRESET UTILITY</div></div>" +
        "<h1>ALIGHT<br><span class='accent'>MOTION</span><br>TO XML.</h1>" +
        "<p class='desc'>Ekstrak preset dari link publik Alight Motion dan simpan sebagai file XML.</p>" +
        "<div class='panel'><label for='url'>Link preset</label>" +
        "<input id='url' type='url' inputmode='url' placeholder='https://alight.link/xxxxxxx'>" +
        "<button id='go' onclick='convertPreset()'>Convert to XML ↗</button></div>" +
        "<div id='result' class='result'>READY. Tempel link preset untuk memulai.</div>" +
        "<div class='steps'><div class='step'>01 / FETCH LINK</div><div class='step'>02 / EXTRACT DATA</div><div class='step'>03 / BUILD XML</div><div class='step'>04 / SAVE FILE</div></div>" +
        "<p class='small'>CATATAN: Hanya link publik yang dapat diakses. Batas unduhan halaman sumber 5 MB; ukuran XML akhir dapat berbeda. Keberhasilan impor bergantung pada format preset Alight Motion.</p>" +
        "<div class='footer'>BUILT FOR CREATORS · AMX</div>" +
        "<script>" +
        "let busy=false;function byId(x){return document.getElementById(x)}" +
        "function escapeHtml(s){return String(s).replace(/[&<>\\\"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','\\\"':'&quot;',\"'\":'&#39;'}[c]))}" +
        "function convertPreset(){if(busy)return;let u=byId('url').value.trim();if(!/^https:\/\//i.test(u)){byId('result').className='result error';byId('result').textContent='Masukkan link HTTPS yang valid.';return;}" +
        "busy=true;byId('go').disabled=true;byId('go').textContent='PROCESSING...';byId('result').className='result';byId('result').textContent='Mengambil data preset...';" +
        "setTimeout(()=>{try{let j=JSON.parse(window.AMX.convert(u));if(j.status==='ok'){byId('result').innerHTML='✓ XML BERHASIL DISIMPAN<br><span style=\"font-size:11px\">'+escapeHtml(j.name)+' · '+Number(j.bytes).toLocaleString('id-ID')+' bytes</span><button onclick=\"window.AMX.share('+JSON.stringify(j.uri).replace(/</g,'\\\\u003c')+')\">BAGIKAN FILE XML ↗</button>';}else{byId('result').className='result error';byId('result').textContent='GAGAL: '+j.error;}}catch(e){byId('result').className='result error';byId('result').textContent='Error: '+e.message;}finally{busy=false;byId('go').disabled=false;byId('go').textContent='CONVERT TO XML ↗';}},60);}" +
        "</script></body></html>";
}
