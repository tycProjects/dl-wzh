package com.hb.gamespace;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.OvershootInterpolator;

public class SplashActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private ValueAnimator breathe;
    private final Runnable next = new Runnable() {
        @Override
        public void run() {
            boolean needSetup = !Prefs.get(SplashActivity.this).getBoolean(Prefs.K_SETUP_DONE, false);
            Intent go;
            if (needSetup) {
                go = new Intent(SplashActivity.this, SetupActivity.class).putExtra("from_splash", true);
            } else {
                go = AdManager.buildIntent(SplashActivity.this, "app_open", HomeActivity.class.getName(), null);
                if (go == null) go = new Intent(SplashActivity.this, HomeActivity.class);
            }
            startActivity(go);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        final View logo = findViewById(R.id.splashLogo);
        View tag = findViewById(R.id.splashTag);
        logo.setAlpha(0f);
        logo.setScaleX(0.6f);
        logo.setScaleY(0.6f);
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(800L)
                .setInterpolator(new OvershootInterpolator(1.4f)).start();
        tag.setAlpha(0f);
        tag.setTranslationY(30f);
        tag.animate().alpha(1f).translationY(0f).setStartDelay(500L).setDuration(600L).start();

        breathe = ValueAnimator.ofFloat(1f, 1.05f);
        breathe.setStartDelay(900L);
        breathe.setDuration(800L);
        breathe.setRepeatMode(ValueAnimator.REVERSE);
        breathe.setRepeatCount(ValueAnimator.INFINITE);
        breathe.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float s = (Float) a.getAnimatedValue();
                logo.setScaleX(s);
                logo.setScaleY(s);
            }
        });
        breathe.start();

        AdManager.refresh(this, true);
        MessageManager.refresh(this, null);
        handler.postDelayed(next, 2000L);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(next);
        if (breathe != null) breathe.cancel();
        super.onDestroy();
    }
}
