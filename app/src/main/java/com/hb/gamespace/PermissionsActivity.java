package com.hb.gamespace;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** "Permissions management": every permission the overlay needs, with GRANT buttons and ✓ marks. */
public class PermissionsActivity extends Activity {

    private LinearLayout list;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list_screen);
        ((TextView) findViewById(R.id.lsTitle)).setText("Permissions management");
        findViewById(R.id.lsClose).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        list = (LinearLayout) findViewById(R.id.lsList);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void section(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(15f);
        t.setBackgroundResource(R.drawable.bg_chip);
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        lp.bottomMargin = dp(10);
        list.addView(t, lp);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void row(String title, final String help, boolean ok, String btnText, final Runnable action) {
        View v = getLayoutInflater().inflate(R.layout.item_perm, list, false);
        ((TextView) v.findViewById(R.id.pTitle)).setText(title);
        v.findViewById(R.id.pHelp).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                new AlertDialog.Builder(PermissionsActivity.this).setMessage(help)
                        .setPositiveButton("OK", null).show();
            }
        });
        Button b = (Button) v.findViewById(R.id.pBtn);
        TextView okMark = (TextView) v.findViewById(R.id.pOk);
        b.setText(btnText);
        b.setVisibility(ok ? View.GONE : View.VISIBLE);
        okMark.setVisibility(ok ? View.VISIBLE : View.GONE);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                try {
                    action.run();
                } catch (Exception e) {
                    Settings_fallback();
                }
            }
        });
        Fx.pressAll(v);
        list.addView(v);
    }

    private void Settings_fallback() {
        startActivity(new Intent(Settings.ACTION_SETTINGS));
    }

    private void open(String action) {
        startActivity(new Intent(action));
    }

    private void openPkg(String action) {
        startActivity(new Intent(action, Uri.parse("package:" + getPackageName())));
    }

    private void build() {
        list.removeAllViews();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);

        row("Guided setup",
                "Walks through every permission one by one and moves on automatically when you allow it.",
                false, "START", new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(PermissionsActivity.this, SetupActivity.class));
                    }
                });

        section("Required Permission");
        row("Overlay Window Permission",
                "Lets the HB bubble and the in-game panel appear over your game (Display over other apps). "
                        + "Without it the floating bubble cannot be shown.",
                Settings.canDrawOverlays(this), "GRANT", new Runnable() {
                    @Override
                    public void run() {
                        openPkg(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                    }
                });
        row("Run in Background Permission",
                "Stops Android from putting the overlay service to sleep while you play. "
                        + "Allow “Unrestricted / Don’t optimise” for HB GAME SPACE.",
                pm.isIgnoringBatteryOptimizations(getPackageName()), "GRANT", new Runnable() {
                    @Override
                    public void run() {
                        try {
                            openPkg(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                        } catch (Exception e) {
                            open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                        }
                    }
                });
        row("Notifications",
                "Android shows the overlay service’s notification (with Hide / Stop buttons) only if notifications are allowed.",
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
                "GRANT", new Runnable() {
                    @Override
                    public void run() {
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                    }
                });

        section("Recommended Settings");
        row("Usage Access (auto-hide bubble)",
                "Lets the bubble hide when you leave the game and stop when the session ends. "
                        + "Without it the bubble stays until you close it.",
                OverlayService.hasUsageAccess(this), "GRANT", new Runnable() {
                    @Override
                    public void run() {
                        open(Settings.ACTION_USAGE_ACCESS_SETTINGS);
                    }
                });
        row("Do Not Disturb access",
                "Needed for the Do Not Disturb tile and for Gaming Mode’s auto-DND.",
                GameModeController.dndGranted(this), "GRANT", new Runnable() {
                    @Override
                    public void run() {
                        open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
                    }
                });
        row("Brightness control",
                "Needed for the brightness slider in the panel (Modify system settings).",
                Settings.System.canWrite(this), "GRANT", new Runnable() {
                    @Override
                    public void run() {
                        openPkg(Settings.ACTION_MANAGE_WRITE_SETTINGS);
                    }
                });
        row("Turn Off Power Saver Mode",
                "Power saver can slow your game and limit background apps.",
                !pm.isPowerSaveMode(), "OPEN", new Runnable() {
                    @Override
                    public void run() {
                        open(Settings.ACTION_BATTERY_SAVER_SETTINGS);
                    }
                });

        section("Activation (optional)");
        row("Shizuku activation",
                "Shizuku can grant all of the above in one tap and unlocks the Resolution tool. "
                        + "It needs Developer options + Wireless debugging once. Everything else works without it.",
                Prefs.get(this).getBoolean(Prefs.K_ACTIVATED, false), "OPEN", new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(PermissionsActivity.this, ShizukuActivity.class));
                    }
                });

        TextView note = new TextView(this);
        note.setText("Overlays can be blocked by some games or phone brands, so the bubble may not appear in every game.");
        note.setTextColor(0xFFA99BC4);
        note.setTextSize(12f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        list.addView(note, lp);
    }
}
