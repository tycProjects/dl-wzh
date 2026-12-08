package com.skyzenhub.apkbuilder;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class MainActivity extends Activity {

    private static final int REQ_PICK_PROJECT = 2001;
    private static final int REQ_PICK_ICON = 2002;
    private static final int REQ_PERM_STORAGE = 2003;

    private WebView webView;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private Uri selectedProjectUri;
    private String selectedProjectName;
    private boolean selectedIsZip;
    private Uri selectedIconUri;
    private File lastBuiltApkFile;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        requestStoragePermissionIfNeeded();

        FrameLayout root = new FrameLayout(this);
        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);

        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        webView.setWebViewClient(new WebViewClient());
        webView.loadUrl("file:///android_asset/builder_ui.html");

        root.addView(webView);
        setContentView(root);
    }

    private void requestStoragePermissionIfNeeded() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE},
                        REQ_PERM_STORAGE);
            }
        }
    }

    public class Bridge {

        @JavascriptInterface
        public void pickProjectFile(boolean isZip) {
            runOnUiThread(() -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, REQ_PICK_PROJECT);
            });
        }

        @JavascriptInterface
        public void pickIconFile() {
            runOnUiThread(() -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                startActivityForResult(intent, REQ_PICK_ICON);
            });
        }

        @JavascriptInterface
        public void startBuild(String appName, String packageName, String versionName) {
            if (selectedProjectUri == null) {
                sendJsEvent("onBuildError", "Pilih file index.html atau project .zip terlebih dahulu!");
                return;
            }
            if (appName == null || appName.trim().isEmpty()) {
                sendJsEvent("onBuildError", "Nama aplikasi tidak boleh kosong!");
                return;
            }
            if (packageName == null || !packageName.matches("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")) {
                sendJsEvent("onBuildError", "Format Package Name tidak valid (contoh: com.skyzenhub.myapp)");
                return;
            }

            ApkBuilderEngine.BuildConfig cfg = new ApkBuilderEngine.BuildConfig();
            cfg.projectUri = selectedProjectUri;
            cfg.projectFileName = selectedProjectName;
            cfg.isZip = selectedIsZip;
            cfg.iconUri = selectedIconUri;
            cfg.appName = appName.trim();
            cfg.packageName = packageName.trim();
            cfg.versionName = (versionName == null || versionName.trim().isEmpty()) ? "1.0.0" : versionName.trim();

            executor.execute(() -> {
                try {
                    ApkBuilderEngine.BuildResult res = ApkBuilderEngine.buildApk(MainActivity.this, cfg, line ->
                            sendJsEvent("onBuildLog", line));
                    lastBuiltApkFile = res.internalApkFile;
                    JSONObject payload = new JSONObject();
                    payload.put("fileName", res.internalApkFile.getName());
                    payload.put("publicPath", res.publicDisplayPath);
                    payload.put("sizeBytes", res.fileSizeBytes);
                    sendJsJson("onBuildSuccess", payload.toString());
                } catch (Exception e) {
                    sendJsEvent("onBuildError", e.getMessage() != null ? e.getMessage() : e.toString());
                }
            });
        }

        @JavascriptInterface
        public void installLastApk() {
            runOnUiThread(() -> {
                if (lastBuiltApkFile == null || !lastBuiltApkFile.exists()) {
                    Toast.makeText(MainActivity.this, "APK belum dibuat.", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    Uri apkUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            lastBuiltApkFile
                    );
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Gagal membuka installer: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void shareLastApk() {
            runOnUiThread(() -> {
                if (lastBuiltApkFile == null || !lastBuiltApkFile.exists()) {
                    Toast.makeText(MainActivity.this, "APK belum dibuat.", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    Uri apkUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            lastBuiltApkFile
                    );
                    Intent intent = new Intent(Intent.ACTION_SEND);
                    intent.setType("application/vnd.android.package-archive");
                    intent.putExtra(Intent.EXTRA_STREAM, apkUri);
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(intent, "Bagikan APK"));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Gagal membagikan APK: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (requestCode == REQ_PICK_PROJECT) {
            selectedProjectUri = uri;
            selectedProjectName = getFileName(uri);
            inspectProjectAsync(uri, selectedProjectName);
        } else if (requestCode == REQ_PICK_ICON) {
            selectedIconUri = uri;
            loadIconPreviewAsync(uri);
        }
    }

    private boolean isZipByMagicBytes(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return false;
            byte[] header = new byte[4];
            int n = in.read(header);
            return n >= 2 && header[0] == 0x50 && header[1] == 0x4B;
        } catch (Exception e) {
            return false;
        }
    }

    private void inspectProjectAsync(Uri uri, String fileName) {
        executor.execute(() -> {
            try {
                boolean isZip = isZipByMagicBytes(uri);
                selectedIsZip = isZip;

                int fileCount = 1;
                boolean hasIndex = !isZip;
                if (isZip) {
                    fileCount = 0;
                    try (InputStream in = getContentResolver().openInputStream(uri);
                         ZipInputStream zis = new ZipInputStream(in)) {
                        ZipEntry e;
                        while ((e = zis.getNextEntry()) != null) {
                            String entryName = e.getName().replace('\\', '/');
                            if (!e.isDirectory() && !entryName.startsWith("__MACOSX/") && !entryName.endsWith(".DS_Store")) {
                                fileCount++;
                                if (entryName.equalsIgnoreCase("index.html") || entryName.toLowerCase().endsWith("/index.html")) {
                                    hasIndex = true;
                                }
                            }
                        }
                    }
                }
                JSONObject obj = new JSONObject();
                obj.put("fileName", fileName);
                obj.put("isZip", isZip);
                obj.put("fileCount", fileCount);
                obj.put("hasIndex", hasIndex);
                sendJsJson("onProjectSelected", obj.toString());
            } catch (Exception e) {
                sendJsEvent("onBuildError", "Gagal membaca file project: " + e.getMessage());
            }
        });
    }

    private void loadIconPreviewAsync(Uri uri) {
        executor.execute(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                Bitmap bmp = BitmapFactory.decodeStream(in);
                if (bmp == null) return;
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, 144, 144, true);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out);
                if (scaled != bmp) scaled.recycle();
                bmp.recycle();
                String b64 = "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
                sendJsEvent("onIconSelected", b64);
            } catch (Exception ignored) {
            }
        });
    }

    private String getFileName(Uri uri) {
        String result = "project";
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) result = cursor.getString(idx);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private void sendJsEvent(String fn, String arg) {
        String escaped = JSONObject.quote(arg);
        runOnUiThread(() -> webView.evaluateJavascript("window." + fn + " && window." + fn + "(" + escaped + ");", null));
    }

    private void sendJsJson(String fn, String json) {
        runOnUiThread(() -> webView.evaluateJavascript("window." + fn + " && window." + fn + "(" + json + ");", null));
    }
}
