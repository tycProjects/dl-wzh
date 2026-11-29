package com.hb.gamespace;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

public class GameModeActivity extends BaseActivity {

    private PowerButtonView powerGm;
    private Switch swAutoDnd;
    private TextView tvStatus, tvDndState, tvBattery, tvRam;
    private Button btnDnd, btnWrite;
    private SeekBar sbBrightness, sbMedia, sbRing;
    private ProgressBar pbRam;
    private AudioManager audio;
    private NotificationManager nm;
    private boolean binding = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateLive();
            handler.postDelayed(this, 2000L);
        }
    };

    @Override
    protected int navIndex() {
        return 2;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gamemode);
        setupNav();

        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        powerGm = (PowerButtonView) findViewById(R.id.powerGm);
        swAutoDnd = (Switch) findViewById(R.id.swAutoDnd);
        tvStatus = (TextView) findViewById(R.id.tvGmStatus);
        tvDndState = (TextView) findViewById(R.id.tvDndState);
        tvBattery = (TextView) findViewById(R.id.tvGmBattery);
        tvRam = (TextView) findViewById(R.id.tvGmRam);
        btnDnd = (Button) findViewById(R.id.btnDnd);
        btnWrite = (Button) findViewById(R.id.btnWrite);
        sbBrightness = (SeekBar) findViewById(R.id.sbBrightness);
        sbMedia = (SeekBar) findViewById(R.id.sbMedia);
        sbRing = (SeekBar) findViewById(R.id.sbRing);
        pbRam = (ProgressBar) findViewById(R.id.pbGmRam);

        powerGm.setOnToggleListener(new PowerButtonView.OnToggleListener() {
            @Override
            public void onToggle(boolean on) {
                if (on) {
                    if (swAutoDnd.isChecked() && !GameModeController.dndGranted(GameModeActivity.this)) {
                        toast("Allow Do Not Disturb access first to use auto-DND.");
                    }
                    GameModeController.enable(GameModeActivity.this);
                } else {
                    GameModeController.disable(GameModeActivity.this);
                }
                refreshAll();
            }
        });

        swAutoDnd.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                if (binding) return;
                Prefs.get(GameModeActivity.this).edit().putBoolean(Prefs.K_AUTO_DND, on).apply();
            }
        });

        btnDnd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!nm.isNotificationPolicyAccessGranted()) {
                    toast("Find HB GAME SPACE in the list and allow access.");
                    startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    return;
                }
                boolean on = isDndOn();
                try {
                    nm.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_ALL
                            : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                } catch (SecurityException e) {
                    toast("Android refused the change.");
                }
                refreshDnd();
            }
        });

        btnWrite.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            }
        });

        // Brightness: 10..255
        sbBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser || !Settings.System.canWrite(GameModeActivity.this)) return;
                try {
                    Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                    Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, progress + 10);
                } catch (Exception ignored) {
                    // some ROMs block this
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });

        sbMedia.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        sbMedia.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser) audio.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });

        sbRing.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_RING));
        sbRing.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                try {
                    audio.setStreamVolume(AudioManager.STREAM_RING, progress, 0);
                } catch (SecurityException e) {
                    toast("Turn off Do Not Disturb to change ring volume.");
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });

        animateIn(findViewById(R.id.gmCardMain), findViewById(R.id.gmCardDnd),
                findViewById(R.id.gmCardControls), findViewById(R.id.gmCardLive));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private boolean isDndOn() {
        int f = nm.getCurrentInterruptionFilter();
        return f != NotificationManager.INTERRUPTION_FILTER_ALL
                && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
    }

    private void refreshAll() {
        boolean on = GameModeController.isOn(this);
        binding = true;
        powerGm.setOn(on, false);
        swAutoDnd.setChecked(Prefs.get(this).getBoolean(Prefs.K_AUTO_DND, false));
        binding = false;
        tvStatus.setText(on ? "ACTIVE · live monitoring" : "OFF");
        tvStatus.setTextColor(on ? 0xFF3DDC84 : 0xFFA99BC4);
        syncNavPulse();

        refreshDnd();

        boolean canWrite = Settings.System.canWrite(this);
        btnWrite.setVisibility(canWrite ? View.GONE : View.VISIBLE);
        sbBrightness.setEnabled(canWrite);
        try {
            int b = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            sbBrightness.setProgress(Math.max(0, Math.min(245, b - 10)));
        } catch (Exception ignored) {
            // leave slider where it is
        }
        sbMedia.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
        sbRing.setProgress(audio.getStreamVolume(AudioManager.STREAM_RING));

        // Monitoring runs ONLY while Gaming Mode is ON (and this screen is visible).
        handler.removeCallbacks(tick);
        updateLive();
        if (on) handler.postDelayed(tick, 2000L);
    }

    private void refreshDnd() {
        boolean granted = nm.isNotificationPolicyAccessGranted();
        boolean on = isDndOn();
        if (!granted) {
            tvDndState.setText("Permission needed to control Do Not Disturb.");
            btnDnd.setText("Grant Do Not Disturb access");
        } else {
            tvDndState.setText(on ? "Do Not Disturb is ON" : "Do Not Disturb is OFF");
            btnDnd.setText(on ? "Turn Do Not Disturb OFF" : "Turn Do Not Disturb ON");
        }
    }

    private void updateLive() {
        tvBattery.setText(SystemStats.batteryLine(SystemStats.battery(this)));
        long[] ram = SystemStats.ram(this);
        tvRam.setText(SystemStats.ramLine(ram));
        pbRam.setProgress(SystemStats.ramUsedPercent(ram), true);
    }
}
