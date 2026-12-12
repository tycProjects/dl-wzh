package com.revox.studios;

import android.app.Activity;
import android.app.ActivityManager;
import android.os.Environment;
import android.os.StatFs;
import android.content.pm.ResolveInfo;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import java.io.File;
import android.os.Bundle;
import android.os.Build;
import android.os.CancellationSignal;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceResponse;
import android.content.Intent;
import androidx.webkit.WebViewAssetLoader;
import androidx.documentfile.provider.DocumentFile;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequestBuilder;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import org.json.JSONObject;

import java.util.concurrent.Executor;

/** REVOX STUDIOS — secure local WebView host + native Google Credential Manager bridge. */
public class MainActivity extends Activity {
    private static final int FILE_REQUEST = 701;
    private static final int FOLDER_REQUEST = 702;
    private static final String APP_ORIGIN = "https://appassets.androidplatform.net";
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private WebViewAssetLoader assetLoader;
    private CredentialManager credentialManager;
    private final Executor mainExecutor = command -> runOnUiThread(command);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setStatusBarColor(Color.rgb(8, 11, 22));
        w.setNavigationBarColor(Color.rgb(8, 11, 22));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            w.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        credentialManager = CredentialManager.create(this);
        assetLoader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();

        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(8, 11, 22));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setLoadsImagesAutomatically(true);
        s.setBlockNetworkLoads(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) s.setSafeBrowsingEnabled(true);

        webView.addJavascriptInterface(new RevoxNativeAuthBridge(), "RevoxNativeAuth");
        webView.addJavascriptInterface(new RevoxNativeDeviceBridge(), "RevoxNativeDevice");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                WebResourceResponse local = assetLoader.shouldInterceptRequest(request.getUrl());
                return local != null ? local : super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (APP_ORIGIN.equals(uri.getScheme() + "://" + uri.getHost())) return false;
                // Keep the JavaScript bridge on the trusted local app origin only.
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = params.createIntent();
                try { startActivityForResult(intent, FILE_REQUEST); }
                catch (Exception e) { fileCallback = null; callback.onReceiveValue(null); return false; }
                return true;
            }
        });
        setContentView(webView);
        if (state == null) webView.loadUrl(APP_ORIGIN + "/assets/index.html");
        else webView.restoreState(state);
    }

    private double readCpuUsagePercent() {
        try {
            long[] first = readCpuTicks();
            Thread.sleep(250);
            long[] second = readCpuTicks();
            long total = second[0] - first[0];
            long idle = second[1] - first[1];
            if (total <= 0) return -1;
            return Math.max(0, Math.min(100, (total - idle) * 100.0 / total));
        } catch (Exception e) {
            return -1;
        }
    }

    private long[] readCpuTicks() throws Exception {
        java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader("/proc/stat"));
        try {
            String line = reader.readLine();
            String[] parts = line.trim().split("\\s+");
            long total = 0;
            for (int i = 1; i < parts.length; i++) total += Long.parseLong(parts[i]);
            long idle = Long.parseLong(parts[4]);
            if (parts.length > 5) idle += Long.parseLong(parts[5]);
            return new long[]{total, idle};
        } finally {
            reader.close();
        }
    }

    private final class RevoxNativeAuthBridge {
        @JavascriptInterface
        public void revoxGoogleSignIn() {
            runOnUiThread(() -> startGoogleSignIn());
        }
    }

    /** Read-only native capabilities exposed only to the trusted bundled WebView. */
    private final class RevoxNativeDeviceBridge {
        @JavascriptInterface
        public String getDeviceSnapshot() {
            try {
                JSONObject out = new JSONObject();
                out.put("model", Build.MANUFACTURER + " " + Build.MODEL);
                out.put("manufacturer", Build.MANUFACTURER);
                out.put("androidVersion", Build.VERSION.RELEASE);
                out.put("sdkInt", Build.VERSION.SDK_INT);
                out.put("device", Build.DEVICE);
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                if (am != null) am.getMemoryInfo(mi);
                out.put("ramTotalBytes", mi.totalMem);
                out.put("ramAvailableBytes", mi.availMem);
                StatFs stat = new StatFs(Environment.getDataDirectory().getAbsolutePath());
                out.put("storageTotalBytes", stat.getTotalBytes());
                out.put("storageAvailableBytes", stat.getAvailableBytes());
                out.put("isLowRamDevice", am != null && am.isLowRamDevice());
                out.put("cpuCores", Runtime.getRuntime().availableProcessors());
                out.put("cpuUsagePercent", readCpuUsagePercent());
                out.put("capturedAt", System.currentTimeMillis());
                return out.toString();
            } catch (Exception e) {
                return "{\\"error\\":\\"device_snapshot_failed\\"}";
            }
        }

        @JavascriptInterface
        public String getRootIndicators() {
            try {
                JSONObject out = new JSONObject();
                boolean testKeys = Build.TAGS != null && Build.TAGS.contains("test-keys");
                String[] paths = {"/system/bin/su", "/system/xbin/su", "/sbin/su",
                    "/system/app/Superuser.apk", "/system/bin/.ext/.su",
                    "/data/adb/magisk", "/debug_ramdisk"};
                JSONArrayLike found = new JSONArrayLike();
                for (String path : paths) if (new File(path).exists()) found.add(path);
                out.put("testKeys", testKeys);
                out.put("existingIndicators", found.toStringArray());
                out.put("rootLikely", testKeys || found.size() > 0);
                out.put("method", "read-only heuristic; not definitive");
                return out.toString();
            } catch (Exception e) {
                return "{\\"error\\":\\"root_check_failed\\"}";
            }
        }

        @JavascriptInterface
        public String getLaunchableApps() {
            try {
                JSONArrayLike list = new JSONArrayLike();
                Intent intent = new Intent(Intent.ACTION_MAIN, null);
                intent.addCategory(Intent.CATEGORY_LAUNCHER);
                java.util.List<ResolveInfo> apps = getPackageManager().queryIntentActivities(intent, 0);
                for (ResolveInfo ri : apps) {
                    if (ri.activityInfo == null) continue;
                    JSONObject item = new JSONObject();
                    item.put("name", ri.loadLabel(getPackageManager()).toString());
                    item.put("packageName", ri.activityInfo.packageName);
                    list.add(item);
                }
                return list.toJsonArray();
            } catch (Exception e) {
                return "[]";
            }
        }

        @JavascriptInterface
        public String getBackgroundStatus() {
            SharedPreferences prefs = getSharedPreferences("revox_native_status", MODE_PRIVATE);
            JSONObject out = new JSONObject();
            try {
                out.put("lastRun", prefs.getLong("last_background_check", 0));
                out.put("runs", prefs.getInt("background_runs", 0));
                out.put("scheduled", prefs.getBoolean("scheduled", false));
            } catch (Exception ignored) { }
            return out.toString();
        }

        @JavascriptInterface
        public void scheduleBackgroundCheck() {
            getSharedPreferences("revox_native_status", MODE_PRIVATE).edit()
                .putBoolean("scheduled", true).apply();
            Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED).build();
            PeriodicWorkRequestBuilder<RevoxHeartbeatWorker> builder =
                new PeriodicWorkRequestBuilder<RevoxHeartbeatWorker>(15, TimeUnit.MINUTES);
            builder.setConstraints(constraints);
            WorkManager.getInstance(MainActivity.this).enqueueUniquePeriodicWork(
                "revox_native_background_check", ExistingPeriodicWorkPolicy.KEEP, builder.build());
        }

        @JavascriptInterface
        public String listFolderChildren(String treeUri) {
            try {
                Uri uri = Uri.parse(treeUri);
                DocumentFile root = DocumentFile.fromTreeUri(MainActivity.this, uri);
                org.json.JSONArray items = new org.json.JSONArray();
                if (root == null || !root.canRead()) return items.toString();
                DocumentFile[] children = root.listFiles();
                int limit = Math.min(children.length, 250);
                for (int i = 0; i < limit; i++) {
                    DocumentFile f = children[i];
                    JSONObject item = new JSONObject();
                    item.put("name", f.getName() == null ? "(unnamed)" : f.getName());
                    item.put("directory", f.isDirectory());
                    item.put("sizeBytes", f.isFile() ? f.length() : JSONObject.NULL);
                    item.put("mimeType", f.getType() == null ? "" : f.getType());
                    item.put("lastModified", f.lastModified());
                    items.put(item);
                }
                return items.toString();
            } catch (Exception e) {
                return "[]";
            }
        }

        @JavascriptInterface
        public void openFolderPicker() {
            runOnUiThread(() -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION |
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION |
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try { startActivityForResult(intent, FOLDER_REQUEST); }
                catch (Exception e) { notifyWebFolderResult(null); }
            });
        }
    }

    private static final class JSONArrayLike {
        private final org.json.JSONArray values = new org.json.JSONArray();
        void add(String value) { values.put(value); }
        void add(JSONObject value) { values.put(value); }
        int size() { return values.length(); }
        String[] toStringArray() {
            String[] result = new String[values.length()];
            for (int i=0;i<values.length();i++) result[i]=values.optString(i);
            return result;
        }
        String toJsonArray() { return values.toString(); }
        @Override public String toString() { return values.toString(); }
    }

    private void notifyWebFolderResult(Uri uri) {
        if (webView == null) return;
        String safe = uri == null ? "null" : JSONObject.quote(uri.toString());
        webView.post(() -> webView.evaluateJavascript(
            "window.REVOX_NATIVE&&window.REVOX_NATIVE.onFolderSelected(" + safe + ")", null));
    }

    private void startGoogleSignIn() {
        if (webView == null || webView.getUrl() == null || !webView.getUrl().startsWith(APP_ORIGIN + "/assets/")) {
            notifyWebGoogleError("تم رفض طلب تسجيل الدخول من مصدر غير موثوق.");
            return;
        }
        String webClientId = getString(R.string.google_web_client_id).trim();
        if (webClientId.isEmpty() || webClientId.startsWith("YOUR_")) {
            notifyWebGoogleError("يلزم إعداد Google Web Client ID أولاً في إعدادات المشروع.");
            return;
        }
        GetGoogleIdOption googleOption = new GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build();
        credentialManager.getCredentialAsync(
            this,
            request,
            new CancellationSignal(),
            mainExecutor,
            new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                @Override
                public void onResult(GetCredentialResponse result) {
                    try {
                        Credential credential = result.getCredential();
                        if (credential instanceof CustomCredential &&
                            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                            GoogleIdTokenCredential google = GoogleIdTokenCredential.createFrom(((CustomCredential) credential).getData());
                            String token = google.getIdToken();
                            if (token == null || token.isEmpty()) throw new IllegalStateException("Google returned an empty identity token.");
                            notifyWebGoogleToken(token);
                        } else {
                            notifyWebGoogleError("نوع بيانات تسجيل Google غير مدعوم.");
                        }
                    } catch (Exception e) {
                        notifyWebGoogleError("تعذر قراءة بيانات حساب Google. حاول مرة أخرى.");
                    }
                }

                @Override
                public void onError(GetCredentialException e) {
                    String message = e.getMessage() == null ? "تم إلغاء تسجيل الدخول أو تعذر إكماله." : e.getMessage();
                    notifyWebGoogleError(message);
                }
            }
        );
    }

    private void notifyWebGoogleToken(String idToken) {
        if (webView == null) return;
        String safe = JSONObject.quote(idToken);
        webView.post(() -> webView.evaluateJavascript(
            "window.REVOX_GOOGLE_AUTH&&window.REVOX_GOOGLE_AUTH.onNativeToken(" + safe + ")", null));
    }

    private void notifyWebGoogleError(String message) {
        if (webView == null) return;
        String safe = JSONObject.quote(message == null ? "تعذر تسجيل الدخول باستخدام Google." : message);
        webView.post(() -> webView.evaluateJavascript(
            "window.REVOX_GOOGLE_AUTH&&window.REVOX_GOOGLE_AUTH.onNativeError(" + safe + ")", null));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_REQUEST && fileCallback != null) {
            Uri[] result = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        } else if (requestCode == FOLDER_REQUEST) {
            Uri uri = resultCode == RESULT_OK && data != null ? data.getData() : null;
            if (uri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                } catch (Exception ignored) {
                    try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                    catch (Exception ignoredAgain) { }
                }
            }
            notifyWebFolderResult(uri);
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        if (webView != null) webView.saveState(out);
        super.onSaveInstanceState(out);
    }
    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack(); else super.onBackPressed();
    }
    @Override protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }
    @Override protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.loadUrl("about:blank");
            webView.removeJavascriptInterface("RevoxNativeAuth");
            webView.removeJavascriptInterface("RevoxNativeDevice");
            webView.setWebViewClient(null);
            webView.setWebChromeClient(null);
            webView.destroy();
            webView = null;
        }
        if (fileCallback != null) { fileCallback.onReceiveValue(null); fileCallback = null; }
        super.onDestroy();
    }
}
