package com.nexora.studio;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.transition.TransitionManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * mode "upload": TikTok Studio in desktop mode (desktop user agent, wide viewport, file picker).
 * mode "login":  TikTok login page (mobile layout). "Use TikTok app" opens the TikTok app to
 *                approve the login. When a TikTok session appears, this screen closes by itself.
 */
public class StudioActivity extends AppCompatActivity {

    private static final String UPLOAD_URL = "https://www.tiktok.com/tiktokstudio/upload";
    private static final String LOGIN_URL = "https://www.tiktok.com/login";
    private static final String FEED_URL = "https://www.tiktok.com/foryou";
    private static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final String MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36";

    /** CSS width of the desktop page. Smaller = bigger text, larger = more fits on screen. */
    private static final int DESKTOP_WIDTH = 1100;

    /** Feed categories: {label, url}. Edit this list to add or change chips. */
    private static final String[][] CATS = {
            {"For You", "https://www.tiktok.com/foryou"},
            {"Editing", "https://www.tiktok.com/tag/editing"},
            {"AMV", "https://www.tiktok.com/tag/amv"},
            {"Anime", "https://www.tiktok.com/tag/anime"},
            {"Phonk", "https://www.tiktok.com/tag/phonk"},
            {"CapCut", "https://www.tiktok.com/tag/capcut"},
    };

    private WebView web;
    private ProgressBar progress;
    private ValueCallback<Uri[]> chooser;
    private boolean loginMode;
    /** Feed mode: plain TikTok For You feed (swipe shorts), no Studio tweaks. */
    private boolean feedMode;
    private boolean plain() { return loginMode || feedMode; }
    private boolean use720;
    /** true = desktop web view (wide page), false = normal mobile page. Saved between launches. */
    private boolean webView = true;
    private TextView webToggle;
    private ObjectAnimator pulse;
    // Dynamic Island (top bar, right side)
    private LinearLayout island;
    private View islandDot;
    private TextView islandText;
    /** HQ flow: first picked video makes the page refresh, the second pick uploads. */
    private boolean firstPicked = false;
    private static final String GREEN = "#3DFF9A";
    private static final String RED = "#FF4D5E";
    private static final String AMBER = "#FFC145";
    private SharedPreferences prefs;
    private String coreJs;
    private String coreFor;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable pollLogin = new Runnable() {
        @Override
        public void run() {
            if (isLoggedIn()) {
                CookieManager.getInstance().flush();
                setResult(RESULT_OK);
                finish();
                return;
            }
            handler.postDelayed(this, 1500);
        }
    };

