package com.hb.gamespace;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Toast;

/** Shared premium nav bar, direction-aware transitions, entrance animations and helpers. */
public abstract class BaseActivity extends Activity {

    private static final Class<?>[] SCREENS = {HomeActivity.class, GamesActivity.class,
            GameModeActivity.class, MacroActivity.class, PerformanceActivity.class, SettingsActivity.class};

    protected NavBarView navBar;

    /** 0 Home, 1 Games, 2 Mode, 3 Macro, 4 Perf, 5 Settings (no tab). */
    protected abstract int navIndex();

    protected void setupNav() {
        navBar = (NavBarView) findViewById(R.id.navBar);
        int idx = navIndex();
        navBar.setSelectedIndex(idx < 5 ? idx : -1);
        navBar.setPulsing(GameModeController.isOn(this));
        navBar.setOnTabListener(new NavBarView.OnTabListener() {
            @Override
            public void onTab(int index) {
                go(SCREENS[index]);
            }
        });
        Fx.pressAll(findViewById(android.R.id.content));
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncNavPulse();
    }

    protected void syncNavPulse() {
        if (navBar != null) navBar.setPulsing(GameModeController.isOn(this));
    }

    private static int indexOf(Class<?> c) {
        for (int i = 0; i < SCREENS.length; i++) {
            if (SCREENS[i] == c) return i;
        }
        return 0;
    }

    protected void go(Class<?> target) {
        if (target == getClass()) return;
        int from = indexOf(getClass());
        int to = indexOf(target);
        Intent i = new Intent(this, target);
        if (target == HomeActivity.class) {
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        startActivity(i);
        if (to > from) overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        else overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        if (!(this instanceof HomeActivity)) finish();
    }

    @Override
    public void onBackPressed() {
        if (this instanceof HomeActivity) {
            super.onBackPressed();
        } else {
            go(HomeActivity.class);
        }
    }

    protected void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    protected int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /** Staggered fade + rise + soft scale entrance for cards. */
    protected void animateIn(View... views) {
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            if (v == null) continue;
            v.setAlpha(0f);
            v.setTranslationY(dp(28));
            v.setScaleX(0.96f);
            v.setScaleY(0.96f);
            v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setStartDelay(120L + i * 80L).setDuration(450L)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
    }
}
