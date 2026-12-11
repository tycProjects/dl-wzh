package com.qtas.vpn;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import androidx.core.content.ContextCompat;
import java.util.List;

public class MainActivity extends Activity {
    private ProfileStore store;
    private EditText input;
    private TextView status, selectedText;
    private Profile selected;
    private static final int VPN_PERMISSION_REQUEST = 510;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new ProfileStore(this);
        buildUi();
        handleIncoming(getIntent());
        refreshStatus();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncoming(intent);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 28, 28, 24);
        root.setBackgroundColor(Color.rgb(10, 15, 22));

        TextView title = new TextView(this);
        title.setText("QT-AS VPN  5.0");
        title.setTextColor(Color.WHITE);
        title.setTextSize(27);
        title.setGravity(Gravity.CENTER);
        root.addView(title, matchWrap());

        status = new TextView(this);
        status.setText("DISCONNECTED");
        status.setTextColor(Color.rgb(90, 220, 170));
        status.setTextSize(17);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 24, 0, 20);
        root.addView(status, matchWrap());

        selectedText = new TextView(this);
        selectedText.setText("No profile selected");
        selectedText.setTextColor(Color.LTGRAY);
        selectedText.setGravity(Gravity.CENTER);
        root.addView(selectedText, matchWrap());

        input = new EditText(this);
        input.setHint("Paste VLESS / VMess / Trojan / Happ link(s)");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP);
        root.addView(input, matchWrap());

        Button add = button("ADD PROFILE");
        add.setOnClickListener(v -> addProfile(input.getText().toString()));
        root.addView(add, matchWrap());

        Button choose = button("PROFILES");
        choose.setOnClickListener(v -> refreshProfiles());
        root.addView(choose, matchWrap());

        Button connect = button("CONNECT");
        connect.setOnClickListener(v -> connectSelected());
        root.addView(connect, matchWrap());

        Button disconnect = button("DISCONNECT");
        disconnect.setOnClickListener(v -> {
            Intent i = new Intent(this, QtVpnService.class).setAction(QtVpnService.ACTION_DISCONNECT);
            startService(i);
            status.setText("DISCONNECTING");
        });
        root.addView(disconnect, matchWrap());

        TextView note = new TextView(this);
        note.setText("Engine: sing-box / libbox 1.14.0. Supported link imports: VLESS, VMess and Trojan. Happ crypt4 stays encrypted unless the provider supplies its documented export format. Use only server profiles you are authorized to use.");
        note.setTextColor(Color.GRAY);
        note.setTextSize(12);
        note.setPadding(0, 18, 0, 0);
        root.addView(note, matchWrap());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    private LinearLayout.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(-1, -2); }
    private Button button(String text) { Button b = new Button(this); b.setText(text); return b; }

    private void addProfile(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) { toast("Paste a profile link first."); return; }
        String[] entries = value.split("\\s+(?=(?:vless|vmess|trojan|happ)://)", -1);
        int saved = 0;
        String firstError = null;
        for (String entry : entries) {
            String candidate = entry.trim();
            if (candidate.isEmpty()) continue;
            try {
                Profile p = ProfileParser.parse(candidate);
                store.add(p);
                selected = p;
                saved++;
            } catch (Exception e) { if (firstError == null) firstError = e.getMessage(); }
        }
        if (saved > 0) {
            input.setText("");
            selectedText.setText("Selected: " + selected.name + " (" + selected.type + ")");
            toast(saved + " profile(s) imported" + (firstError == null ? "" : ". Some entries skipped."));
        } else toast(firstError == null ? "No valid profile links found." : firstError);
    }

    private void refreshProfiles() {
        List<Profile> list = store.all();
        if (list.isEmpty()) { selectedText.setText("No profiles saved"); selected = null; return; }
        String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++) names[i] = list.get(i).name + "  [" + list.get(i).type + "]";
        new android.app.AlertDialog.Builder(this).setTitle("Choose profile").setItems(names, (d, which) -> {
            selected = list.get(which);
            selectedText.setText("Selected: " + selected.name + " (" + selected.type + ")");
            new android.app.AlertDialog.Builder(this).setTitle(selected.name).setItems(new String[]{"Use profile", "Delete profile"}, (dialog, action) -> {
                if (action == 0) selectedText.setText("Selected: " + selected.name);
                else { store.remove(which); selected = null; refreshProfiles(); }
            }).show();
        }).setNegativeButton("Close", null).show();
    }

    private void connectSelected() {
        if (selected == null) { toast("Select or add a profile first."); return; }
        final String config;
        try { config = ConfigGenerator.INSTANCE.create(selected); }
        catch (Exception e) { toast("Profile cannot start: " + e.getMessage()); return; }
        Intent permission = VpnService.prepare(this);
        if (permission != null) {
            pendingConfig = config;
            startActivityForResult(permission, VPN_PERMISSION_REQUEST);
        } else startTunnel(config);
    }

    private String pendingConfig;
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == VPN_PERMISSION_REQUEST && result == RESULT_OK && pendingConfig != null) startTunnel(pendingConfig);
        else if (request == VPN_PERMISSION_REQUEST) toast("VPN permission was not granted.");
        pendingConfig = null;
    }

    private void startTunnel(String config) {
        Intent service = new Intent(this, QtVpnService.class).setAction(QtVpnService.ACTION_CONNECT).putExtra(QtVpnService.EXTRA_CONFIG, config);
        ContextCompat.startForegroundService(this, service);
        status.setText("CONNECTING…");
    }

    private void refreshStatus() { status.setText(QtVpnService.getCurrentState()); }
    private void handleIncoming(Intent intent) { if (intent != null && intent.getDataString() != null && input != null) input.setText(intent.getDataString()); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
