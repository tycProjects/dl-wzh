package com.nexora.vpn.ui;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.snackbar.Snackbar;
import com.nexora.vpn.R;
import com.nexora.vpn.databinding.FragmentDashboardBinding;
import com.nexora.vpn.model.TunnelState;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.service.NexoraControlService;
import com.nexora.vpn.service.TunnelRuntimeManager;
import com.nexora.vpn.storage.SecureProfileRepository;

import java.util.Locale;

public class DashboardFragment extends Fragment {
    private FragmentDashboardBinding binding;
    private SecureProfileRepository repository;
    private ObjectAnimator pulseAnimator;

    private final ActivityResultLauncher<Intent> vpnConsentLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    initiateTunnel();
                } else {
                    Snackbar.make(binding.getRoot(), "Android VPN permission denied by user.", Snackbar.LENGTH_LONG).show();
                }
            }
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        repository = new SecureProfileRepository(requireContext());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        setupPulseAnimation();

        binding.cardActiveProfile.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToConfigurations();
            }
        });

        binding.btnConnect.setOnClickListener(v -> {
            TunnelState current = TunnelRuntimeManager.getState().getValue();
            if (current == TunnelState.CONNECTED || current == TunnelState.CONNECTING || current == TunnelState.RECONNECTING) {
                TunnelRuntimeManager.disconnect(requireContext().getApplicationContext());
                requireContext().stopService(new Intent(requireContext(), NexoraControlService.class));
            } else {
                prepareAndConnect();
            }
        });

        TunnelRuntimeManager.getState().observe(getViewLifecycleOwner(), this::renderTunnelState);
        TunnelRuntimeManager.getStats().observe(getViewLifecycleOwner(), stats -> {
            binding.tvDuration.setText(formatDuration(stats.connectedDurationSec));
            binding.tvLatency.setText(stats.latencyMs >= 0
                    ? "RTT Latency: " + stats.latencyMs + " ms"
                    : "RTT Latency: -- ms");
            binding.tvRxRate.setText(formatRate(stats.rxBytesPerSec));
            binding.tvTxRate.setText(formatRate(stats.txBytesPerSec));
            binding.tvRxTotal.setText("Total: " + formatBytes(stats.rxBytes));
            binding.tvTxTotal.setText("Total: " + formatBytes(stats.txBytes));
        });

        TunnelRuntimeManager.getLastError().observe(getViewLifecycleOwner(), err -> {
            if (err != null && !err.isEmpty()) {
                Snackbar.make(binding.getRoot(), err, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshActiveProfileCard();
    }

    private void refreshActiveProfileCard() {
        VpnProfile active = repository.getActiveProfile();
        if (active == null) {
            binding.tvActiveProtocolBadge.setText("NONE");
            binding.tvActiveProfileName.setText("No profile selected — Tap to configure");
            binding.tvActiveEndpoint.setText("Import WireGuard, OpenVPN, SOCKS5, or HTTP CONNECT");
        } else {
            binding.tvActiveProtocolBadge.setText(active.getProtocol().getDisplayName().toUpperCase(Locale.US));
            binding.tvActiveProfileName.setText(active.getName());
            binding.tvActiveEndpoint.setText(active.getServerHost() + ":" + active.getServerPort());
        }
    }

    private void prepareAndConnect() {
        VpnProfile active = repository.getActiveProfile();
        if (active == null) {
            Snackbar.make(binding.getRoot(), "Import or select a VPN profile first.", Snackbar.LENGTH_SHORT).show();
            return;
        }
        Intent vpnPrepareIntent = VpnService.prepare(requireContext());
        if (vpnPrepareIntent != null) {
            vpnConsentLauncher.launch(vpnPrepareIntent);
        } else {
            initiateTunnel();
        }
    }

    private void initiateTunnel() {
        VpnProfile active = repository.getActiveProfile();
        ContextCompat.startForegroundService(requireContext(), new Intent(requireContext(), NexoraControlService.class));
        TunnelRuntimeManager.connect(requireContext().getApplicationContext(), active);
    }

    private void renderTunnelState(TunnelState state) {
        int colorRes;
        String label;
        switch (state) {
            case CONNECTED:
                colorRes = R.color.status_connected;
                label = getString(R.string.status_connected);
                pulseAnimator.cancel();
                binding.viewPulseRing.setScaleX(1.06f);
                binding.viewPulseRing.setScaleY(1.06f);
                binding.viewPulseRing.setAlpha(0.85f);
                break;
            case CONNECTING:
            case RECONNECTING:
                colorRes = R.color.status_connecting;
                label = state == TunnelState.RECONNECTING
                        ? getString(R.string.status_reconnecting)
                        : getString(R.string.status_connecting);
                pulseAnimator.start();
                break;
            case ERROR:
                colorRes = R.color.status_error;
                label = getString(R.string.status_error);
                pulseAnimator.cancel();
                binding.viewPulseRing.setScaleX(1.0f);
                binding.viewPulseRing.setScaleY(1.0f);
                binding.viewPulseRing.setAlpha(0.35f);
                break;
            default:
                colorRes = R.color.status_disconnected;
                label = getString(R.string.status_disconnected);
                pulseAnimator.cancel();
                binding.viewPulseRing.setScaleX(1.0f);
                binding.viewPulseRing.setScaleY(1.0f);
                binding.viewPulseRing.setAlpha(0.35f);
                break;
        }
        int resolvedColor = ContextCompat.getColor(requireContext(), colorRes);
        binding.tvConnectionStatus.setText(label);
        binding.tvConnectionStatus.setTextColor(resolvedColor);
        binding.btnConnect.setIconTint(android.content.res.ColorStateList.valueOf(resolvedColor));
    }

    private void setupPulseAnimation() {
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
                binding.viewPulseRing,
                PropertyValuesHolder.ofFloat("scaleX", 1.0f, 1.14f),
                PropertyValuesHolder.ofFloat("scaleY", 1.0f, 1.14f),
                PropertyValuesHolder.ofFloat("alpha", 0.25f, 0.8f)
        );
        pulseAnimator.setDuration(900);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
    }

    private String formatDuration(long sec) {
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s);
    }

    private String formatRate(long bytesPerSec) {
        if (bytesPerSec < 1024) return bytesPerSec + " B/s";
        if (bytesPerSec < 1024 * 1024) return String.format(Locale.US, "%.1f KB/s", bytesPerSec / 1024.0);
        return String.format(Locale.US, "%.2f MB/s", bytesPerSec / (1024.0 * 1024.0));
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
        return String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }
}
