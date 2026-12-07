package com.tayro.tv;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int FILE_CHOOSER_REQUEST = 4102;
    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private WebViewAssetLoader assetLoader;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(android.graphics.Color.rgb(7, 11, 20));
        getWindow().setNavigationBarColor(android.graphics.Color.rgb(7, 11, 20));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        assetLoader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();

        webView = new WebView(this);
        webView.setBackgroundColor(android.graphics.Color.rgb(7, 11, 20));
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadsImagesAutomatically(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setUserAgentString(s.getUserAgentString() + " TAYROTV/3.1 Android");
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);

        webView.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if ("appassets.androidplatform.net".equals(u.getHost())) {
                    return assetLoader.shouldInterceptRequest(u);
                }
                return proxyMedia(request);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                return !("https".equals(uri.getScheme()) &&
                    "appassets.androidplatform.net".equals(uri.getHost()));
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                Intent intent = params.createIntent();
                try { startActivityForResult(intent, FILE_CHOOSER_REQUEST); }
                catch (Exception e) { filePathCallback = null; return false; }
                return true;
            }
        });
        setContentView(webView);
        webView.requestFocus();
        if (state == null) webView.loadUrl("https://appassets.androidplatform.net/assets/index.html");
        else webView.restoreState(state);
    }

    /** Fetches HLS playlists / segments natively and adds CORS headers so IPTV streams play inside the WebView. */
    private WebResourceResponse proxyMedia(WebResourceRequest req) {
        try {
            if (!"GET".equalsIgnoreCase(req.getMethod())) return null;
            String path = req.getUrl().getPath();
            if (path == null) return null;
            String p = path.toLowerCase();
            boolean playlist = p.endsWith(".m3u8") || p.endsWith(".m3u");
            boolean media = playlist || p.endsWith(".ts") || p.endsWith(".m4s") || p.endsWith(".aac")
                || p.endsWith(".mpd") || p.endsWith(".key") || p.endsWith(".vtt") || p.endsWith(".webvtt");
            if (!media) return null;

            String url = req.getUrl().toString();
            HttpURLConnection c = null;
            int code = 0;
            for (int i = 0; i < 6; i++) {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setInstanceFollowRedirects(false);
                for (Map.Entry<String, String> e : req.getRequestHeaders().entrySet()) {
                    String k = e.getKey();
                    if ("Origin".equalsIgnoreCase(k) || "Referer".equalsIgnoreCase(k)) continue;
                    c.setRequestProperty(k, e.getValue());
                }
                code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = c.getHeaderField("Location");
                    if (loc == null) return null;
                    url = new URL(new URL(url), loc).toString();
                    c.disconnect();
                    continue;
                }
                break;
            }
            if (c == null || (code >= 300 && code < 400)) return null;

            String ct = c.getContentType();
            String mime = (ct == null) ? "application/octet-stream" : ct.split(";")[0].trim();
            if (playlist) mime = "application/vnd.apple.mpegurl";
            InputStream in = (code >= 400) ? c.getErrorStream() : c.getInputStream();
            if (in == null) in = new ByteArrayInputStream(new byte[0]);
            Map<String, String> headers = new HashMap<>();
            headers.put("Access-Control-Allow-Origin", "*");
            String reason = c.getResponseMessage();
            if (reason == null || reason.isEmpty()) reason = "OK";
            return new WebResourceResponse(mime, "utf-8", code, reason, headers, in);
        } catch (Exception e) {
            return null;
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (webView != null) webView.saveState(out);
    }

    @Override public void onBackPressed() {
        if (webView == null) { super.onBackPressed(); return; }
        webView.evaluateJavascript("(window.__back && window.__back()) ? '1' : '0'", value -> {
            if (value != null && value.contains("1")) return;
            if (webView != null && webView.canGoBack()) webView.goBack();
            else finish();
        });
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && webView != null) {
            webView.evaluateJavascript("(function(){var v=document.getElementById('video');if(v){if(v.paused){v.play();}else{v.pause();}}})()", null);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override protected void onDestroy() {
        if (filePathCallback != null) filePathCallback.onReceiveValue(null);
        if (webView != null) { webView.loadUrl("about:blank"); webView.destroy(); webView = null; }
        super.onDestroy();
    }
}
