package com.hb.gamespace;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * First-run guided setup. Walks through every permission one by one (like other gaming apps do),
 * moves on automatically when a permission is granted, and every step can be skipped.
 */
public class SetupActivity extends Activity {

    private static final int REQ_NOTIF = 11;

    private static final String[] TITLES = {
            "Notifications", "Display over other apps", "Usage access",
            "Run in background", "Do Not Disturb access", "Brightness control", "Accessibility service"};
    private static final String[] DESCS = {
            "Android shows the overlay's status notification (with Hide / Stop buttons) only if notifications are allowed.",
            "Required for the floating HB bubble and the in-game tools panel. On the next screen, find HB GAME SPACE and turn it on.",
            "Lets the bubble hide when you leave the game and stop when the session ends. Find HB GAME SPACE and turn it on.",
            "Stops Android from putting the overlay to sleep while you play. Choose Allow on the dialog.",
            "Needed for the Do Not Disturb tool and per-game profiles. Find HB GAME SPACE and turn it on.",
            "Needed for the brightness slider and per-game brightness. Turn on Allow modify system settings.",
            "Used only to replay your macros and turn the keys you choose into taps, inside your chosen game. "
                    + "It does not read your screen, passwords or messages. Find HB Game Space Macros and turn it on."};
    private static final int[] ICONS = {
            Icons.BOLT, Icons.SCREEN, Icons.MONITOR, Icons.TIMER, Icons.DND, Icons.SUN, Icons.KEYMAP};
    // null = Android shows its own pop-up (Notifications, battery); otherwise our pop-up explains the Settings page first
    private static final String[] DIALOG_TITLES = {
            null, "Allow HB GAME SPACE to display over other apps?", "Allow HB GAME SPACE to access usage data?",
            null, "Allow HB GAME SPACE to control Do Not Disturb?", "Allow HB GAME SPACE to change system settings?",
            "Allow HB GAME SPACE to use the Accessibility service?"};
    private static final String[] DIALOG_NOTES = {
            null, "Next, turn on HB GAME SPACE on the Android screen.", "Next, turn on HB GAME SPACE on the Android screen.",
            null, "Next, turn on HB GAME SPACE on the Android screen.", "Next, turn on Allow modify system settings.",
            "Only for macros and key mapping in your chosen game. Next, turn on HB Game Space Macros."};

    private int index = 0;
    private boolean fromSplash;
    private boolean askedNotif = false;

