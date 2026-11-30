package com.hb.gamespace;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

public class HomeActivity extends BaseActivity {

    private PowerButtonView power;
    private TextView tvModeStatus, tvLaunches, tvSessions, tvTime, tvBattery, tvRam, tvLibrary, tvNoRecent, tvNoGames;
    private GaugeView gBattery, gRam, gTemp;
    private LinearLayout recentContainer, gamesRow;
    private View cardSetup, cardMsg;
    private TextView tvMsgBanner;
    private boolean tilesAnimated = false;

    @Override
    protected int navIndex() {
        return 0;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        setupNav();

        power = (PowerButtonView) findViewById(R.id.powerHome);
        tvModeStatus = (TextView) findViewById(R.id.tvModeStatus);
        tvLaunches = (TextView) findViewById(R.id.tvStatLaunches);
        tvSessions = (TextView) findViewById(R.id.tvStatSessions);
        tvTime = (TextView) findViewById(R.id.tvStatTime);
        tvBattery = (TextView) findViewById(R.id.tvBattery);
        tvRam = (TextView) findViewById(R.id.tvRam);
        tvLibrary = (TextView) findViewById(R.id.tvLibrary);
        tvNoRecent = (TextView) findViewById(R.id.tvNoRecent);
        tvNoGames = (TextView) findViewById(R.id.tvNoGames);
        gBattery = (GaugeView) findViewById(R.id.gBattery);
        gRam = (GaugeView) findViewById(R.id.gRam);
        gTemp = (GaugeView) findViewById(R.id.gTemp);
        recentContainer = (LinearLayout) findViewById(R.id.recentContainer);
        gamesRow = (LinearLayout) findViewById(R.id.gamesRow);
        cardSetup = findViewById(R.id.cardSetup);
        cardMsg = findViewById(R.id.cardMsg);
        tvMsgBanner = (TextView) findViewById(R.id.tvMsgBanner);
        findViewById(R.id.btnMsgRead).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(AccountActivity.class);
            }
        });
        findViewById(R.id.btnLinkGames).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(GamesActivity.class);
            }
        });
        findViewById(R.id.btnLinkMode).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(GameModeActivity.class);
            }
        });
        findViewById(R.id.btnLinkPerf).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(PerformanceActivity.class);
            }
        });
        findViewById(R.id.btnSetup).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, SetupActivity.class));
            }
        });

        power.setOnToggleListener(new PowerButtonView.OnToggleListener() {
            @Override
            public void onToggle(boolean on) {
                if (on) GameModeController.enable(HomeActivity.this);
                else GameModeController.disable(HomeActivity.this);
                refresh();
            }
        });

        findViewById(R.id.btnSettingsHome).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(SettingsActivity.class);
            }
        });
        findViewById(R.id.tvSeeAll).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(GamesActivity.class);
            }
        });

        animateIn(findViewById(R.id.cardHeader), findViewById(R.id.cardMode), findViewById(R.id.cardStats),
                findViewById(R.id.cardGames), findViewById(R.id.cardRecent), findViewById(R.id.cardSystem));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Prefs.get(this).getBoolean(Prefs.K_SCANNED, false)) {
            GameStore.scanAndAdd(this);
        }
        OverlayService.ensureWatch(this);
        AdManager.refresh(this, false);
        MessageManager.refresh(this, new Runnable() {
            @Override
            public void run() {
                updateMsgBanner();
                syncNavBadge();
            }
        });
        refresh();
        updateMsgBanner();
    }

    private void updateMsgBanner() {
        int n = MessageManager.unread;
        cardMsg.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        tvMsgBanner.setText(n == 1 ? "You have 1 new message from the admin" : "You have " + n + " new messages from the admin");
    }

    private void refresh() {
        boolean on = GameModeController.isOn(this);
        boolean needSetup = !OverlayService.canDraw(this) || !OverlayService.hasUsageAccess(this);
        cardSetup.setVisibility(needSetup ? View.VISIBLE : View.GONE);
        power.setOn(on, false);
        tvModeStatus.setText(on ? "ACTIVE · monitoring on" : "OFF");
        tvModeStatus.setTextColor(on ? 0xFF3DDC84 : 0xFFA99BC4);
        syncNavPulse();

        Fx.countUp(tvLaunches, GameStore.totalLaunches(this));
        Fx.countUp(tvSessions, Prefs.get(this).getInt(Prefs.K_MODE_SESSIONS, 0));
        tvTime.setText(SystemStats.fmtDuration(GameModeController.totalMs(this)));

        tvBattery.setText(SystemStats.batteryLine(SystemStats.battery(this)));
        long[] ram = SystemStats.ram(this);
        tvRam.setText(SystemStats.ramLine(ram));
        Intent bi = SystemStats.battery(this);
        int bp = Math.max(0, SystemStats.batteryPercent(bi));
        gBattery.setValue(bp / 100f, bp + "%", bp < 20 ? 0xFFFF5470 : 0xFF3DDC84);
        int rp = SystemStats.ramUsedPercent(ram);
        gRam.setValue(rp / 100f, rp + "%", rp > 85 ? 0xFFFF5470 : (rp > 70 ? 0xFFFFC857 : Skin.ACCENT_SOFT));
        float tc = SystemStats.batteryTempC(bi);
        gTemp.setValue(tc < 0 ? 0f : Math.min(1f, tc / 60f),
                tc < 0 ? "n/a" : String.format(Locale.US, "%.0f°", tc),
                tc > 42 ? 0xFFFF5470 : Skin.ACCENT);

        buildTiles();
        buildRecent();
    }

    private void buildTiles() {
        List<String> games = GameStore.getGames(this);
        tvLibrary.setText("YOUR GAMES · " + games.size());
        tvNoGames.setVisibility(games.isEmpty() ? View.VISIBLE : View.GONE);
        gamesRow.removeAllViews();
        PackageManager pm = getPackageManager();
        for (int i = 0; i < games.size(); i++) {
            final String pkg = games.get(i);
            View t = getLayoutInflater().inflate(R.layout.item_tile, gamesRow, false);
            ImageView ic = (ImageView) t.findViewById(R.id.tIcon);
            TextView nm = (TextView) t.findViewById(R.id.tName);
            try {
                ic.setImageDrawable(pm.getApplicationIcon(pkg));
            } catch (PackageManager.NameNotFoundException e) {
                ic.setImageResource(R.drawable.hb_logo);
            }
            nm.setText(GameStore.label(this, pkg));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!GameStore.launchWithAd(HomeActivity.this, pkg)) toast("Could not open this game.");
                }
            });
            Fx.press(t);
            if (!tilesAnimated) {
                t.setAlpha(0f);
                t.setTranslationX(dp(36));
                t.animate().alpha(1f).translationX(0f).setStartDelay(350L + i * 60L).setDuration(380L)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
            }
            gamesRow.addView(t);
        }
        if (!games.isEmpty()) tilesAnimated = true;
    }

    private void buildRecent() {
        recentContainer.removeAllViews();
        List<String> recent = GameStore.recent(this, 4);
        tvNoRecent.setVisibility(recent.isEmpty() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < recent.size(); i++) {
            final String pkg = recent.get(i);
            View row = getLayoutInflater().inflate(R.layout.item_game, recentContainer, false);
            GameAdapter.bind(this, row, pkg);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) row.getLayoutParams();
            lp.bottomMargin = dp(10);
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!GameStore.launchWithAd(HomeActivity.this, pkg)) toast("Could not open this game.");
                    else refresh();
                }
            });
            Fx.press(row);
            recentContainer.addView(row);
        }
    }
}
