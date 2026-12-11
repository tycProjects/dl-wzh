package com.myautodraw;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Màn GETKEY: mở web lấy key NGAY TRONG APP (không phụ thuộc trình duyệt).
 * Khi web phát key, trang tự gọi Android.onKey(...) -> lưu key + quay về màn đăng nhập.
 */
public class GetKeyActivity extends Activity {

    private WebView web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        float d = getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * d);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#06140e"));

        // -------- premium header --------
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackgroundColor(Color.parseColor("#0a1f16"));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(pad, Math.round(10 * d), pad, Math.round(10 * d));

        // Back button (glass circle)
        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextColor(Color.parseColor("#F8FBFF"));
        back.setTextSize(28);
        back.setGravity(Gravity.CENTER);
        back.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable backBg = new GradientDrawable();
        backBg.setColor(Color.parseColor("#22FFFFFF"));
        backBg.setCornerRadius(22 * d);
        backBg.setStroke(Math.round(1 * d), Color.parseColor("#66FFD166"));
        back.setBackground(backBg);
        int btn = Math.round(40 * d);
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(btn, btn);
        backLp.rightMargin = Math.round(10 * d);
        bar.addView(back, backLp);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // Title block
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("🎁 LẤY KEY MIỄN PHÍ");
        title.setTextColor(Color.WHITE);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleBox.addView(title);

        TextView sub = new TextView(this);
        sub.setText("KHUY · KEY SYSTEM · NOEL");
        sub.setTextColor(Color.parseColor("#FFD166"));
        sub.setTextSize(10);
        sub.setTypeface(Typeface.DEFAULT_BOLD);
        titleBox.addView(sub);

        bar.addView(titleBox, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Live badge
        TextView live = new TextView(this);
        live.setText("❄ LIVE");
        live.setTextColor(Color.parseColor("#3BD98B"));
        live.setTextSize(10);
        live.setTypeface(Typeface.DEFAULT_BOLD);
        live.setGravity(Gravity.CENTER);
        live.setPadding(Math.round(10 * d), Math.round(5 * d), Math.round(10 * d), Math.round(5 * d));
        GradientDrawable liveBg = new GradientDrawable();
        liveBg.setColor(Color.parseColor("#2200E676"));
        liveBg.setCornerRadius(20 * d);
        liveBg.setStroke(Math.round(1 * d), Color.parseColor("#5500E676"));
        live.setBackground(liveBg);
        LinearLayout.LayoutParams liveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        liveLp.rightMargin = Math.round(8 * d);
        bar.addView(live, liveLp);

        // Reload button
        TextView reload = new TextView(this);
        reload.setText("↻");
        reload.setTextColor(Color.parseColor("#F8FBFF"));
        reload.setTextSize(20);
        reload.setGravity(Gravity.CENTER);
        GradientDrawable reloadBg = new GradientDrawable();
        reloadBg.setColor(Color.parseColor("#22FFFFFF"));
        reloadBg.setCornerRadius(22 * d);
        reloadBg.setStroke(Math.round(1 * d), Color.parseColor("#66FFD166"));
        reload.setBackground(reloadBg);
        bar.addView(reload, new LinearLayout.LayoutParams(btn, btn));
        reload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (web != null) web.reload();
            }
        });

        head.addView(bar);

        // Accent gradient line under header
        View accent = new View(this);
        GradientDrawable line = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00E8283A, 0xFFE8283A, 0xFFFFD166, 0xFF1FA35B, 0x001FA35B});
        accent.setBackground(line);
        head.addView(accent, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(2.5f * d)));

        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // -------- WebView --------
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#06140e"));
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        if (Build.VERSION.SDK_INT >= 21) {
            ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        }
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // Auto-detect key from page and bridge to app
                view.evaluateJavascript(
                        "(function(){"
                                + "var last='';"
                                + "setInterval(function(){"
                                + "var el=document.getElementById('keyVal');"
                                + "if(!el)return;"
                                + "var t=(el.textContent||'').trim();"
                                + "if(t!==last&&/^KHUY-/.test(t)){last=t;"
                                + "try{Android.onKey(t)}catch(e){}}"
                                + "},600);"
                                + "})()", null);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url == null) return false;
                // TikTok / external links open outside
                if (url.contains("tiktok.com") || url.contains("vm.tiktok.com")
                        || url.startsWith("intent:") || url.startsWith("market:")) {
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Exception e) {
                    }
                    return true;
                }
                return false;
            }
        });

        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        web.loadUrl(KeyAuth.GETKEY_URL);
    }

    public class Bridge {
        @JavascriptInterface
        public void openUrl(final String url) {
            if (url == null) return;
            final String u = url.trim();
            if (!u.startsWith("http")) return;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Exception e) {
                    }
                }
            });
        }

        @JavascriptInterface
        public void onKey(final String key) {
            if (key == null) return;
            final String k = key.trim();
            if (!k.startsWith("KHUY-")) return;
            try {
                SharedPreferences sp = getSharedPreferences("autodraw_prefs", MODE_PRIVATE);
                sp.edit().putString("saved_key", k).putBoolean("pending_apply", true).apply();
            } catch (Exception e) {
            }
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(GetKeyActivity.this, "Đã nhận key ✓ Tự điền vào ô đăng nhập", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.setVisibility(View.GONE);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
