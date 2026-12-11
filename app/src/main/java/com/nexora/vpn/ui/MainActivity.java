package com.nexora.vpn.ui;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.nexora.vpn.R;
import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.TunnelState;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.parser.ConfigurationParser;
import com.nexora.vpn.storage.SecureProfileRepository;
import com.nexora.vpn.util.SafeLogger;
import com.nexora.vpn.vpn.NexoraTunnelEngine;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements NexoraTunnelEngine.TelemetryListener {

    private SecureProfileRepository repository;
    private NexoraTunnelEngine tunnelEngine;

    private FrameLayout fragmentContainer;
    private View dashboardView;
    private View configurationsView;

    // Dashboard Views
    private TextView tvActiveProfileName, tvActiveProfileDetail, tvProtocolBadge;
    private TextView tvConnectionState, tvSessionDuration, tvConnectAction, tvErrorBanner;
    private TextView tvDownloadRate, tvDownloadTotal, tvUploadRate, tvUploadTotal, tvLatency, tvIpMode;
    private FrameLayout connectButtonContainer;
    private ObjectAnimator pulseAnimator;

    // Configurations Views
    private RecyclerView rvProfiles;
    private ProfileAdapter profileAdapter;
    private final List<VpnProfile> profileList = new ArrayList<>();
    private ProtocolType pendingFileImportType = null;

    private final ActivityResultLauncher<Intent> vpnPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    VpnProfile active = repository.getActiveProfile();
                    if (active != null) {
                        tunnelEngine.connect(active);
                    }
                } else {
                    SafeLogger.warn("Permission", "User denied Android VpnService permission.");
                    Toast.makeText(this, "VPN permission is required to establish a tunnel.", Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<String[]> filePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && pendingFileImportType != null) {
                    handleImportedFileUri(uri, pendingFileImportType);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        repository = new SecureProfileRepository(this);
        tunnelEngine = NexoraTunnelEngine.getInstance(this);

        requestNotificationPermissionIfNeeded();

        fragmentContainer = findViewById(R.id.fragmentContainer);
        dashboardView = LayoutInflater.from(this).inflate(R.layout.view_dashboard, fragmentContainer, false);
        configurationsView = LayoutInflater.from(this).inflate(R.layout.view_configurations, fragmentContainer, false);

        setupDashboardViews();
        setupConfigurationsViews();

        fragmentContainer.addView(dashboardView);

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_dashboard) {
                showDashboard();
                return true;
            } else if (id == R.id.nav_configurations) {
                showConfigurations();
                return true;
            } else if (id == R.id.nav_logs) {
                startActivity(new Intent(this, LogsActivity.class));
                return false;
            } else if (id == R.id.nav_settings) {
                startActivity(new Intent(this, SettingsActivity.class));
                return false;
            }
            return false;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        tunnelEngine.setListener(this);
        refreshActiveProfileHeader();
        refreshProfileList();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    private void setupDashboardViews() {
        tvActiveProfileName = dashboardView.findViewById(R.id.tvActiveProfileName);
        tvActiveProfileDetail = dashboardView.findViewById(R.id.tvActiveProfileDetail);
        tvProtocolBadge = dashboardView.findViewById(R.id.tvProtocolBadge);
        tvConnectionState = dashboardView.findViewById(R.id.tvConnectionState);
        tvSessionDuration = dashboardView.findViewById(R.id.tvSessionDuration);
        tvConnectAction = dashboardView.findViewById(R.id.tvConnectAction);
        tvErrorBanner = dashboardView.findViewById(R.id.tvErrorBanner);
        tvDownloadRate = dashboardView.findViewById(R.id.tvDownloadRate);
        tvDownloadTotal = dashboardView.findViewById(R.id.tvDownloadTotal);
        tvUploadRate = dashboardView.findViewById(R.id.tvUploadRate);
        tvUploadTotal = dashboardView.findViewById(R.id.tvUploadTotal);
        tvLatency = dashboardView.findViewById(R.id.tvLatency);
        tvIpMode = dashboardView.findViewById(R.id.tvIpMode);
        connectButtonContainer = dashboardView.findViewById(R.id.connectButtonContainer);

        dashboardView.findViewById(R.id.cardActiveProfile).setOnClickListener(v -> {
            BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
            bottomNav.setSelectedItemId(R.id.nav_configurations);
        });

        connectButtonContainer.setOnClickListener(v -> handleConnectButtonClick());
    }

    private void setupConfigurationsViews() {
        rvProfiles = configurationsView.findViewById(R.id.rvProfiles);
        rvProfiles.setLayoutManager(new LinearLayoutManager(this));

        profileAdapter = new ProfileAdapter(profileList, new ProfileAdapter.ProfileActionListener() {
            @Override
            public void onConnect(VpnProfile profile) {
                repository.setActiveProfileId(profile.getId());
                refreshActiveProfileHeader();
                BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
                bottomNav.setSelectedItemId(R.id.nav_dashboard);
                startVpnFlow(profile);
            }

            @Override
            public void onEdit(VpnProfile profile) {
                showEditProfileDialog(profile);
            }

            @Override
            public void onExport(VpnProfile profile) {
                exportProfileToClipboard(profile);
            }

            @Override
            public void onDelete(VpnProfile profile) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Delete Profile")
                        .setMessage("Remove '" + profile.getName() + "' permanently?")
                        .setPositiveButton("Delete", (d, w) -> {
                            repository.deleteProfile(profile.getId());
                            refreshProfileList();
                            refreshActiveProfileHeader();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        rvProfiles.setAdapter(profileAdapter);

        // 6 Dedicated Import Buttons
        configurationsView.findViewById(R.id.btnImportOvpn).setOnClickListener(v ->
                showFileOrPasteChoiceDialog(ProtocolType.OPENVPN));

        configurationsView.findViewById(R.id.btnImportWireGuard).setOnClickListener(v ->
                showFileOrPasteChoiceDialog(ProtocolType.WIREGUARD));

        configurationsView.findViewById(R.id.btnImportHapp).setOnClickListener(v ->
                showUriPasteDialog(ProtocolType.HAPP_URI));

        configurationsView.findViewById(R.id.btnImportShadowsocks).setOnClickListener(v ->
                showUriPasteDialog(ProtocolType.SHADOWSOCKS));

        configurationsView.findViewById(R.id.btnAddSocks5).setOnClickListener(v ->
                showManualProxyDialog(ProtocolType.SOCKS5, null));

        configurationsView.findViewById(R.id.btnAddHttpProxy).setOnClickListener(v ->
                showManualProxyDialog(ProtocolType.HTTP_CONNECT, null));
    }

    private void showDashboard() {
        fragmentContainer.removeAllViews();
        fragmentContainer.addView(dashboardView);
        refreshActiveProfileHeader();
    }

    private void showConfigurations() {
        fragmentContainer.removeAllViews();
        fragmentContainer.addView(configurationsView);
        refreshProfileList();
    }

    private void refreshActiveProfileHeader() {
        VpnProfile active = repository.getActiveProfile();
        tvIpMode.setText(repository.isIpv6Enabled() ? "IPv4 + IPv6" : "IPv4 Only");
        if (active == null) {
            tvActiveProfileName.setText("No Profile Selected");
            tvActiveProfileDetail.setText("Open Configurations to import or create a profile");
            tvProtocolBadge.setText("NONE");
        } else {
            tvActiveProfileName.setText(active.getName());
            tvActiveProfileDetail.setText(active.getHost() + ":" + active.getPort());
            tvProtocolBadge.setText(active.getProtocol().name());
        }
    }

    private void refreshProfileList() {
        profileList.clear();
        profileList.addAll(repository.getAllProfiles());
        profileAdapter.notifyDataSetChanged();
    }

    private void handleConnectButtonClick() {
        TunnelState state = tunnelEngine.getCurrentState();
        if (state == TunnelState.CONNECTED || state == TunnelState.CONNECTING) {
            tunnelEngine.disconnect();
        } else {
            VpnProfile active = repository.getActiveProfile();
            if (active == null) {
                Toast.makeText(this, "Please import or select a VPN profile first.", Toast.LENGTH_SHORT).show();
                BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
                bottomNav.setSelectedItemId(R.id.nav_configurations);
                return;
            }
            startVpnFlow(active);
        }
    }

    private void startVpnFlow(VpnProfile profile) {
        if (!profile.isSupportedForTunnel()) {
            new AlertDialog.Builder(this)
                    .setTitle("Unsupported Protocol Core")
                    .setMessage(profile.getUnsupportedReason())
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        Intent prepareIntent = VpnService.prepare(this);
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent);
        } else {
            tunnelEngine.connect(profile);
        }
    }

    // --- Import Dialogs & Handlers ---

    private void showFileOrPasteChoiceDialog(ProtocolType type) {
        String label = type == ProtocolType.OPENVPN ? "OpenVPN (.ovpn)" : "WireGuard (.conf)";
        new AlertDialog.Builder(this)
                .setTitle("Import " + label)
                .setItems(new String[]{"Select Configuration File", "Paste Configuration Text"}, (dialog, which) -> {
                    if (which == 0) {
                        pendingFileImportType = type;
                        filePickerLauncher.launch(new String[]{"*/*"});
                    } else {
                        showRawConfigPasteDialog(type);
                    }
                })
                .show();
    }

    private void handleImportedFileUri(Uri uri, ProtocolType type) {
        try (InputStream is = getContentResolver().openInputStream(uri);
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            String content = sb.toString();
            VpnProfile parsed = (type == ProtocolType.OPENVPN)
                    ? ConfigurationParser.parseOpenVpn(null, content)
                    : ConfigurationParser.parseWireGuard(null, content);
            repository.saveProfile(parsed);
            refreshProfileList();
            refreshActiveProfileHeader();
            Toast.makeText(this, "Imported: " + parsed.getName(), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            SafeLogger.error("Import", "File import failed: " + e.getMessage());
            new AlertDialog.Builder(this)
                    .setTitle("Validation Error")
                    .setMessage(e.getMessage())
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    private void showRawConfigPasteDialog(ProtocolType type) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        EditText etName = new EditText(this);
        etName.setHint("Profile Name (Optional)");
        layout.addView(etName);

        EditText etContent = new EditText(this);
        etContent.setHint(type == ProtocolType.OPENVPN ? "Paste .ovpn content here…" : "Paste [Interface] & [Peer] config…");
        etContent.setMinLines(6);
        layout.addView(etContent);

        new AlertDialog.Builder(this)
                .setTitle("Paste " + type.getDisplayName())
                .setView(layout)
                .setPositiveButton("Validate & Save", (d, w) -> {
                    try {
                        String raw = etContent.getText().toString();
                        String name = etName.getText().toString();
                        VpnProfile parsed = (type == ProtocolType.OPENVPN)
                                ? ConfigurationParser.parseOpenVpn(name, raw)
                                : ConfigurationParser.parseWireGuard(name, raw);
                        repository.saveProfile(parsed);
                        refreshProfileList();
                        refreshActiveProfileHeader();
                        Toast.makeText(this, "Saved: " + parsed.getName(), Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        new AlertDialog.Builder(this)
                                .setTitle("Configuration Validation Failed")
                                .setMessage(e.getMessage())
                                .setPositiveButton("OK", null)
                                .show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showUriPasteDialog(ProtocolType type) {
        EditText etUri = new EditText(this);
        etUri.setHint(type == ProtocolType.SHADOWSOCKS ? "ss://..." : "happ://... or socks5://...");

        LinearLayout container = new LinearLayout(this);
        container.setPadding(48, 24, 48, 12);
        container.addView(etUri, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Import " + type.getDisplayName())
                .setView(container)
                .setPositiveButton("Parse & Save", (d, w) -> {
                    try {
                        String input = etUri.getText().toString();
                        VpnProfile parsed = (type == ProtocolType.SHADOWSOCKS)
                                ? ConfigurationParser.parseShadowsocksUri(input)
                                : ConfigurationParser.parseHappUri(input);
                        repository.saveProfile(parsed);
                        refreshProfileList();
                        refreshActiveProfileHeader();

                        if (!parsed.isSupportedForTunnel()) {
                            new AlertDialog.Builder(this)
                                    .setTitle("Saved with Protocol Notice")
                                    .setMessage(parsed.getUnsupportedReason())
                                    .setPositiveButton("Understood", null)
                                    .show();
                        } else {
                            Toast.makeText(this, "Imported: " + parsed.getName(), Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        new AlertDialog.Builder(this)
                                .setTitle("URI Parse Error")
                                .setMessage(e.getMessage())
                                .setPositiveButton("OK", null)
                                .show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showManualProxyDialog(ProtocolType type, VpnProfile existing) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        EditText etName = new EditText(this);
        etName.setHint("Profile Name");
        layout.addView(etName);

        EditText etHost = new EditText(this);
        etHost.setHint("Server Host / IP (e.g., 203.0.113.10)");
        layout.addView(etHost);

        EditText etPort = new EditText(this);
        etPort.setHint(type == ProtocolType.SOCKS5 ? "Port (e.g., 1080)" : "Port (e.g., 8080)");
        etPort.setInputType(InputType.TYPE_CLASS_NUMBER);
        layout.addView(etPort);

        EditText etUser = new EditText(this);
        etUser.setHint("Username (Optional)");
        layout.addView(etUser);

        EditText etPass = new EditText(this);
        etPass.setHint("Password (Optional)");
        etPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etPass);

        if (existing != null) {
            etName.setText(existing.getName());
            etHost.setText(existing.getHost());
            etPort.setText(String.valueOf(existing.getPort()));
            etUser.setText(existing.getUsername());
            etPass.setText(existing.getPassword());
        }

        new AlertDialog.Builder(this)
                .setTitle((existing == null ? "Add " : "Edit ") + type.getDisplayName())
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        String name = etName.getText().toString();
                        String host = etHost.getText().toString();
                        int port = Integer.parseInt(etPort.getText().toString().trim());
                        String user = etUser.getText().toString();
                        String pass = etPass.getText().toString();

                        VpnProfile profile = (type == ProtocolType.SOCKS5)
                                ? ConfigurationParser.createManualSocks5(name, host, port, user, pass)
                                : ConfigurationParser.createManualHttpProxy(name, host, port, user, pass);

                        if (existing != null) {
                            profile.setId(existing.getId());
                        }
                        repository.saveProfile(profile);
                        refreshProfileList();
                        refreshActiveProfileHeader();
                    } catch (Exception e) {
                        Toast.makeText(this, "Invalid input: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEditProfileDialog(VpnProfile profile) {
        if (profile.getProtocol() == ProtocolType.SOCKS5 || profile.getProtocol() == ProtocolType.HTTP_CONNECT) {
            showManualProxyDialog(profile.getProtocol(), profile);
        } else {
            // Allow renaming or editing raw config for WireGuard/OpenVPN/URI
            LinearLayout layout = new LinearLayout(this);
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setPadding(48, 24, 48, 12);

            EditText etName = new EditText(this);
            etName.setText(profile.getName());
            layout.addView(etName);

            new AlertDialog.Builder(this)
                    .setTitle("Rename Profile")
                    .setView(layout)
                    .setPositiveButton("Save", (d, w) -> {
                        String newName = etName.getText().toString().trim();
                        if (!newName.isEmpty()) {
                            profile.setName(newName);
                            repository.saveProfile(profile);
                            refreshProfileList();
                            refreshActiveProfileHeader();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }
    }

    private void exportProfileToClipboard(VpnProfile profile) {
        String exportData;
        if (profile.getRawConfig() != null && !profile.getRawConfig().isEmpty()) {
            exportData = profile.getRawConfig();
        } else {
            String scheme = profile.getProtocol() == ProtocolType.SOCKS5 ? "socks5://" : "http://";
            exportData = scheme + profile.getHost() + ":" + profile.getPort() + "#" + Uri.encode(profile.getName());
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("NEXORA Profile", exportData));
            Toast.makeText(this, "Configuration exported to clipboard (credentials omitted for proxy URIs).", Toast.LENGTH_SHORT).show();
        }
    }

    // --- Telemetry & Animation Callbacks ---

    @Override
    public void onStateChanged(TunnelState state, String errorMessage) {
        stopPulseAnimation();
        tvErrorBanner.setVisibility(View.GONE);

        switch (state) {
            case DISCONNECTED:
                tvConnectionState.setText(R.string.status_disconnected);
                tvConnectionState.setTextColor(ContextCompat.getColor(this, R.color.status_disconnected));
                tvConnectAction.setText("CONNECT");
                tvSessionDuration.setText("00:00:00");
                tvDownloadRate.setText("0 KB/s");
                tvUploadRate.setText("0 KB/s");
                tvLatency.setText("-- ms");
                break;

            case CONNECTING:
                tvConnectionState.setText(R.string.status_connecting);
                tvConnectionState.setTextColor(ContextCompat.getColor(this, R.color.status_connecting));
                tvConnectAction.setText("CANCEL");
                startPulseAnimation();
                break;

            case CONNECTED:
                tvConnectionState.setText(R.string.status_connected);
                tvConnectionState.setTextColor(ContextCompat.getColor(this, R.color.status_connected));
                tvConnectAction.setText("DISCONNECT");
                break;

            case ERROR:
                tvConnectionState.setText(R.string.status_error);
                tvConnectionState.setTextColor(ContextCompat.getColor(this, R.color.status_error));
                tvConnectAction.setText("RETRY");
                if (errorMessage != null) {
                    tvErrorBanner.setText(errorMessage);
                    tvErrorBanner.setVisibility(View.VISIBLE);
                }
                break;
        }
    }

    @Override
    public void onTelemetryUpdated(long rxBytesPerSec, long txBytesPerSec, long totalRx, long totalTx, long rttMs, long durationSec) {
        long hours = durationSec / 3600;
        long mins = (durationSec % 3600) / 60;
        long secs = durationSec % 60;
        tvSessionDuration.setText(String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs));

        tvDownloadRate.setText(formatRate(rxBytesPerSec));
        tvUploadRate.setText(formatRate(txBytesPerSec));
        tvDownloadTotal.setText(formatBytes(totalRx));
        tvUploadTotal.setText(formatBytes(totalTx));
        tvLatency.setText(rttMs >= 0 ? (rttMs + " ms") : "-- ms");
    }

    private void startPulseAnimation() {
        pulseAnimator = ObjectAnimator.ofFloat(connectButtonContainer, "alpha", 1.0f, 0.45f);
        pulseAnimator.setDuration(750);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnimator.start();
    }

    private void stopPulseAnimation() {
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            connectButtonContainer.setAlpha(1.0f);
        }
    }

    private String formatRate(long bytesPerSec) {
        if (bytesPerSec < 1024) return bytesPerSec + " B/s";
        double kb = bytesPerSec / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB/s", kb);
        return String.format(Locale.US, "%.2f MB/s", kb / 1024.0);
    }

    private String formatBytes(long bytes) {
        double mb = bytes / (1024.0 * 1024.0);
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }
}
