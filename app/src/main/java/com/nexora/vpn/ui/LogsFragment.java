package com.nexora.vpn.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.snackbar.Snackbar;
import com.nexora.vpn.databinding.FragmentLogsBinding;
import com.nexora.vpn.util.NexoraLogger;

public class LogsFragment extends Fragment {
    private FragmentLogsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentLogsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        NexoraLogger.getLogs().observe(getViewLifecycleOwner(), text -> {
            binding.tvLogs.setText(text);
            binding.svLogs.post(() -> binding.svLogs.fullScroll(View.FOCUS_DOWN));
        });

        binding.btnCopyLogs.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("NEXORA Logs", binding.tvLogs.getText()));
                Snackbar.make(binding.getRoot(), "Redacted logs copied.", Snackbar.LENGTH_SHORT).show();
            }
        });

        binding.btnClearLogs.setOnClickListener(v -> NexoraLogger.clear());
    }
}
