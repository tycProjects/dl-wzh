package com.hb.gamespace;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Full-screen ad with a visible "Skip in N s" countdown set by the admin. */
public class AdActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AdManager.Ad ad;
    private int remaining;
    private boolean skippable = false;
    private boolean finished = false;
    private TextView skipChip;
    private FrameLayout stage;
    private VideoView video;
    private WebView web;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (finished) return;
            remaining--;
            updateSkip();
            if (remaining > 0) handler.postDelayed(this, 1000L);
        }
    };

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            ad = AdManager.Ad.fromJson("ad", new JSONObject(getIntent().getStringExtra("ad")));
        } catch (Exception e) {
            ad = null;
        }
        if (ad == null) {
            finishAd();
            return;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        stage = new FrameLayout(this);
        root.addView(stage, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0x66000000);
        top.setPadding(dp(14), dp(34), dp(14), dp(10));
        TextView badge = new TextView(this);
        badge.setText("AD");
        badge.setTextColor(0xFFFFFFFF);
        badge.setTextSize(11f);
        badge.setTypeface(null, android.graphics.Typeface.BOLD);
        badge.setBackgroundResource(R.drawable.bg_chip);
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));
        top.addView(badge);
        TextView title = new TextView(this);
        title.setText(ad.title);
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(14f);
        title.setSingleLine(true);
        title.setPadding(dp(10), 0, dp(10), 0);
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        skipChip = new TextView(this);
        skipChip.setTextColor(0xFFFFFFFF);
        skipChip.setTextSize(14f);
        skipChip.setTypeface(null, android.graphics.Typeface.BOLD);
        skipChip.setBackgroundResource(R.drawable.bg_button_outline);
        skipChip.setPadding(dp(14), dp(8), dp(14), dp(8));
        top.addView(skipChip);
        root.addView(top, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        if (ad.clickUrl.length() > 0) {
            TextView more = new TextView(this);
            more.setText("Learn more");
            more.setTextColor(0xFFFFFFFF);
            more.setTextSize(15f);
            more.setTypeface(null, android.graphics.Typeface.BOLD);
            more.setBackgroundResource(R.drawable.bg_button);
            more.setGravity(Gravity.CENTER);
            more.setPadding(dp(28), dp(12), dp(28), dp(12));
            more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openLink();
                }
            });
            FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            ml.bottomMargin = dp(36);
            root.addView(more, ml);
        }
        setContentView(root);

        remaining = Math.max(0, ad.skipAfter);
        updateSkip();
        if (remaining > 0) handler.postDelayed(tick, 1000L);
        buildStage();
    }

    private void updateSkip() {
        if (remaining > 0) {
            skippable = false;
            skipChip.setText("Skip in " + remaining + "s");
            skipChip.setAlpha(0.8f);
            skipChip.setOnClickListener(null);
            skipChip.setClickable(false);
        } else {
            skippable = true;
            skipChip.setText("Skip ›");
            skipChip.setAlpha(1f);
            skipChip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finishAd();
                }
            });
        }
    }

    private void openLink() {
        if (ad == null || ad.clickUrl.length() == 0) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(ad.clickUrl)));
        } catch (Exception ignored) {
            // no browser
        }
    }

    private void buildStage() {
        String type = ad.type;
        if ("video".equals(type)) {
            video = new VideoView(this);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER);
            stage.addView(video, lp);
            video.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                    finishAd();
                    return true;
                }
            });
            video.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(android.media.MediaPlayer mp) {
                    finishAd();
                }
            });
            video.setVideoURI(Uri.parse(ad.mediaUrl));
            video.start();
        } else if ("web".equals(type)) {
            web = new WebView(this);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setAllowFileAccess(false);
            web.setWebViewClient(new WebViewClient());
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
            lp.topMargin = dp(80);
            stage.addView(web, lp);
            web.loadUrl(ad.mediaUrl);
        } else if ("text".equals(type)) {
            TextView t = new TextView(this);
            t.setText(ad.title + "\n\n" + ad.text);
            t.setTextColor(0xFFFFFFFF);
            t.setTextSize(20f);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(28), dp(90), dp(28), dp(90));
            stage.addView(t, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        } else {
            final ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            stage.addView(iv, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            iv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openLink();
                }
            });
            final String url = ad.mediaUrl;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    Bitmap bmp = null;
                    HttpURLConnection con = null;
                    try {
                        con = (HttpURLConnection) new URL(url).openConnection();
                        con.setConnectTimeout(8000);
                        con.setReadTimeout(8000);
                        InputStream in = con.getInputStream();
                        BitmapFactory.Options o = new BitmapFactory.Options();
                        o.inSampleSize = 1;
                        bmp = BitmapFactory.decodeStream(in, null, o);
                        in.close();
                    } catch (Throwable e) {
                        bmp = null;
                    } finally {
                        if (con != null) con.disconnect();
                    }
                    final Bitmap result = bmp;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (finished) return;
                            if (result != null) iv.setImageBitmap(result);
                            else finishAd();
                        }
                    });
                }
            }).start();
        }
    }

    @Override
    public void onBackPressed() {
        if (skippable) finishAd();
        else Toast.makeText(this, "You can skip this ad in " + remaining + "s", Toast.LENGTH_SHORT).show();
    }

    private void finishAd() {
        if (finished) return;
        finished = true;
        handler.removeCallbacks(tick);
        try {
            if (video != null) video.stopPlayback();
            if (web != null) web.destroy();
        } catch (Exception ignored) {
            // already released
        }
        Intent in = getIntent();
        String pkg = in == null ? null : in.getStringExtra("launch");
        String next = in == null ? null : in.getStringExtra("next");
        if (pkg != null) {
            GameStore.launch(this, pkg);
        } else {
            try {
                startActivity(new Intent(this, Class.forName(next == null ? HomeActivity.class.getName() : next)));
            } catch (Exception e) {
                startActivity(new Intent(this, HomeActivity.class));
            }
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        super.onDestroy();
    }
}