    private final ActivityResultLauncher<Intent> picker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Uri[] uris = WebChromeClient.FileChooserParams.parseResult(
                        result.getResultCode(), result.getData());
                if (chooser != null) {
                    chooser.onReceiveValue(uris);
                    chooser = null;
                }
                if (uris != null && uris.length > 0) onVideoPicked();
            });

    static boolean isLoggedIn() {
        String c = CookieManager.getInstance().getCookie("https://www.tiktok.com");
        return c != null && c.contains("sessionid=");
    }

    /** Makes the desktop TikTok page fit the phone screen width instead of being cut off. */
    private void fitDesktop(WebView v) {
        if (plain() || !webView) return;
        v.evaluateJavascript("(function(){var m=document.querySelector('meta[name=viewport]');"
                + "if(!m){m=document.createElement('meta');m.name='viewport';"
                + "(document.head||document.documentElement).appendChild(m)}"
                + "var c='width=" + DESKTOP_WIDTH + "';if(m.content!==c)m.content=c})()", null);
    }

    /** Applies the Web view ON/OFF choice to the WebView settings. */
    private void applyMode() {
        WebSettings s = web.getSettings();
        if (plain()) {
            s.setUserAgentString(MOBILE_UA);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(false);
            s.setTextZoom(100);
            return;
        }
        if (webView) {
            s.setUserAgentString(DESKTOP_UA);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            s.setSupportZoom(true);
            s.setBuiltInZoomControls(true);
            s.setDisplayZoomControls(false);
        } else {
            s.setUserAgentString(MOBILE_UA);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(false);
            s.setSupportZoom(false);
            s.setBuiltInZoomControls(false);
            s.setDisplayZoomControls(false);
        }
        s.setTextZoom(100);
        if (webToggle != null) {
            webToggle.setText(webView ? "Web view: ON" : "Web view: OFF");
            webToggle.setTextColor(webView ? Color.WHITE : Color.parseColor("#9B9BA3"));
        }
    }

    private String loadAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return o.toString("UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    /** 720p method: injects core.js (from the Nexora Pro extension) into the TikTok Studio upload page. */
    private void injectCore(final WebView v) {
        if (plain() || !use720) return;
        final String url = v.getUrl();
        if (url == null || !url.matches("^https://www\\.tiktok\\.com/.*upload.*")) return;
        if (url.equals(coreFor)) return;
        if (coreJs == null) coreJs = loadAsset("core.js");
        if (coreJs == null) return;
        coreFor = url;
        v.evaluateJavascript("typeof window.activateUploader === 'function'", r -> {
            if (!"true".equals(r)) v.evaluateJavascript(coreJs, null);
            v.evaluateJavascript("window.activateUploader && window.activateUploader('old')", null);
        });
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    /** Updates the Dynamic Island: text, dot colour, with a small expand animation. */
    private void setIsland(String text, String color, boolean animate) {
        if (island == null) return;
        if (animate) TransitionManager.beginDelayedTransition((ViewGroup) island.getParent());
        islandText.setText(text);
        ((GradientDrawable) islandDot.getBackground()).setColor(Color.parseColor(color));
        if (animate) {
            island.setScaleX(0.85f);
            island.setScaleY(0.85f);
            island.animate().scaleX(1f).scaleY(1f).setDuration(280)
                    .setInterpolator(new OvershootInterpolator(2f)).start();
        }
        if (pulse != null) pulse.cancel();
        islandDot.setAlpha(1f);
        pulse = ObjectAnimator.ofFloat(islandDot, "alpha", 1f, 0.3f);
        pulse.setDuration(900);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.start();
    }

    private void islandReady(boolean animate) {
        if (use720) setIsland("720p", RED, animate);
        else setIsland("120 FPS Upload", GREEN, animate);
    }

    /** Called when a video was chosen in the TikTok upload page. */
    private void onVideoPicked() {
        if (plain() || island == null) return;
        if (use720) {
            setIsland("720p \u00b7 Uploading", RED, true);
            return;
        }
        if (!firstPicked) {
            firstPicked = true;
            setIsland("Crashing", RED, true);
            handler.postDelayed(() -> {
                coreFor = null;
                web.reload();
                setIsland("Select video again", AMBER, true);
            }, 1400);
        } else {
            setIsland("Uploading", GREEN, true);
        }
    }

    private void styleChip(TextView c, boolean on) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        bg.setColor(Color.parseColor(on ? "#FFFFFF" : "#1D1D20"));
        c.setBackground(bg);
        c.setTextColor(on ? Color.BLACK : Color.WHITE);
    }

    private TextView barButton(String label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), 0, dp(16), 0);
        t.setOnClickListener(l);
        return t;
    }

    /** Opens non-web links (TikTok app deep links, intent:// links) outside the WebView. */
    private boolean launchExternal(String url) {
        String lower = url.toLowerCase();
        if (feedMode) {
            // stay inside Nexora: ignore "open in app" links, only follow a web fallback
            if (lower.startsWith("intent:")) {
                try {
                    String fb = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                            .getStringExtra("browser_fallback_url");
                    if (fb != null && fb.startsWith("http")) web.loadUrl(fb);
                } catch (Exception ignored) { }
            }
            return true;
        }
        if (lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("content:")) {
            return true;
        }
        try {
            Intent i = lower.startsWith("intent:")
                    ? Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                    : new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.setComponent(null);
            i.setSelector(null);
            startActivity(i);
        } catch (Exception e) {
            if (lower.startsWith("intent:")) {
                try {
                    String fb = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                            .getStringExtra("browser_fallback_url");
                    if (fb != null && fb.startsWith("http")) web.loadUrl(fb);
                } catch (Exception ignored) { }
            }
        }
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String mode = getIntent().getStringExtra("mode");
        loginMode = "login".equals(mode);
        feedMode = "feed".equals(mode);
        use720 = "720".equals(getIntent().getStringExtra("method"));
        String startUrl = loginMode ? LOGIN_URL : (feedMode ? FEED_URL : UPLOAD_URL);
        prefs = getSharedPreferences("nexora_studio", MODE_PRIVATE);
        webView = prefs.getBoolean("web_view", true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#0E0E0E"));

        TextView close = barButton("\u2715", v -> finish());
        TextView title = new TextView(this);
        title.setText(loginMode ? "Connect TikTok" : feedMode ? "TikTok Feed" : (use720 ? "TikTok Studio" : "TikTok Studio"));
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setGravity(Gravity.CENTER);
        title.setSingleLine(true);
        TextView reload = barButton("\u27F3", v -> web.reload());
        if (!plain()) {
            webToggle = barButton("", v -> {
                webView = !webView;
                prefs.edit().putBoolean("web_view", webView).apply();
                coreFor = null;
                applyMode();
                web.reload();
            });
            webToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            webToggle.setPadding(dp(10), 0, dp(10), 0);
        }

        bar.addView(close, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(52)));
        bar.addView(title, new LinearLayout.LayoutParams(0, dp(52), 1f));
        if (!plain()) {
            island = new LinearLayout(this);
            island.setOrientation(LinearLayout.HORIZONTAL);
            island.setGravity(Gravity.CENTER_VERTICAL);
            island.setPadding(dp(11), 0, dp(14), 0);
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(Color.BLACK);
            pill.setCornerRadius(dp(20));
            pill.setStroke(dp(1), Color.parseColor("#2C2C31"));
            island.setBackground(pill);
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(Color.parseColor(GREEN));
            islandDot = new View(this);
            islandDot.setBackground(dg);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(9), dp(9));
            dlp.setMargins(0, 0, dp(8), 0);
            island.addView(islandDot, dlp);
            islandText = new TextView(this);
            islandText.setTextColor(Color.WHITE);
            islandText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            islandText.setSingleLine(true);
            islandText.setTypeface(islandText.getTypeface(), android.graphics.Typeface.BOLD);
            island.addView(islandText, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (webToggle != null) {
            bar.addView(webToggle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(52)));
        }
        bar.addView(reload, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(52)));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);

        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);

        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        root.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));
        if (feedMode) {
            HorizontalScrollView sv = new HorizontalScrollView(this);
            sv.setHorizontalScrollBarEnabled(false);
            sv.setBackgroundColor(Color.parseColor("#0E0E0E"));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(10), dp(6), dp(10), dp(6));
            final TextView[] chips = new TextView[CATS.length];
            for (int i = 0; i < CATS.length; i++) {
                final int idx = i;
                TextView c = new TextView(this);
                c.setText(CATS[i][0]);
                c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                c.setTypeface(c.getTypeface(), android.graphics.Typeface.BOLD);
                c.setPadding(dp(16), dp(8), dp(16), dp(8));
                c.setOnClickListener(v -> {
                    for (int k = 0; k < chips.length; k++) styleChip(chips[k], k == idx);
                    web.loadUrl(CATS[idx][1]);
                });
                chips[i] = c;
                styleChip(c, i == 0);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.setMargins(dp(4), 0, dp(4), 0);
                row.addView(c, clp);
            }
            sv.addView(row);
            root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        }

        FrameLayout host = new FrameLayout(this);
        host.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (island != null) {
            // Dynamic Island floats at the top-right of the page
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(36), Gravity.TOP | Gravity.END);
            flp.setMargins(0, dp(10), dp(10), 0);
            host.addView(island, flp);
            islandReady(false);
            island.post(() -> islandReady(true));
        }
        root.addView(host, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        applyMode();

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                String scheme = request.getUrl().getScheme();
                if (scheme == null) return true;
                if (scheme.equals("http") || scheme.equals("https")
                        || scheme.equals("about") || scheme.equals("blob") || scheme.equals("data")) {
                    return false;
                }
                return launchExternal(url);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                coreFor = null;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                CookieManager.getInstance().flush();
                fitDesktop(view);
                injectCore(view);
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                if (newProgress > 30) {
                    fitDesktop(view);
                    injectCore(view);
                }
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }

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
                if (web.canGoBack()) {
                    web.goBack();
                } else {
                    finish();
                }
            }
        });

        web.loadUrl(startUrl);
        if (loginMode) handler.postDelayed(pollLogin, 1500);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onPause() {
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (pulse != null) pulse.cancel();
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }
}
