package com.nexora.vpn.ui;

import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.nexora.vpn.R;
import com.nexora.vpn.storage.SecureProfileRepository;

public class SettingsActivity extends AppCompatActivity {

    private SecureProfileRepository repo;
    private EditText etPrimaryDns, etSecondaryDns, etCustomRoutes;
    private SwitchMaterial swEnableIpv6, swAutoReconnect;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        repo = new SecureProfileRepository(this);

        etPrimaryDns = findViewById(R.id.etPrimaryDns);
        etSecondaryDns = findViewById(R.id.etSecondaryDns);
        etCustomRoutes = findViewById(R.id.etCustomRoutes);
        swEnableIpv6 = findViewById(R.id.swEnableIpv6);
        swAutoReconnect = findViewById(R.id.swAutoReconnect);

        etPrimaryDns.setText(repo.getPrimaryDns());
        etSecondaryDns.setText(repo.getSecondaryDns());
        etCustomRoutes.setText(repo.getCustomRoutes());
        swEnableIpv6.setChecked(repo.isIpv6Enabled());
        swAutoReconnect.setChecked(repo.isAutoReconnectEnabled());

        findViewById(R.id.btnPerAppRouting).setOnClickListener(v ->
                startActivity(new Intent(this, AppRoutingActivity.class)));

        findViewById(R.id.btnSystemVpnSettings).setOnClickListener(v -> showKillSwitchGuidance());

        findViewById(R.id.btnSaveSettings).setOnClickListener(v -> {
            repo.setPrimaryDns(etPrimaryDns.getText().toString().trim());
            repo.setSecondaryDns(etSecondaryDns.getText().toString().trim());
            repo.setCustomRoutes(etCustomRoutes.getText().toString().trim());
            repo.setIpv6Enabled(swEnableIpv6.isChecked());
            repo.setAutoReconnectEnabled(swAutoReconnect.isChecked());
            Toast.makeText(this, "Settings saved securely.", Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void showKillSwitchGuidance() {
        new AlertDialog.Builder(this)
                .setTitle("Android Native Kill Switch & Lockdown")
                .setMessage("Android 8.0+ provides kernel-level Kill Switch enforcement:\n\n" +
                        "1. Tap 'Open VPN Settings' below.\n" +
                        "2. Tap the gear icon next to NEXORA VPN.\n" +
                        "3. Enable 'Always-on VPN' and 'Block connections without VPN'.\n\n" +
                        "This guarantees zero traffic leaks at the OS network stack level.")
                .setPositiveButton("Open VPN Settings", (d, w) ->
                        startActivity(new Intent(Settings.ACTION_VPN_SETTINGS)))
                .setNegativeButton("Close", null)
                .show();
    }
}
