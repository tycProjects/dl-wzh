package com.quantumtech.qtas;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private final int bg = Color.rgb(10, 15, 25);
    private final int panel = Color.rgb(22, 30, 44);
    private final int accent = Color.rgb(93, 185, 255);
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(0);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bg);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(28), dp(22), dp(24));
        scroll.addView(root);

        TextView brand = text("QUANTUMTECH", 12, accent, true);
        brand.setLetterSpacing(0.18f);
        root.addView(brand);

        TextView title = text("QT-AS", 34, Color.WHITE, true);
        title.setPadding(0, dp(7), 0, 0);
        root.addView(title);

        TextView subtitle = text("ANTI-SHAPE VPN  •  V1.0", 11, Color.LTGRAY, false);
        subtitle.setLetterSpacing(0.08f);
        subtitle.setPadding(0, dp(2), 0, dp(24));
        root.addView(subtitle);

        LinearLayout statusCard = card();
        root.addView(statusCard);
        TextView label = text("CONNECTION STATUS", 11, Color.LTGRAY, true);
        label.setLetterSpacing(0.08f);
        statusCard.addView(label);
        status = text("Not configured", 22, Color.WHITE, true);
        status.setPadding(0, dp(10), 0, dp(4));
        statusCard.addView(status);
        TextView info = text("No VPN server is connected. This first version is the interface prototype.", 13,
                Color.rgb(180, 193, 210), false);
        statusCard.addView(info);

        Button connect = new Button(this);
        connect.setText("CONNECT");
        connect.setTextColor(Color.rgb(7, 18, 30));
        connect.setAllCaps(false);
        connect.setTextSize(15);
        connect.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        connect.setBackground(round(accent, 18));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54));
        cp.topMargin = dp(18);
        root.addView(connect, cp);
        connect.setOnClickListener(v -> Toast.makeText(this,
                "Server configuration is not added yet.", Toast.LENGTH_LONG).show());

        TextView metricsTitle = text("NETWORK DIAGNOSTICS", 12, accent, true);
        metricsTitle.setPadding(0, dp(28), 0, dp(12));
        root.addView(metricsTitle);

        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(metrics);

        metrics.addView(metricCard("PING", "—", "ms"));
        View spacer = new View(this);
        metrics.addView(spacer, new LinearLayout.LayoutParams(dp(10), 1));
        metrics.addView(metricCard("DOWNLOAD", "—", "Mbps"));

        LinearLayout details = card();
        LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dp2.topMargin = dp(12);
        root.addView(details, dp2);
        details.addView(text("PROJECT STATUS", 11, Color.LTGRAY, true));
        addDetail(details, "VPN engine", "Not integrated");
        addDetail(details, "Server profile", "Not configured");
        addDetail(details, "Traffic analysis", "Coming in next stage");

        TextView note = text("Note: QT-AS V1.0 is currently a UI prototype. It does not connect to a VPN or bypass ISP traffic management.", 12,
                Color.rgb(160, 174, 192), false);
        note.setPadding(dp(2), dp(18), dp(2), 0);
        root.addView(note);

        setContentView(scroll);
    }

    private LinearLayout metricCard(String heading, String value, String unit) {
        LinearLayout box = card();
        box.setLayoutParams(new LinearLayout.LayoutParams(0, dp(112), 1));
        box.addView(text(heading, 10, Color.LTGRAY, true));
        TextView val = text(value, 27, Color.WHITE, true);
        val.setPadding(0, dp(12), 0, 0);
        box.addView(val);
        box.addView(text(unit, 11, Color.rgb(170, 185, 205), false));
        return box;
    }

    private void addDetail(LinearLayout parent, String key, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(13), 0, 0);
        TextView left = text(key, 13, Color.rgb(185, 198, 215), false);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        TextView right = text(value, 13, Color.WHITE, true);
        row.addView(right);
        parent.addView(row);
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(17), dp(17), dp(17), dp(17));
        box.setBackground(round(panel, 22));
        return box;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
