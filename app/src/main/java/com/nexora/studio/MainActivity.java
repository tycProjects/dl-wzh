package com.nexora.studio;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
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
import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.DefaultEncoderFactory;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.ProgressHolder;
import androidx.media3.transformer.Transformer;
import androidx.media3.transformer.VideoEncoderSettings;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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

    // ---- Encode (Android hardware encoder via Media3 Transformer) ----
    private Uri encSrc;
    private String encTarget = "enc";
    private File encOut;
    private Transformer transformer;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ProgressHolder holder = new ProgressHolder();
    private Runnable poll;

    private final ActivityResultLauncher<Intent> videoPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() != RESULT_OK || r.getData() == null || r.getData().getData() == null) return;
                encSrc = r.getData().getData();
                String name = "video.mp4";
                long size = 0;
                try (Cursor c = getContentResolver().query(encSrc, null, null, null, null)) {
                    if (c != null && c.moveToFirst()) {
                        int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        int si = c.getColumnIndex(OpenableColumns.SIZE);
                        if (ni >= 0) name = c.getString(ni);
                        if (si >= 0) size = c.getLong(si);
                    }
                } catch (Exception ignored) { }
                js("window.nxPicked && nxPicked(" + JSONObject.quote(name) + "," + size + ",'" + encTarget + "')");
            });

    private void js(String code) {
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript(code, null); });
    }

    private void stopPoll() {
        if (poll != null) ui.removeCallbacks(poll);
        poll = null;
    }

    private void startEncode(int height, int bitrate) {
        try {
            stopPoll();
            if (encOut != null) encOut.delete();
            encOut = new File(getCacheDir(), "enc_" + System.currentTimeMillis() + ".mp4");

            VideoEncoderSettings vs = new VideoEncoderSettings.Builder().setBitrate(bitrate).build();
            DefaultEncoderFactory ef = new DefaultEncoderFactory.Builder(this)
                    .setRequestedVideoEncoderSettings(vs).build();
            List<Effect> fx = new ArrayList<>();
            if (height > 0) fx.add(Presentation.createForHeight(height));
            EditedMediaItem item = new EditedMediaItem.Builder(MediaItem.fromUri(encSrc))
                    .setEffects(new Effects(Collections.emptyList(), fx)).build();

            transformer = new Transformer.Builder(this)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(ef)
                    .addListener(new Transformer.Listener() {
                        @Override
                        public void onCompleted(Composition composition, ExportResult exportResult) {
                            stopPoll();
                            js("window.nxEncDone && nxEncDone()");
                        }

                        @Override
                        public void onError(Composition composition, ExportResult exportResult,
                                            ExportException exportException) {
                            stopPoll();
                            js("window.nxEncError && nxEncError(" + JSONObject.quote(String.valueOf(exportException.getMessage())) + ")");
                        }
                    }).build();
            transformer.start(item, encOut.getAbsolutePath());

            poll = new Runnable() {
                @Override
                public void run() {
                    if (transformer == null) return;
                    int st = transformer.getProgress(holder);
                    if (st == Transformer.PROGRESS_STATE_AVAILABLE) {
                        js("window.nxEncProgress && nxEncProgress(" + holder.progress + ")");
                    }
                    ui.postDelayed(this, 400);
                }
            };
            ui.postDelayed(poll, 400);
        } catch (Exception e) {
            js("window.nxEncError && nxEncError(" + JSONObject.quote(String.valueOf(e.getMessage())) + ")");
        }
    }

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
        stopPoll();
        if (transformer != null) { try { transformer.cancel(); } catch (Exception ignored) { } }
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

        /** Opens the system picker for a video. Result arrives in window.nxPicked(name, size, target). */
        @JavascriptInterface
        public void pickVideo(String target) {
            encTarget = target;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("video/*");
                try { videoPicker.launch(i); } catch (ActivityNotFoundException ignored) { }
            });
        }

        /** Re-encodes the picked video (H.264 + AAC). height 0 keeps the original size. */
        @JavascriptInterface
        public String encode(int height, int bitrate) {
            if (encSrc == null) return "ERR select a video first";
            runOnUiThread(() -> startEncode(height, bitrate));
            return "ok";
        }

        @JavascriptInterface
        public long encSize() {
            return encOut == null ? 0 : encOut.length();
        }

        /** Returns len bytes of the encoded file from offset as base64. */
        @JavascriptInterface
        public String readEnc(long offset, int len) {
            if (encOut == null) return "ERR no file";
            try (RandomAccessFile f = new RandomAccessFile(encOut, "r")) {
                f.seek(offset);
                byte[] b = new byte[len];
                int n = f.read(b);
                if (n <= 0) return "";
                return Base64.encodeToString(b, 0, n, Base64.NO_WRAP);
            } catch (Exception e) {
                return "ERR " + e.getMessage();
            }
        }

        /** Copies the encoded file to Gallery (Movies/Nexora). Returns "ok" or "ERR ...". */
        @JavascriptInterface
        public String saveEnc(String name) {
            if (encOut == null) return "ERR no file";
            String id = beginSave(name);
            if (id == null || id.startsWith("ERR")) return id;
            SaveSession s = sessions.get(id);
            try (FileInputStream in = new FileInputStream(encOut)) {
                byte[] buf = new byte[1 << 20];
                int n;
                while ((n = in.read(buf)) > 0) s.out.write(buf, 0, n);
            } catch (Exception e) {
                abortSave(id);
                return "ERR " + e.getMessage();
            }
            return endSave(id);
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
