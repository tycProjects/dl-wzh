package com.lipee.limidy;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final String HOST = "app.limidy";
    private static final int REQ_PERM = 1, REQ_FILE = 2;
    private WebView web;
    private PermissionRequest pending;
    private ValueCallback<Uri[]> fileCallback;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        fullScreen();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Bridge(), "Android");

        // Serve os assets em uma origem https para liberar câmera, microfone e armazenamento
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (!HOST.equals(u.getHost())) return null;
                if ("/net".equals(u.getPath())) return proxy(u.getQueryParameter("u"));
                String path = u.getPath() == null ? "" : u.getPath().replaceFirst("^/", "");
                if (path.isEmpty()) path = "index.html";
                String mime = path.endsWith(".js") ? "application/javascript"
                        : path.endsWith(".css") ? "text/css" : "text/html";
                try {
                    return new WebResourceResponse(mime, "UTF-8", getAssets().open(path));
                } catch (IOException e) {
                    return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                            null, new ByteArrayInputStream(new byte[0]));
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !HOST.equals(r.getUrl().getHost());
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                runOnUiThread(() -> handlePermission(request));
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                try {
                    // createIntent() só respeita o primeiro tipo do accept
                    String[] types = String.join(",", p.getAcceptTypes()).split(",");
                    Intent pick = new Intent(Intent.ACTION_GET_CONTENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                    if (!types[0].isEmpty()) pick.putExtra(Intent.EXTRA_MIME_TYPES, types);
                    startActivityForResult(pick, REQ_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }

            @Override
            public Bitmap getDefaultVideoPoster() {
                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
            }
        });

        web.loadUrl("https://" + HOST + "/index.html");
    }

    /** Desenha atrás da barra de status. */
    private void fullScreen() {
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(lp);
        }
        FrameLayout root = new FrameLayout(this);
        root.addView(web);
        // Em tela cheia o adjustResize não age sozinho: abre espaço para o teclado
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        setContentView(root);
    }

    /** Baixa músicas para a página; aceita apenas https dos serviços usados. */
    private WebResourceResponse proxy(String address) {
        try {
            URL url = new URL(address);
            if (!"https".equals(url.getProtocol()) || !allowed(url.getHost())) return error(403);
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "LiMidy/2.2 (Android)");
            int code = c.getResponseCode();
            if (code != 200) {
                c.disconnect();
                return error(code >= 400 ? code : 502);
            }
            String type = c.getContentType();
            String mime = type == null ? "application/octet-stream" : type.split(";")[0].trim();
            return new WebResourceResponse(mime, null, 200, "OK", null, c.getInputStream());
        } catch (Exception e) {
            return error(502);
        }
    }

    private boolean allowed(String host) {
        return host.equals("archive.org") || host.endsWith(".archive.org");
    }

    private WebResourceResponse error(int code) {
        return new WebResourceResponse("text/plain", "UTF-8", code, "Error", null,
                new ByteArrayInputStream(new byte[0]));
    }

    private void handlePermission(PermissionRequest request) {
        if (!HOST.equals(request.getOrigin().getHost())) {
            request.deny();
            return;
        }
        List<String> missing = new ArrayList<>();
        for (String res : request.getResources()) {
            String perm = androidPermission(res);
            if (perm != null && checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED)
                missing.add(perm);
        }
        if (missing.isEmpty()) {
            grant(request);
        } else {
            if (pending != null) pending.deny();
            pending = request;
            requestPermissions(missing.toArray(new String[0]), REQ_PERM);
        }
    }

    private String androidPermission(String resource) {
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)) return Manifest.permission.CAMERA;
        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) return Manifest.permission.RECORD_AUDIO;
        return null;
    }

    private void grant(PermissionRequest request) {
        List<String> ok = new ArrayList<>();
        for (String res : request.getResources()) {
            String perm = androidPermission(res);
            if (perm != null && checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) ok.add(res);
        }
        if (ok.size() == request.getResources().length) request.grant(ok.toArray(new String[0]));
        else request.deny();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == REQ_PERM && pending != null) {
            grant(pending);
            pending = null;
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code == REQ_FILE && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.appBack&&window.appBack()", handled -> {
            if (!"true".equals(handled)) finish();
        });
    }

    @Override
    protected void onPause() {
        web.evaluateJavascript("window.appPause&&window.appPause()", null);
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        web.evaluateJavascript("window.appResume&&window.appResume()", null);
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    private class Bridge {
        @JavascriptInterface
        public int statusBar() {
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            return id == 0 ? 0 : Math.round(getResources().getDimension(id) / getResources().getDisplayMetrics().density);
        }

        @JavascriptInterface
        public void share(String text) {
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, "Compartilhar"));
        }

        /** 0..1 força o brilho da tela; negativo devolve o controle ao sistema. */
        @JavascriptInterface
        public void brightness(float value) {
            runOnUiThread(() -> {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.screenBrightness = value < 0 ? -1f : Math.min(value, 1f);
                getWindow().setAttributes(lp);
                if (value < 0) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }
}
