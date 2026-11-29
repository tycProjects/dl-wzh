package com.hb.gamespace;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.TextView;

public class SettingsActivity extends BaseActivity {

    private Switch swAutoDnd, swShizuku, swBubble, swWatch;
    private Button btnBubbleNow;
    private TextView tvDnd, tvWrite, tvAccess;
    private boolean binding = false;

    @Override
    protected int navIndex() {
        return 5;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        setupNav();

        swAutoDnd = (Switch) findViewById(R.id.swSettingsAutoDnd);
        swShizuku = (Switch) findViewById(R.id.swShizuku);
        tvDnd = (TextView) findViewById(R.id.tvPermDnd);
        tvWrite = (TextView) findViewById(R.id.tvPermWrite);
        tvAccess = (TextView) findViewById(R.id.tvPermAccess);

        swAutoDnd.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                if (!binding) Prefs.get(SettingsActivity.this).edit().putBoolean(Prefs.K_AUTO_DND, on).apply();
            }
        });
        swShizuku.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                if (!binding) Prefs.get(SettingsActivity.this).edit().putBoolean(Prefs.K_SHIZUKU, on).apply();
            }
        });

        findViewById(R.id.btnPermDnd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            }
        });
        findViewById(R.id.btnPermWrite).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        findViewById(R.id.btnPermAccess).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });

        findViewById(R.id.btnResetStats).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm("Reset gaming statistics?", "Launch counts, recent games and Gaming Mode time will be cleared.",
                        new Runnable() {
                            @Override
                            public void run() {
                                GameStore.resetStats(SettingsActivity.this);
                                toast("Statistics reset.");
                            }
                        });
            }
        });
        findViewById(R.id.btnClearGames).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm("Clear game list?", "Your games stay installed. They are only removed from My Games.",
                        new Runnable() {
                            @Override
                            public void run() {
                                GameStore.saveGames(SettingsActivity.this, new java.util.ArrayList<String>());
                                toast("Game list cleared.");
                            }
                        });
            }
        });

        ((TextView) findViewById(R.id.tvAbout)).setText("HB GAME SPACE v1.0\nPackage: com.hb.gamespace\n\n"
                + "No background services. Monitoring runs only while a screen that shows it is open "
                + "(and, for Gaming Mode, only while Gaming Mode is ON). The app never force-stops, "
                + "clears or modifies other apps and contains no cheats or game injection.");

        setupOverlayCard();

        animateIn(findViewById(R.id.stCardGeneral), findViewById(R.id.stCardPerms),
                findViewById(R.id.stCardAdvanced), findViewById(R.id.stCardData), findViewById(R.id.stCardAbout));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshOverlayCard();
        binding = true;
        swAutoDnd.setChecked(Prefs.get(this).getBoolean(Prefs.K_AUTO_DND, false));
        swShizuku.setChecked(Prefs.get(this).getBoolean(Prefs.K_SHIZUKU, false));
        binding = false;
        tvDnd.setText("Do Not Disturb access: " + (GameModeController.dndGranted(this) ? "✔ granted" : "✖ not granted"));
        tvWrite.setText("Brightness control: " + (Settings.System.canWrite(this) ? "✔ granted" : "✖ not granted"));
        tvAccess.setText("Macro accessibility service: "
                + (MacroAccessibilityService.isEnabledInSettings(this) ? "✔ enabled" : "✖ off"));
    }

    private void setupOverlayCard() {
        swBubble = (Switch) findViewById(R.id.swBubble);
        swWatch = (Switch) findViewById(R.id.swWatch);
        btnBubbleNow = (Button) findViewById(R.id.btnBubbleNow);

        swBubble.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                if (binding) return;
                Prefs.get(SettingsActivity.this).edit().putBoolean(Prefs.K_BUBBLE, on).apply();
                if (on && (!OverlayService.canDraw(SettingsActivity.this)
                        || !OverlayService.hasUsageAccess(SettingsActivity.this))) {
                    toast("Allow Overlay and Usage Access so the bubble can hide when you leave the game.");
                    startActivity(new Intent(SettingsActivity.this, PermissionsActivity.class));
                }
                if (!on) OverlayService.stop(SettingsActivity.this);
                refreshOverlayCard();
            }
        });

        swWatch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                if (binding) return;
                if (on) {
                    if (!OverlayService.isEnabled(SettingsActivity.this)) {
                        toast("Turn on the floating bubble first.");
                        revertWatch();
                        return;
                    }
                    if (!OverlayService.canDraw(SettingsActivity.this)
                            || !OverlayService.hasUsageAccess(SettingsActivity.this)) {
                        toast("Grant Overlay and Usage Access first.");
                        startActivity(new Intent(SettingsActivity.this, PermissionsActivity.class));
                        revertWatch();
                        return;
                    }
                    Prefs.get(SettingsActivity.this).edit().putBoolean(Prefs.K_WATCH, true).apply();
                    OverlayService.ensureWatch(SettingsActivity.this);
                } else {
                    Prefs.get(SettingsActivity.this).edit().putBoolean(Prefs.K_WATCH, false).apply();
                    OverlayService.stop(SettingsActivity.this);
                }
                refreshOverlayCard();
            }
        });

        findViewById(R.id.btnPermMgmt).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, PermissionsActivity.class));
            }
        });
        findViewById(R.id.btnShizukuAct).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, ShizukuActivity.class));
            }
        });
        btnBubbleNow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (OverlayService.running) {
                    OverlayService.stop(SettingsActivity.this);
                } else if (!OverlayService.isEnabled(SettingsActivity.this)) {
                    toast("Turn on the floating bubble first.");
                    return;
                } else if (!OverlayService.canDraw(SettingsActivity.this)) {
                    toast("Grant “Overlay Window Permission” first.");
                    startActivity(new Intent(SettingsActivity.this, PermissionsActivity.class));
                    return;
                } else {
                    OverlayService.startManual(SettingsActivity.this);
                }
                btnBubbleNow.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        refreshOverlayCard();
                    }
                }, 500L);
            }
        });
    }

    private void revertWatch() {
        binding = true;
        swWatch.setChecked(false);
        binding = false;
    }

    private void refreshOverlayCard() {
        binding = true;
        swBubble.setChecked(OverlayService.isEnabled(this));
        swWatch.setChecked(Prefs.get(this).getBoolean(Prefs.K_WATCH, false));
        binding = false;
        btnBubbleNow.setText(OverlayService.running ? "Stop floating bubble" : "Show bubble now");
    }

    private void confirm(String title, String msg, final Runnable action) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("Yes", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        action.run();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
