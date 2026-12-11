package com.nexora.vpn.ui;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.nexora.vpn.R;
import com.nexora.vpn.util.SafeLogger;

public class LogsActivity extends AppCompatActivity {

    private TextView tvLogOutput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_logs);

        tvLogOutput = findViewById(R.id.tvLogOutput);
        tvLogOutput.setText(SafeLogger.getLogsAsText());

        findViewById(R.id.btnClearLogs).setOnClickListener(v -> {
            SafeLogger.clear();
            tvLogOutput.setText(SafeLogger.getLogsAsText());
        });
    }
}
