package com.nexora.vpn.ui;

import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.snackbar.Snackbar;
import com.nexora.vpn.databinding.FragmentSettingsBinding;
import com.nexora.vpn.storage.SecureProfileRepository;
import com.nexora.vpn.util.NexoraLogger;

public class SettingsFragment extends Fragment {
    private FragmentSettingsBinding binding;
    private SecureProfileRepository repository;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        repository = new SecureProfileRepository(requireContext());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.etPrimaryDns.setText(repository.getPrimaryDns());
        binding.etSecondaryDns.setText(repository.getSecondaryDns());
        binding.switchIpv6.setChecked(repository.isIpv6Enabled());
        binding.switchAutoReconnect.setChecked(repository.isAutoReconnectEnabled());
        binding.etSelectiveCidrs.setText(repository.getSelectiveCidrs());

        binding.btnSaveNetworkSettings.setOnClickListener(v -> {
            repository.saveNetworkSettings(
                    String.valueOf(binding.etPrimaryDns.getText()),
                    String.valueOf(binding.etSecondaryDns.getText()),
                    binding.switchIpv6.isChecked(),
                    binding.switchAutoReconnect.isChecked(),
                    String.valueOf(binding.etSelectiveCidrs.getText())
            );
            NexoraLogger.log("Updated DNS / Dual-Stack / Selective CIDR settings.");
            Snackbar.make(binding.getRoot(), "Network settings saved.", Snackbar.LENGTH_SHORT).show();
        });

        binding.btnManagePerApp.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AppRoutingActivity.class)));

        binding.btnOpenSystemVpnSettings.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_VPN_SETTINGS));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        });
    }
}
