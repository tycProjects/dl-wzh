package com.hb.gamespace;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Shizuku activation: 1 start the service, 2 grant HB GAME SPACE access, 3 activate. */
public class ShizukuActivity extends Activity {

    private LinearLayout list;
    private String logText = "";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable rebuild = new Runnable() {
        @Override
        public void run() {
            build();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list_screen);
        ((TextView) findViewById(R.id.lsTitle)).setText("Shizuku activation");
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
        handler.postDelayed(rebuild, 1200L);   // the Shizuku binder can arrive a moment late
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(rebuild);
        super.onPause();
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
                new AlertDialog.Builder(ShizukuActivity.this).setMessage(help)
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
                action.run();
            }
        });
        Fx.pressAll(v);
        list.addView(v);
    }

    private void link(String text, final Runnable action) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFFE9C8FF);
        t.setTextSize(14f);
        t.setPaintFlags(t.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        t.setPadding(dp(4), dp(10), dp(4), dp(10));
        t.setClickable(true);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        list.addView(t);
    }

    private void build() {
        list.removeAllViews();

        row("1. Start Shizuku service",
                "Shizuku is a free helper app.\n\n"
                        + "1) Install Shizuku.\n"
                        + "2) Turn on Developer options: Settings > About phone > tap “Build number” 7 times.\n"
                        + "3) Settings > Developer options > turn on “Wireless debugging” (connect to Wi-Fi first).\n"
                        + "4) Open Shizuku > “Start via Wireless debugging” and follow the pairing steps.\n\n"
                        + "Android 12+ needs no computer. You must start it again after every reboot.",
                ShizukuHelper.isRunning(), "GO", new Runnable() {
                    @Override
                    public void run() {
                        if (!ShizukuHelper.openShizukuApp(ShizukuActivity.this)) {
                            Toast.makeText(ShizukuActivity.this, "Shizuku is not installed. Opening download page.",
                                    Toast.LENGTH_LONG).show();
                            ShizukuHelper.openUrl(ShizukuActivity.this, ShizukuHelper.URL_DOWNLOAD);
                        }
                    }
                });

        row("2. Grant permission to use Shizuku",
                "Shizuku will ask whether HB GAME SPACE may use it. Tap “Allow all the time”.",
                ShizukuHelper.hasPermission(), "GRANT", new Runnable() {
                    @Override
                    public void run() {
                        if (!ShizukuHelper.isRunning()) {
                            Toast.makeText(ShizukuActivity.this, "Start the Shizuku service first (step 1).",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        ShizukuHelper.requestPermission(101);
                    }
                });

        row("3. Tap to Activate",
                "Grants HB GAME SPACE its overlay, usage access, brightness, Do Not Disturb, notification and "
                        + "background permissions, and switches the macro accessibility service on, using Shizuku’s "
                        + "ADB access. Nothing is installed or changed on other apps.",
                Prefs.get(this).getBoolean(Prefs.K_ACTIVATED, false), "ACTIVATE", new Runnable() {
                    @Override
                    public void run() {
                        if (!ShizukuHelper.isReady()) {
                            Toast.makeText(ShizukuActivity.this, "Finish steps 1 and 2 first.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        logText = "Activating…";
                        build();
                        ShizukuHelper.activate(ShizukuActivity.this, new ShizukuHelper.ActivationCallback() {
                            @Override
                            public void onDone(String log, boolean overlayOk) {
                                logText = log;
                                build();
                            }
                        });
                    }
                });

        row("Developer options",
                "Needed once to turn on Wireless debugging for Shizuku. If you cannot see it, tap “Build number” "
                        + "7 times in Settings > About phone.",
                false, "OPEN", new Runnable() {
                    @Override
                    public void run() {
                        try {
                            startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
                        } catch (Exception e) {
                            startActivity(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
                        }
                    }
                });

        link("Click me to watch the tutorial", new Runnable() {
            @Override
            public void run() {
                ShizukuHelper.openUrl(ShizukuActivity.this, ShizukuHelper.URL_GUIDE);
            }
        });
        link("Click me to download the Shizuku app", new Runnable() {
            @Override
            public void run() {
                ShizukuHelper.openUrl(ShizukuActivity.this, ShizukuHelper.URL_DOWNLOAD);
            }
        });

        if (logText.length() > 0) {
            TextView log = new TextView(this);
            log.setText(logText);
            log.setTextColor(0xFFF2EAFF);
            log.setTextSize(13f);
            log.setBackgroundResource(R.drawable.bg_glass);
            log.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(10);
            list.addView(log, lp);
        }

        Button reset = new Button(this);
        reset.setText("Reset display size to normal");
        reset.setAllCaps(false);
        reset.setTextColor(0xFFFFFFFF);
        reset.setBackgroundResource(R.drawable.bg_button_outline);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!ShizukuHelper.isReady()) {
                    Toast.makeText(ShizukuActivity.this, "Shizuku is not ready.", Toast.LENGTH_SHORT).show();
                    return;
                }
                ShizukuHelper.resetResolutionAsync(ShizukuActivity.this);
                Toast.makeText(ShizukuActivity.this, "Display size reset requested.", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(14);
        list.addView(reset, rp);
        Fx.press(reset);
    }
}
