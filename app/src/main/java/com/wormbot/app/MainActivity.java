package com.wormbot.app;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    static { System.loadLibrary("node"); System.loadLibrary("wormbot"); }
    private static native void nativeStartNode(String botDir, String logFile, String phone);
    private static native void nativeStopNode();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private EditText phone, endpoint, apiKey, model, prefix;
    private TextView status, pairing, logs, stats;
    private Button start, stop;
    private File botDir, logFile, configFile;
    private long logOffset = 0;
    private boolean running = false;
    private int messagesSeen = 0;

    private int bg = Color.rgb(10, 13, 23), panel = Color.rgb(21, 27, 43);
    private int accent = Color.rgb(157, 123, 255), muted = Color.rgb(157, 169, 194);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        botDir = new File(getFilesDir(), "bot");
        logFile = new File(getFilesDir(), "bot.log");
        configFile = new File(botDir, "config.json");
        try { prepareBotFiles(); } catch (Exception e) { toast("Setup error: " + e.getMessage()); }
        buildUi();
        pollLogs();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bg);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        scroll.addView(root);

        TextView brand = text("WORM BOT", 27, Color.WHITE, true);
        root.addView(brand);
        TextView sub = text("V2 ULTRA  •  ON-DEVICE WHATSAPP COMPANION", 10, muted, true);
        sub.setPadding(0, dp(4), 0, dp(20)); root.addView(sub);

        LinearLayout statusCard = card(root);
        status = text("● DISCONNECTED", 15, 0xFFFF8294, true);
        statusCard.addView(status);
        stats = text("Runtime: idle   •   Messages: 0", 11, muted, false);
        statusCard.addView(stats);

        section(root, "CONNECTION");
        LinearLayout conn = card(root);
        phone = field("Nomor WhatsApp (62xxxxxxxxxx)", InputTypeCompat.PHONE);
        conn.addView(phone);
        pairing = text("Pairing code akan muncul di sini.", 16, accent, true);
        pairing.setPadding(0, dp(12), 0, dp(8)); conn.addView(pairing);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        start = button("START BOT", accent); stop = button("STOP", 0xFF39445C);
        start.setOnClickListener(v -> startBot());
        stop.setOnClickListener(v -> stopBot());
        buttons.addView(start, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(48), 1); sp.leftMargin = dp(8);
        buttons.addView(stop, sp); conn.addView(buttons);

        section(root, "AI CONFIGURATION");
        LinearLayout ai = card(root);
        endpoint = field("OpenAI-compatible base URL (contoh https://api.example.com/v1)", InputTypeCompat.TEXT);
        apiKey = field("API key (disimpan privat di perangkat)", InputTypeCompat.PASSWORD);
        model = field("Model (contoh llama-3.3-70b-versatile)", InputTypeCompat.TEXT);
        ai.addView(endpoint); ai.addView(apiKey); ai.addView(model);
        Button saveAi = button("SAVE AI SETTINGS", 0xFF34415D);
        saveAi.setOnClickListener(v -> saveConfig()); ai.addView(saveAi);

        section(root, "BOT SETTINGS");
        LinearLayout settings = card(root);
        prefix = field("Command prefix (default .)", InputTypeCompat.TEXT);
        settings.addView(prefix);
        Button savePrefix = button("SAVE BOT SETTINGS", 0xFF34415D);
        savePrefix.setOnClickListener(v -> saveConfig()); settings.addView(savePrefix);

        section(root, "COMMANDS");
        LinearLayout cmds = card(root);
        cmds.addView(text(".menu   .ping   .alive   .ai <pertanyaan>   .sticker", 12, Color.WHITE, false));
        cmds.addView(text("Bot hanya merespons perintah dengan prefix. Gunakan secara wajar; flood protection aktif.", 10, muted, false));

        section(root, "LIVE CONSOLE");
        LinearLayout console = card(root);
        logs = text("Menunggu log…", 10, 0xFFB7C4DE, false);
        logs.setTypeface(Typeface.MONOSPACE);
        console.addView(logs);

        setContentView(scroll);
        loadConfigToFields();
    }

    private void startBot() {
        String n = phone.getText().toString().replaceAll("[^0-9]", "");
        if (n.length() < 10 || !n.startsWith("62")) { toast("Gunakan format 62xxxxxxxxxx"); return; }
        if (running) { toast("Bot sedang berjalan"); return; }
        saveConfig();
        running = true; logOffset = 0;
        try { if (logFile.exists()) new FileOutputStream(logFile, false).close(); } catch (Exception ignored) {}
        status.setText("● STARTING"); status.setTextColor(0xFFFFD479);
        start.setEnabled(false);
        new Thread(() -> {
            try { nativeStartNode(botDir.getAbsolutePath(), logFile.getAbsolutePath(), n); }
            catch (Throwable t) { handler.post(() -> { running = false; start.setEnabled(true); appendUi("Native start failed: " + t); }); }
        }).start();
    }

    private void stopBot() {
        if (!running) { toast("Bot belum berjalan"); return; }
        try { nativeStopNode(); } catch (Throwable ignored) {}
        running = false; start.setEnabled(true);
        status.setText("● STOP REQUESTED"); status.setTextColor(0xFFFFD479);
        pairing.setText("Permintaan berhenti dikirim.");
    }

    private void saveConfig() {
        try {
            String old = read(configFile);
            org.json.JSONObject c = new org.json.JSONObject(old);
            c.put("aiEndpoint", endpoint.getText().toString().trim().replaceAll("/+$", ""));
            c.put("aiKey", apiKey.getText().toString().trim());
            c.put("aiModel", model.getText().toString().trim());
            String p = prefix.getText().toString().trim();
            c.put("prefix", p.isEmpty() ? "." : p.substring(0, 1));
            write(configFile, c.toString(2));
            toast("Pengaturan tersimpan");
        } catch (Exception e) { toast("Gagal menyimpan: " + e.getMessage()); }
    }

    private void loadConfigToFields() {
        try {
            org.json.JSONObject c = new org.json.JSONObject(read(configFile));
            endpoint.setText(c.optString("aiEndpoint", ""));
            apiKey.setText(c.optString("aiKey", ""));
            model.setText(c.optString("aiModel", "llama-3.3-70b-versatile"));
            prefix.setText(c.optString("prefix", "."));
        } catch (Exception ignored) {}
    }

    private void pollLogs() {
        try {
            if (logFile.exists()) {
                RandomAccessFile f = new RandomAccessFile(logFile, "r");
                f.seek(Math.min(logOffset, f.length()));
                String line; StringBuilder b = new StringBuilder();
                while ((line = f.readLine()) != null) {
                    String s = new String(line.getBytes("ISO-8859-1"), StandardCharsets.UTF_8);
                    b.append(s).append('\n');
                    if (s.contains("PAIRING_CODE:")) {
                        String code = s.substring(s.indexOf("PAIRING_CODE:") + 13).trim();
                        pairing.setText("PAIRING CODE: " + code);
                    } else if (s.contains("PAIRING_ERROR:")) {
                        pairing.setText("Pairing error: " + s.substring(s.indexOf("PAIRING_ERROR:") + 14).trim());
                    } else if (s.contains("Connected!")) {
                        status.setText("● CONNECTED"); status.setTextColor(0xFF69E6B0);
                        pairing.setText("WhatsApp berhasil terhubung.");
                    } else if (s.contains("CONNECTION_CLOSED")) {
                        status.setText("● RECONNECTING"); status.setTextColor(0xFFFFD479);
                    }
                }
                logOffset = f.length(); f.close();
                if (b.length() > 0) appendUi(b.toString());
            }
        } catch (Exception ignored) {}
        stats.setText("Runtime: " + (running ? "active" : "idle") + "   •   Messages: lihat console");
        handler.postDelayed(this::pollLogs, 1000);
    }

    private void appendUi(String s) {
        String old = logs.getText().toString();
        String next = old + s;
        if (next.length() > 12000) next = next.substring(next.length() - 10000);
        logs.setText(next);
    }

    private void prepareBotFiles() throws IOException {
        botDir.mkdirs(); new File(botDir, "plugins").mkdirs();
        copyAsset("bot/bot.js", new File(botDir, "bot.js"));
        copyAsset("bot/package.json", new File(botDir, "package.json"));
        copyAsset("bot/config.json", configFile);
        copyAsset("bot/plugins/ai.js", new File(botDir, "plugins/ai.js"));
        copyAsset("bot/plugins/sticker.js", new File(botDir, "plugins/sticker.js"));
    }
    private void copyAsset(String name, File out) throws IOException {
        if (out.exists()) return;
        out.getParentFile().mkdirs();
        try (InputStream in = getAssets().open(name); FileOutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[8192]; int n; while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        }
    }
    private static String read(File f) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (InputStream in = new FileInputStream(f)) { byte[] x = new byte[4096]; int n; while ((n=in.read(x))>0)b.write(x,0,n); }
        return b.toString("UTF-8");
    }
    private static void write(File f, String s) throws IOException {
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(s.getBytes(StandardCharsets.UTF_8)); }
    }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(15), dp(14), dp(15), dp(14)); c.setBackgroundColor(panel);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.bottomMargin = dp(12); parent.addView(c, p); return c;
    }
    private void section(LinearLayout root, String s) {
        TextView t = text(s, 11, accent, true); t.setPadding(dp(2), dp(14), 0, dp(8)); root.addView(t);
    }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private EditText field(String hint, int type) {
        EditText e = new EditText(this); e.setSingleLine(true); e.setTextSize(13); e.setHint(hint);
        e.setHintTextColor(muted); e.setTextColor(Color.WHITE); e.setPadding(dp(10), dp(8), dp(10), dp(8));
        e.setInputType(type); e.setBackgroundColor(0xFF111827);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48)); p.bottomMargin = dp(8); e.setLayoutParams(p); return e;
    }
    private Button button(String s, int color) {
        Button b = new Button(this); b.setText(s); b.setTextSize(11); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color)); return b;
    }
    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    @Override protected void onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy(); }

    private static final class InputTypeCompat {
        static final int TEXT = android.text.InputType.TYPE_CLASS_TEXT;
        static final int PHONE = android.text.InputType.TYPE_CLASS_PHONE;
        static final int PASSWORD = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD;
    }
}
