package com.nexora.studio;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hosts the Nexora UI (assets/index.html).
 * To load the UI from your own hosting instead, set HOME_URL to your https address.
 * Only use a host you control: the page gets the NexoraBridge object.
 */
public class MainActivity extends AppCompatActivity {

    private static final String HOME_URL = "file:///android_asset/index.html";

    private WebView web;
    private ValueCallback<Uri[]> chooser;
    private final Map<String, SaveSession> sessions = new ConcurrentHashMap<>();

    private static class SaveSession {
        OutputStream out;
        Uri uri;
        File file;
    }

    private final ActivityResultLauncher<Intent> picker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Uri[] uris = WebChromeClient.FileChooserParams.parseResult(
                        result.getResultCode(), result.getData());
                if (chooser != null) {
                    chooser.onReceiveValue(uris);
                    chooser = null;
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT < 29
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        }

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.addJavascriptInterface(new Bridge(), "NexoraBridge");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String scheme = u.getScheme() == null ? "" : u.getScheme();
                if (scheme.equals("file")) return false;
                if (scheme.equals("http") || scheme.equals("https")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (ActivityNotFoundException ignored) { }
                }
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (chooser != null) chooser.onReceiveValue(null);
                chooser = callback;
                try {
                    picker.launch(params.createIntent());
                } catch (ActivityNotFoundException e) {
                    chooser = null;
                    return false;
                }
                return true;
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                final OnBackPressedCallback self = this;
                web.evaluateJavascript("window.nxBack ? window.nxBack() : false", value -> {
                    if (!"true".equals(value)) {
                        self.setEnabled(false);
                        getOnBackPressedDispatcher().onBackPressed();
                    }
                });
            }
        });

        web.loadUrl(HOME_URL);
    }

    @Override
    protected void onDestroy() {
        for (SaveSession s : sessions.values()) {
            try { if (s.out != null) s.out.close(); } catch (Exception ignored) { }
        }
        sessions.clear();
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }

    /** Methods the page can call through window.NexoraBridge */
    private class Bridge {

        /** NexoraBridge.openStudio('upload' | 'login') opens TikTok Studio in desktop mode. */
        @JavascriptInterface
        public void openStudio(String mode) {
            runOnUiThread(() -> {
                Intent i = new Intent(MainActivity.this, StudioActivity.class);
                i.putExtra("mode", mode);
                startActivity(i);
            });
        }

        /** Starts saving a video into Gallery (Movies/Nexora). Returns a session id or "ERR ...". */
        @JavascriptInterface
        public String beginSave(String name) {
            try {
                String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
                SaveSession s = new SaveSession();
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentResolver cr = getContentResolver();
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Video.Media.DISPLAY_NAME, safe);
                    v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
                    v.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Nexora");
                    v.put(MediaStore.Video.Media.IS_PENDING, 1);
                    s.uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
                    if (s.uri == null) return "ERR could not create file";
                    s.out = cr.openOutputStream(s.uri);
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_MOVIES), "Nexora");
                    if (!dir.exists() && !dir.mkdirs()) return "ERR storage permission needed";
                    s.file = new File(dir, safe);
                    s.out = new FileOutputStream(s.file);
                }
                if (s.out == null) return "ERR could not open file";
                String id = UUID.randomUUID().toString();
                sessions.put(id, s);
                return id;
            } catch (Exception e) {
                return "ERR " + e.getMessage();
            }
        }

        /** Appends one base64 chunk. Returns "ok" or "ERR ...". */
        @JavascriptInterface
        public String writeChunk(String id, String b64) {
            SaveSession s = sessions.get(id);
            if (s == null) return "ERR no session";
            try {
                s.out.write(Base64.decode(b64, Base64.DEFAULT));
                return "ok";
            } catch (Exception e) {
                return "ERR " + e.getMessage();
            }
        }

        /** Finishes the file and makes it visible in Gallery. Returns "ok" or "ERR ...". */
        @JavascriptInterface
        public String endSave(String id) {
            SaveSession s = sessions.remove(id);
            if (s == null) return "ERR no session";
            try {
                s.out.flush();
                s.out.close();
                if (s.uri != null) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Video.Media.IS_PENDING, 0);
                    getContentResolver().update(s.uri, v, null, null);
                } else if (s.file != null) {
                    MediaScannerConnection.scanFile(MainActivity.this,
                            new String[]{s.file.getAbsolutePath()}, new String[]{"video/mp4"}, null);
                }
                return "ok";
            } catch (Exception e) {
                return "ERR " + e.getMessage();
            }
        }

        /** Cancels a save and removes the partial file. */
        @JavascriptInterface
        public void abortSave(String id) {
            SaveSession s = sessions.remove(id);
            if (s == null) return;
            try { if (s.out != null) s.out.close(); } catch (Exception ignored) { }
            try {
                if (s.uri != null) getContentResolver().delete(s.uri, null, null);
                if (s.file != null) s.file.delete();
            } catch (Exception ignored) { }
        }
    }
}
