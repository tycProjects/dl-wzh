package com.myautodraw;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.app.Activity;
import android.widget.TextView;

public class SplashActivity extends Activity {
    private static final long LOAD_MS = 2800L;
    private final Handler h = new Handler(Looper.getMainLooper());
    private ValueAnimator progressAnim;
    private boolean left = false;

    private static final String[] STEPS = {
            "Đang khởi tạo...",
            "Tải tài nguyên...",
            "Nạp lõi C++ & bộ vẽ...",
            "Sẵn sàng!"
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_splash);

        final View logoBox = findViewById(R.id.splashLogoBox);
        final View title = findViewById(R.id.splashTitle);
        final View sub = findViewById(R.id.splashSub);
        final View bottom = findViewById(R.id.splashBottom);
        final GradientProgressView bar = (GradientProgressView) findViewById(R.id.splashBar);
        final TextView status = (TextView) findViewById(R.id.splashStatus);
        final TextView percent = (TextView) findViewById(R.id.splashPercent);

        final TextView cd = (TextView) findViewById(R.id.txtCountdown);
        cd.setText(countdownText());

        float d = getResources().getDisplayMetrics().density;
        logoBox.setAlpha(0f);
        logoBox.setScaleX(0.4f);
        logoBox.setScaleY(0.4f);
        title.setAlpha(0f);
        title.setTranslationY(24f * d);
        sub.setAlpha(0f);
        sub.setTranslationY(24f * d);
        bottom.setAlpha(0f);

        logoBox.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(700)
                .setInterpolator(new OvershootInterpolator(1.4f)).start();
        title.animate().alpha(1f).translationY(0f).setStartDelay(350).setDuration(550)
                .setInterpolator(new DecelerateInterpolator()).start();
        sub.animate().alpha(1f).translationY(0f).setStartDelay(500).setDuration(550)
                .setInterpolator(new DecelerateInterpolator()).start();
        bottom.animate().alpha(1f).setStartDelay(650).setDuration(500).start();

        progressAnim = ValueAnimator.ofFloat(0f, 1f);
        progressAnim.setDuration(LOAD_MS);
        progressAnim.setStartDelay(500);
        progressAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        progressAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float v = (Float) a.getAnimatedValue();
                bar.setProgress(v);
                percent.setText(Math.round(v * 100) + "%");
                int i = Math.min(STEPS.length - 1, (int) (v * STEPS.length));
                status.setText(STEPS[i]);
            }
        });
        progressAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                if (left) return;
                h.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        goNext();
                    }
                }, 250);
            }
        });
        progressAnim.start();
    }

    /** Dem nguoc den 25/12 (hoac loi chuc neu dang la Giang Sinh / sau Noel). */
    private String countdownText() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int y = now.get(java.util.Calendar.YEAR);
        java.util.Calendar x = java.util.Calendar.getInstance();
        x.set(y, java.util.Calendar.DECEMBER, 25, 0, 0, 0);
        long days = (x.getTimeInMillis() - now.getTimeInMillis()) / 86400000L;
        int m = now.get(java.util.Calendar.MONTH), dd = now.get(java.util.Calendar.DAY_OF_MONTH);
        if (m == java.util.Calendar.DECEMBER && (dd == 24 || dd == 25)) return "🎅 Merry Christmas! Chúc bạn Giáng Sinh vui vẻ";
        if (m == java.util.Calendar.DECEMBER && dd > 25) return "🎆 Chúc mừng năm mới " + (y + 1);
        if (days >= 0 && m == java.util.Calendar.DECEMBER) return "🎁 Còn " + (days + 1) + " ngày đến Giáng Sinh";
        return "🎄 Giáng Sinh " + y + " đang đến...";
    }

    private void goNext() {
        if (left || isFinishing()) return;
        left = true;
        startActivity(new Intent(this, LoginActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    @Override
    protected void onDestroy() {
        left = true;
        if (progressAnim != null) progressAnim.cancel();
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
