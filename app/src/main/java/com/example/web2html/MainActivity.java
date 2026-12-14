package com.example.web2html;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.URL;

public class MainActivity extends Activity {
    private WebView ui, web;
    private File result;
    private String fileName = "page.html", mobileAgent;
    private boolean hasPage, covered, busy, clearNext;

    private static final String SNAPSHOT =
        "(function(){document.querySelectorAll('style').forEach(function(s){try{" +
        "if(!s.textContent.trim())s.textContent=Array.from(s.sheet.cssRules).map(function(r){return r.cssText}).join('\\n')}catch(e){}});" +
        "document.querySelectorAll('img').forEach(function(i){var u=i.currentSrc||i.getAttribute('data-src')||i.src;" +
        "if(u){i.setAttribute('src',u);i.removeAttribute('srcset');i.removeAttribute('loading')}});" +
        "document.querySelectorAll('picture source').forEach(function(s){s.remove()});" +
        "return document.documentElement.outerHTML})()";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        ui = new WebView(this);
        ui.getSettings().setJavaScriptEnabled(true);
        ui.getSettings().setDomStorageEnabled(true);
        ui.addJavascriptInterface(new Bridge(), "Android");
        ui.loadUrl("file:///android_asset/ui.html");
        root.addView(ui);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setAllowFileAccess(false);
        mobileAgent = s.getUserAgentString();
        web.setVisibility(View.INVISIBLE);
        web.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(24)); }
        });
        web.setClipToOutline(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !r.getUrl().toString().startsWith("http");
            }
            @Override public void onPageFinished(WebView v, String u) {
                if (!u.startsWith("http")) return;
                if (clearNext) { v.clearHistory(); clearNext = false; }
                report();
                if (!busy) note("Scroll to load images, then tap Save");
            }
            @Override public void doUpdateVisitedHistory(WebView v, String u, boolean reload) { report(); }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) note("Could not load: " + e.getDescription());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int n) { js("app.progress(" + n + ")"); }
        });
        root.addView(web, new FrameLayout.LayoutParams(1, 1));
        setContentView(root);
    }

    private class Bridge {
        @JavascriptInterface public void open(String a, boolean desktop) {
            runOnUiThread(() -> {
                String u = a.startsWith("http://") || a.startsWith("https://") ? a : "https://" + a;
                setAgent(desktop);
                hasPage = true;
                show();
                note("Loading...");
                web.loadUrl(u);
            });
        }
        @JavascriptInterface public void place(int x, int y, int w, int h) {
            runOnUiThread(() -> {
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(w), dp(h), Gravity.TOP | Gravity.LEFT);
                p.leftMargin = dp(x);
                p.topMargin = dp(y);
                web.setLayoutParams(p);
            });
        }
        @JavascriptInterface public void desktop(boolean on) {
            runOnUiThread(() -> { setAgent(on); if (hasPage) web.reload(); });
        }
        @JavascriptInterface public void cover(boolean on) { runOnUiThread(() -> { covered = on; show(); }); }
        @JavascriptInterface public void home() {
            runOnUiThread(() -> {
                hasPage = false;
                clearNext = true;
                web.loadUrl("about:blank");
                show();
                js("app.page('',false,false)");
                note("");
            });
        }
        @JavascriptInterface public void back() { runOnUiThread(() -> web.goBack()); }
        @JavascriptInterface public void fwd() { runOnUiThread(() -> web.goForward()); }
        @JavascriptInterface public void reload() { runOnUiThread(() -> { if (hasPage) web.reload(); }); }
        @JavascriptInterface public void save() { runOnUiThread(() -> snapshot()); }
        @JavascriptInterface public String clip() {
            ClipData c = ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
            CharSequence t = c == null || c.getItemCount() == 0 ? null : c.getItemAt(0).getText();
            return t == null ? "" : t.toString().trim();
        }
        @JavascriptInterface public void theme(boolean dark) {
            runOnUiThread(() -> {
                int bg = dark ? 0xFF080A16 : 0xFFEEF1FB;
                getWindow().setStatusBarColor(bg);
                getWindow().setNavigationBarColor(bg);
                getWindow().getDecorView().setBackgroundColor(bg);
                getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            });
        }
    }

    private void setAgent(boolean desktop) {
        WebSettings s = web.getSettings();
        s.setUserAgentString(desktop ? "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36" : mobileAgent);
        s.setUseWideViewPort(desktop);
        s.setLoadWithOverviewMode(desktop);
    }

    private void show() { web.setVisibility(hasPage && !covered ? View.VISIBLE : View.INVISIBLE); }
    private void js(String code) { ui.evaluateJavascript("window.app&&" + code, null); }
    private void note(String t) { js("app.note(" + JSONObject.quote(t) + ")"); }
    private void report() {
        String u = web.getUrl();
        if (hasPage && u != null && u.startsWith("http"))
            js("app.page(" + JSONObject.quote(u) + "," + web.canGoBack() + "," + web.canGoForward() + ")");
    }

    private void snapshot() {
        String page = web.getUrl();
        if (!hasPage || page == null || !page.startsWith("http")) { note("Load a website first"); return; }
        if (busy) return;
        String agent = web.getSettings().getUserAgentString();
        busy = true;
        js("app.busy(true)");
        note("Packing CSS, images and fonts...");
        web.evaluateJavascript(SNAPSHOT, json -> new Thread(() -> {
            try {
                String html = (String) new JSONTokener(json).nextValue();
                result = new Cloner(agent, getCacheDir()).build(html, page);
                fileName = new URL(page).getHost() + ".html";
                runOnUiThread(this::pickFile);
            } catch (OutOfMemoryError e) {
                runOnUiThread(() -> done("This page is too large for this phone"));
            } catch (Throwable e) {
                runOnUiThread(() -> done("Error: " + e.getMessage()));
            }
        }).start());
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/html");
        i.putExtra(Intent.EXTRA_TITLE, fileName);
        try { startActivityForResult(i, 1); }
        catch (Exception e) { done("No file picker available"); }
    }

    @Override
    protected void onActivityResult(int req, int code, Intent data) {
        if (code != RESULT_OK || data == null || result == null) { done("Save cancelled"); return; }
        try (InputStream in = new FileInputStream(result);
             OutputStream out = getContentResolver().openOutputStream(data.getData())) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            done("Saved");
        } catch (Exception e) {
            done("Error: " + e.getMessage());
        }
        result = null;
    }

    private void done(String msg) {
        busy = false;
        js("app.busy(false)");
        note(msg);
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    public void onBackPressed() {
        if (hasPage && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