    private HexTileView hex;
    private TextView tTitle, tDesc, tStatus, tStep;
    private Button btnAllow, btnSkip;
    private LinearLayout dots;
    private View card;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);
        fromSplash = getIntent().getBooleanExtra("from_splash", false);

        hex = (HexTileView) findViewById(R.id.sHex);
        hex.setTileWidth(Math.round(120 * getResources().getDisplayMetrics().density));
        hex.setActive(true);
        tTitle = (TextView) findViewById(R.id.sTitle);
        tDesc = (TextView) findViewById(R.id.sDesc);
        tStatus = (TextView) findViewById(R.id.sStatus);
        tStep = (TextView) findViewById(R.id.sStepText);
        btnAllow = (Button) findViewById(R.id.sAllow);
        btnSkip = (Button) findViewById(R.id.sSkip);
        dots = (LinearLayout) findViewById(R.id.sDots);
        card = findViewById(R.id.sCard);

        btnAllow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onAllow();
            }
        });
        btnSkip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onSkip();
            }
        });
        Fx.pressAll(findViewById(android.R.id.content));

        index = firstPending(0);
        show(index, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (index < TITLES.length && granted(index)) {
            show(firstPending(index + 1), true);
        } else {
            refreshStatus();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (index < TITLES.length && granted(index)) show(firstPending(index + 1), true);
        else refreshStatus();
    }

    @Override
    public void onBackPressed() {
        finishSetup();
    }

    // ------------------------------------------------------------------ permission checks

    private boolean granted(int i) {
        switch (i) {
            case 0:
                return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
            case 1:
                return Settings.canDrawOverlays(this);
            case 2:
                return OverlayService.hasUsageAccess(this);
            case 3:
                return ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
            case 4:
                return GameModeController.dndGranted(this);
            case 5:
                return Settings.System.canWrite(this);
            case 6:
                return MacroAccessibilityService.isEnabledInSettings(this);
            default:
                return true;
        }
    }

    private int firstPending(int from) {
        int i = from;
        while (i < TITLES.length && granted(i)) i++;
        return i;
    }

    private void request(int i) {
        try {
            switch (i) {
                case 0:
                    if (askedNotif) {
                        Intent n = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                        n.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                        startActivity(n);
                    } else {
                        askedNotif = true;
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
                    }
                    break;
                case 1:
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())));
                    break;
                case 2:
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                    break;
                case 3:
                    try {
                        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) {
                        startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    }
                    break;
                case 4:
                    startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    break;
                case 5:
                    startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:" + getPackageName())));
                    break;
                case 6:
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    break;
                default:
                    break;
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not open that settings screen. Use Settings > Permissions management.",
                    Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------------ UI

    private void onAllow() {
        if (index >= TITLES.length) {
            finishSetup();
        } else if (granted(index)) {
            show(firstPending(index + 1), true);
        } else if (DIALOG_TITLES[index] != null) {
            final int step = index;
            PermissionDialog.show(this, ICONS[step], DIALOG_TITLES[step], DIALOG_NOTES[step],
                    new Runnable() {
                        @Override
                        public void run() {
                            request(step);
                        }
                    },
                    new Runnable() {
                        @Override
                        public void run() {
                            show(firstPending(step + 1), true);
                        }
                    });
        } else {
            request(index);
        }
    }

    private void onSkip() {
        if (index >= TITLES.length) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
                // no settings app
            }
        } else {
            show(firstPending(index + 1), true);
        }
    }

    private void refreshStatus() {
        if (index >= TITLES.length) {
            tStatus.setText("");
            return;
        }
        boolean ok = granted(index);
        tStatus.setText(ok ? "✔ Allowed" : "Not allowed yet");
        tStatus.setTextColor(ok ? 0xFF3DDC84 : 0xFFA99BC4);
        btnAllow.setText(ok ? "Next" : "Allow");
    }

    private void show(int i, boolean animate) {
        index = i;
        buildDots();
        if (i >= TITLES.length) {
            tStep.setText("ALL DONE");
            hex.setIcon(Icons.CHECK);
            hex.setLabel("");
            tTitle.setText("You're all set");
            tDesc.setText("Launch a game from HB GAME SPACE and the floating bubble will appear.\n\n"
                    + "Some phones (Oppo, Realme, Xiaomi, Vivo, Samsung) hide overlays unless you also allow "
                    + "“Floating windows”, “Autostart” and “Background activity” in App info. "
                    + "Tap “Open app info” to check.");
            tStatus.setText("");
            btnAllow.setText("Start");
            btnSkip.setText("Open app info");
        } else {
            tStep.setText("STEP " + (i + 1) + " OF " + TITLES.length);
            hex.setIcon(ICONS[i]);
            hex.setLabel("");
            tTitle.setText(TITLES[i]);
            tDesc.setText(DESCS[i]);
            btnSkip.setText("Skip for now");
            refreshStatus();
        }
        if (animate) {
            card.setAlpha(0f);
            card.setTranslationX(60f);
            card.animate().alpha(1f).translationX(0f).setDuration(350L)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
    }

    private void buildDots() {
        dots.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        for (int j = 0; j < TITLES.length; j++) {
            View v = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            int color = j < index ? 0xFF3DDC84 : (j == index ? Skin.ACCENT : 0x44FFFFFF);
            g.setColor(color);
            v.setBackground(g);
            int size = Math.round((j == index ? 12 : 9) * d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(Math.round(4 * d), 0, Math.round(4 * d), 0);
            dots.addView(v, lp);
        }
    }

    private void finishSetup() {
        Prefs.get(this).edit().putBoolean(Prefs.K_SETUP_DONE, true).apply();
        if (Settings.canDrawOverlays(this)) {
            Prefs.get(this).edit().putBoolean(Prefs.K_BUBBLE, true).apply();
        }
        if (fromSplash) {
            startActivity(new Intent(this, HomeActivity.class));
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        }
        finish();
    }
}
