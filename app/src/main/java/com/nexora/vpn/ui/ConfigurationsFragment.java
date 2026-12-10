package com.nexora.vpn.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.nexora.vpn.databinding.FragmentConfigurationsBinding;
import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.parser.ConfigurationParser;
import com.nexora.vpn.service.TunnelRuntimeManager;
import com.nexora.vpn.storage.SecureProfileRepository;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class ConfigurationsFragment extends Fragment implements ProfileAdapter.ProfileActionListener {
    private FragmentConfigurationsBinding binding;
    private SecureProfileRepository repository;
    private ProfileAdapter adapter;
    private ProtocolType pendingFileProtocol = ProtocolType.WIREGUARD;

    private final ActivityResultLauncher<Intent> filePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                    handlePickedFile(result.getData().getData());
                }
            }
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentConfigurationsBinding.inflate(inflater, container, false);
        repository = new SecureProfileRepository(requireContext());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new ProfileAdapter(this);
        binding.rvProfiles.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvProfiles.setAdapter(adapter);

        binding.btnImportWireGuard.setOnClickListener(v -> showWireGuardImportOptions());
        binding.btnImportOpenVpn.setOnClickListener(v -> showOpenVpnImportOptions());
        binding.btnImportSocks5.setOnClickListener(v -> showManualProxyDialog(ProtocolType.SOCKS5, null));
        binding.btnImportHttpConnect.setOnClickListener(v -> showManualProxyDialog(ProtocolType.HTTP_CONNECT, null));
        binding.btnImportShadowsocks.setOnClickListener(v -> showUriImportDialog(
                "Import Shadowsocks URI (ss://)",
                "ss://YWVzLTI1Ni1nY206cGFzc3dvcmQ=@example.com:8388#Server",
                true
        ));
        binding.btnImportHapp.setOnClickListener(v -> showUriImportDialog(
                "Import Happ-Compatible URI / Code",
                "socks5://user:pass@host:1080#Node or http://host:8080#Node",
                false
        ));

        reloadProfiles();
    }

    private void reloadProfiles() {
        List<VpnProfile> list = repository.getAllProfiles();
        binding.tvEmptyProfiles.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.submitList(list, repository.getActiveProfileId());
    }

    private void showWireGuardImportOptions() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Import WireGuard Configuration")
                .setItems(new String[]{"Import .conf File", "Paste WireGuard Config Text"}, (dialog, which) -> {
                    if (which == 0) {
                        pendingFileProtocol = ProtocolType.WIREGUARD;
                        launchFilePicker();
                    } else {
                        showPasteRawConfigDialog(ProtocolType.WIREGUARD, null);
                    }
                })
                .show();
    }

    private void showOpenVpnImportOptions() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Import OpenVPN (.ovpn) Profile")
                .setItems(new String[]{"Import .ovpn File", "Paste .ovpn Config Text"}, (dialog, which) -> {
                    if (which == 0) {
                        pendingFileProtocol = ProtocolType.OPENVPN;
                        launchFilePicker();
                    } else {
                        showPasteRawConfigDialog(ProtocolType.OPENVPN, null);
                    }
                })
                .show();
    }

    private void launchFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        filePickerLauncher.launch(intent);
    }

    private void handlePickedFile(Uri uri) {
        try (InputStream is = requireContext().getContentResolver().openInputStream(uri);
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("
");
            }
            String content = sb.toString();
            String fileName = uri.getLastPathSegment();
            if (fileName != null && fileName.contains("/")) {
                fileName = fileName.substring(fileName.lastIndexOf('/') + 1);
            }

            VpnProfile profile = (pendingFileProtocol == ProtocolType.WIREGUARD)
                    ? ConfigurationParser.parseWireGuard(fileName, content)
                    : ConfigurationParser.parseOpenVpn(fileName, content, "", "");

            repository.saveProfile(profile);
            reloadProfiles();
            Snackbar.make(binding.getRoot(), "Imported: " + profile.getName(), Snackbar.LENGTH_SHORT).show();
        } catch (Exception e) {
            showValidationError(e.getMessage());
        }
    }

    private void showPasteRawConfigDialog(ProtocolType protocol, @Nullable VpnProfile existing) {
        LinearLayout container = buildDialogContainer();
        EditText etName = addInput(container, "Profile Name", existing != null ? existing.getName() : "");
        EditText etConfig = addInput(container, protocol == ProtocolType.WIREGUARD ? "[Interface]
PrivateKey = ...
[Peer]
..." : "client
remote vpn.example.com 1194
...", existing != null ? existing.getRawConfig() : "");
        etConfig.setMinLines(6);

        EditText etUser = null;
        EditText etPass = null;
        if (protocol == ProtocolType.OPENVPN) {
            etUser = addInput(container, "Optional Username", existing != null ? existing.getUsername() : "");
            etPass = addInput(container, "Optional Password", existing != null ? existing.getPassword() : "");
            etPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }

        final EditText fUser = etUser;
        final EditText fPass = etPass;

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle((existing == null ? "Import " : "Edit ") + protocol.getDisplayName())
                .setView(container)
                .setPositiveButton("Validate & Save", (d, w) -> {
                    try {
                        VpnProfile parsed = (protocol == ProtocolType.WIREGUARD)
                                ? ConfigurationParser.parseWireGuard(etName.getText().toString(), etConfig.getText().toString())
                                : ConfigurationParser.parseOpenVpn(
                                        etName.getText().toString(),
                                        etConfig.getText().toString(),
                                        fUser != null ? fUser.getText().toString() : "",
                                        fPass != null ? fPass.getText().toString() : ""
                                );
                        if (existing != null) parsed.setId(existing.getId());
                        repository.saveProfile(parsed);
                        reloadProfiles();
                    } catch (ConfigurationParser.ParseException e) {
                        showValidationError(e.getMessage());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showManualProxyDialog(ProtocolType protocol, @Nullable VpnProfile existing) {
        LinearLayout container = buildDialogContainer();
        EditText etName = addInput(container, "Profile Name", existing != null ? existing.getName() : "");
        EditText etHost = addInput(container, "Server Host / IP", existing != null ? existing.getServerHost() : "");
        EditText etPort = addInput(container, "Port (e.g. 1080 or 8080)", existing != null ? String.valueOf(existing.getServerPort()) : "");
        etPort.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText etUser = addInput(container, "Username (Optional)", existing != null ? existing.getUsername() : "");
        EditText etPass = addInput(container, "Password (Optional)", existing != null ? existing.getPassword() : "");
        etPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle((existing == null ? "Configure " : "Edit ") + protocol.getDisplayName())
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        int port = Integer.parseInt(etPort.getText().toString().trim());
                        VpnProfile p = ConfigurationParser.createManualProxy(
                                etName.getText().toString(),
                                protocol,
                                etHost.getText().toString(),
                                port,
                                etUser.getText().toString(),
                                etPass.getText().toString()
                        );
                        if (existing != null) p.setId(existing.getId());
                        repository.saveProfile(p);
                        reloadProfiles();
                    } catch (Exception e) {
                        showValidationError(e.getMessage());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showUriImportDialog(String title, String hint, boolean isShadowsocks) {
        LinearLayout container = buildDialogContainer();
        EditText etUri = addInput(container, hint, "");

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setView(container)
                .setPositiveButton("Parse & Save", (d, w) -> {
                    try {
                        VpnProfile parsed = isShadowsocks
                                ? ConfigurationParser.parseShadowsocksUri(etUri.getText().toString())
                                : ConfigurationParser.parseHappUri(etUri.getText().toString());
                        repository.saveProfile(parsed);
                        reloadProfiles();
                        if (parsed.getSupportNotice() != null) {
                            showValidationError(parsed.getSupportNotice());
                        }
                    } catch (ConfigurationParser.ParseException e) {
                        showValidationError(e.getMessage());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showValidationError(String msg) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Configuration Notice")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    private LinearLayout buildDialogContainer() {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);
        return layout;
    }

    private EditText addInput(LinearLayout parent, String hint, String value) {
        EditText et = new EditText(requireContext());
        et.setHint(hint);
        et.setText(value);
        parent.addView(et);
        return et;
    }

    @Override
    public void onConnect(VpnProfile profile) {
        repository.setActiveProfileId(profile.getId());
        reloadProfiles();
        if (!profile.getProtocol().isTunnelExecutionSupported()) {
            showValidationError(profile.getSupportNotice());
            return;
        }
        TunnelRuntimeManager.connect(requireContext().getApplicationContext(), profile);
        Snackbar.make(binding.getRoot(), "Selected & connecting: " + profile.getName(), Snackbar.LENGTH_SHORT).show();
    }

    @Override
    public void onEdit(VpnProfile profile) {
        switch (profile.getProtocol()) {
            case WIREGUARD:
            case OPENVPN:
                showPasteRawConfigDialog(profile.getProtocol(), profile);
                break;
            case SOCKS5:
            case HTTP_CONNECT:
                showManualProxyDialog(profile.getProtocol(), profile);
                break;
            default:
                LinearLayout container = buildDialogContainer();
                EditText etName = addInput(container, "Profile Name", profile.getName());
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Rename Profile")
                        .setView(container)
                        .setPositiveButton("Save", (d, w) -> {
                            profile.setName(etName.getText().toString().trim());
                            repository.saveProfile(profile);
                            reloadProfiles();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
        }
    }

    @Override
    public void onExport(VpnProfile profile) {
        String exported = ConfigurationParser.exportProfile(profile);
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("NEXORA VPN Profile", exported));
            Snackbar.make(binding.getRoot(), "Exported configuration copied to clipboard.", Snackbar.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDelete(VpnProfile profile) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete Profile")
                .setMessage("Remove '" + profile.getName() + "' permanently from encrypted storage?")
                .setPositiveButton("Delete", (d, w) -> {
                    repository.deleteProfile(profile.getId());
                    reloadProfiles();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
