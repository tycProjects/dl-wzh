package com.hb.gamespace;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.Locale;

public class PerformanceActivity extends BaseActivity {

    private TextView tvDevice, tvBattery, tvTemp, tvRam, tvStorage;
    private ProgressBar pbRam;
    private LineGraphView graphRam, graphTemp;
    private GaugeView gBattery, gRam, gTemp;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            update();
            handler.postDelayed(this, 2000L);
        }
    };

    @Override
    protected int navIndex() {
        return 4;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_performance);
        setupNav();

        tvDevice = (TextView) findViewById(R.id.tvPerfDevice);
        tvBattery = (TextView) findViewById(R.id.tvPerfBattery);
        tvTemp = (TextView) findViewById(R.id.tvPerfTemp);
        tvRam = (TextView) findViewById(R.id.tvPerfRam);
        tvStorage = (TextView) findViewById(R.id.tvPerfStorage);
        pbRam = (ProgressBar) findViewById(R.id.pbPerfRam);
        graphRam = (LineGraphView) findViewById(R.id.graphRam);
        graphTemp = (LineGraphView) findViewById(R.id.graphTemp);
        gBattery = (GaugeView) findViewById(R.id.gBattery);
        gRam = (GaugeView) findViewById(R.id.gRam);
        gTemp = (GaugeView) findViewById(R.id.gTemp);
        graphRam.setRange(0f, 100f);
        graphTemp.setRange(20f, 60f);

        tvDevice.setText(Build.MANUFACTURER + " " + Build.MODEL
                + "\nAndroid " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
                + "\nCPU cores: " + Runtime.getRuntime().availableProcessors());

        animateIn(findViewById(R.id.pfCardDevice), findViewById(R.id.pfCardBattery),
                findViewById(R.id.pfCardRam), findViewById(R.id.pfCardTips));
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        tick.run();   // updates now, then every 2 s while this screen is visible
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);   // no monitoring when the screen is not visible
        super.onPause();
    }

    private void update() {
        Intent b = SystemStats.battery(this);
        int pct = SystemStats.batteryPercent(b);
        tvBattery.setText("Level: " + (pct < 0 ? "n/a" : pct + "%")
                + (SystemStats.isCharging(b) ? " (charging)" : "")
                + "\nHealth: " + SystemStats.healthText(b)
                + "\nVoltage: " + (SystemStats.batteryMv(b) > 0 ? SystemStats.batteryMv(b) + " mV" : "n/a"));

        float t = SystemStats.batteryTempC(b);
        if (t >= 0) {
            tvTemp.setText("Temperature: " + String.format(Locale.US, "%.1f", t) + "°C");
            graphTemp.add(t);
        } else {
            tvTemp.setText("Temperature: not available on this device");
        }

        long[] ram = SystemStats.ram(this);
        int used = SystemStats.ramUsedPercent(ram);
        tvRam.setText(SystemStats.ramLine(ram));
        pbRam.setProgress(used, true);
        graphRam.add(used);
        int bpc = Math.max(0, pct);
        gBattery.setValue(bpc / 100f, bpc + "%", bpc < 20 ? 0xFFFF5470 : 0xFF3DDC84);
        gRam.setValue(used / 100f, used + "%", used > 85 ? 0xFFFF5470 : (used > 70 ? 0xFFFFC857 : Skin.ACCENT_SOFT));
        gTemp.setValue(t < 0 ? 0f : Math.min(1f, t / 60f),
                t < 0 ? "n/a" : String.format(Locale.US, "%.0f°", t),
                t > 42 ? 0xFFFF5470 : Skin.ACCENT);

        long[] st = SystemStats.storage();
        tvStorage.setText("Storage: " + SystemStats.fmt(st[0] - st[1]) + " used of " + SystemStats.fmt(st[0])
                + " (" + SystemStats.fmt(st[1]) + " free)");
    }
}
