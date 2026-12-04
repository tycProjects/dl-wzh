package com.irham.blastbot;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE = 4101;
    private static final int REQUEST_NOTIFICATIONS = 4102;

    private CheckBox autoResolutionCheck;
    private EditText widthInput;
    private EditText heightInput;
    private Spinner modeSpinner;
    private TextView permissionStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(26), dp(20), dp(28));
        root.setBackgroundColor(0xFF0B1220);
        scroll.addView(root);

        TextView brand = text("BLASTBOT", 28, 0xFF72FFD1, true);
        root.addView(brand, matchWrap());
        TextView subtitle = text("Game assistant untuk Block Blast", 14, 0xFFB7C8D8, false);
        subtitle.setPadding(0, dp(4), 0, dp(20));
        root.addView(subtitle, matchWrap());

        addSection(root, "1. Izin Android", "Overlay dan Aksesibilitas diperlukan untuk menampilkan bubble dan mengirim gerakan seret.");
        Button overlayButton = button("Izinkan overlay mengambang", 0xFF1C6E63);
        root.addView(overlayButton, matchWrap());
        overlayButton.setOnClickListener(v -> openOverlaySettings());
        Button accessibilityButton = button("Aktifkan Aksesibilitas BlastBot", 0xFF284C78);
        root.addView(accessibilityButton, matchWrap());
        accessibilityButton.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        permissionStatus = text("Status izin akan diperbarui saat halaman dibuka kembali.", 12, 0xFFB7C8D8, false);
        permissionStatus.setPadding(0, dp(8), 0, dp(14));
        root.addView(permissionStatus, matchWrap());

        addSection(root, "2. Pengaturan resolusi", "Auto-detect tanpa kalibrasi manual. Resolusi menentukan ukuran gambar analisis; rasio layar dijaga agar papan tidak melebar atau gepeng. Gambar analisis dibatasi agar pemakaian memori tetap aman.");
        autoResolutionCheck = new CheckBox(this);
        autoResolutionCheck.setText("Gunakan resolusi layar perangkat otomatis");
        autoResolutionCheck.setTextColor(0xFFEAF3FA);
        autoResolutionCheck.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF72FFD1));
        root.addView(autoResolutionCheck, matchWrap());

        LinearLayout resolutionRow = new LinearLayout(this);
        resolutionRow.setOrientation(LinearLayout.HORIZONTAL);
        widthInput = numberInput("Lebar", 473);
        heightInput = numberInput("Tinggi", 1058);
        LinearLayout.LayoutParams fieldParams = new LinearLayout.LayoutParams(0, dp(52), 1f);
        fieldParams.rightMargin = dp(8);
        resolutionRow.addView(widthInput, fieldParams);
        LinearLayout.LayoutParams fieldParams2 = new LinearLayout.LayoutParams(0, dp(52), 1f);
        fieldParams2.leftMargin = dp(8);
        resolutionRow.addView(heightInput, fieldParams2);
        root.addView(resolutionRow, matchWrap());
        autoResolutionCheck.setChecked(SettingsStore.isAutoResolution(this));
        widthInput.setText(String.valueOf(SettingsStore.getReferenceWidth(this)));
        heightInput.setText(String.valueOf(SettingsStore.getReferenceHeight(this)));
        updateResolutionInputs();
        autoResolutionCheck.setOnCheckedChangeListener((buttonView, isChecked) -> updateResolutionInputs());

        addSection(root, "3. Mode bermain", "Mode default: Otomatis Seret. Mode Rekomendasi menunggu konfirmasi sebelum setiap langkah.");
        modeSpinner = new Spinner(this);
        String[] modes = {"Otomatis Seret", "Rekomendasi"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, modes);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        modeSpinner.setAdapter(adapter);
        modeSpinner.setSelection(SettingsStore.MODE_RECOMMEND.equals(SettingsStore.getMode(this)) ? 1 : 0);
        root.addView(modeSpinner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        TextView speedInfo = text("Kecepatan awal: Normal (~1 detik per langkah). Kecepatan bisa diubah dari menu overlay.", 12, 0xFFB7C8D8, false);
        speedInfo.setPadding(0, dp(8), 0, dp(16));
        root.addView(speedInfo, matchWrap());

        addSection(root, "4. Mulai", "Buka Block Blast setelah bubble muncul. Letakkan bubble di luar papan dan tray, lalu pastikan papan serta kepingan yang tersedia terlihat penuh.");
        Button startButton = button("Simpan pengaturan & mulai screen capture", 0xFF167D69);
        root.addView(startButton, matchWrap());
        startButton.setOnClickListener(v -> saveAndRequestCapture());
        Button stopButton = button("Hentikan BlastBot", 0xFF713647);
        root.addView(stopButton, matchWrap());
        stopButton.setOnClickListener(v -> stopBot());

        TextView note = text("Catatan: Android akan menampilkan dialog izin screen capture setiap sesi. Aksesibilitas hanya dipakai untuk mengirim drag saat Anda menekan Mulai.", 11, 0xFF8FA4B7, false);
        note.setPadding(0, dp(18), 0, 0);
        root.addView(note, matchWrap());
        setContentView(scroll);
    }

    private void addSection(LinearLayout root, String heading, String description) {
        TextView title = text(heading, 17, 0xFFF2F7FC, true);
        title.setPadding(0, dp(16), 0, dp(4));
        root.addView(title, matchWrap());
        TextView body = text(description, 12, 0xFF9FB2C4, false);
        body.setPadding(0, 0, 0, dp(10));
        root.addView(body, matchWrap());
    }

    private EditText numberInput(String hint, int defaultValue) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint(hint);
        input.setText(String.valueOf(defaultValue));
        input.setTextColor(0xFFF5FAFF);
        input.setHintTextColor(0xFF7F94A8);
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setBackgroundColor(0xFF182638);
        return input;
    }

    private Button button(String label, int color) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(label);
        button.setTextSize(13f);
        button.setTextColor(0xFFF7FBFF);
        button.setMinHeight(dp(48));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = dp(8);
        button.setLayoutParams(params);
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        return text;
    }

    private void updateResolutionInputs() {
        boolean enabled = autoResolutionCheck != null && !autoResolutionCheck.isChecked();
        if (widthInput != null) widthInput.setEnabled(enabled);
        if (heightInput != null) heightInput.setEnabled(enabled);
        if (widthInput != null) widthInput.setAlpha(enabled ? 1f : 0.45f);
        if (heightInput != null) heightInput.setAlpha(enabled ? 1f : 0.45f);
    }

    private void saveAndRequestCapture() {
        int width = parseDimension(widthInput, 473);
        int height = parseDimension(heightInput, 1058);
        if (!autoResolutionCheck.isChecked() && (width < 240 || width > 4320 || height < 400 || height > 7680)) {
            Toast.makeText(this, "Resolusi harus: lebar 240–4320 dan tinggi 400–7680.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!autoResolutionCheck.isChecked() && !matchesScreenAspectRatio(width, height)) {
            Toast.makeText(this, "Rasio resolusi harus mendekati rasio layar perangkat. Gunakan Auto bila ragu.", Toast.LENGTH_LONG).show();
            return;
        }
        String mode = modeSpinner.getSelectedItemPosition() == 1
                ? SettingsStore.MODE_RECOMMEND : SettingsStore.MODE_AUTO;
        SettingsStore.save(this, autoResolutionCheck.isChecked(), width, height, mode,
                SettingsStore.getSpeedMs(this));

        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Izinkan overlay terlebih dahulu, lalu tekan tombol mulai lagi.", Toast.LENGTH_LONG).show();
            openOverlaySettings();
            return;
        }
        if (!isAccessibilityEnabled()) {
            Toast.makeText(this, "Aktifkan layanan Aksesibilitas BlastBot, lalu kembali ke aplikasi.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }

        if (BotController.captureReady) {
            startService(new Intent(this, OverlayService.class));
            Toast.makeText(this, "Screen capture sudah aktif. Gunakan bubble BlastBot.", Toast.LENGTH_SHORT).show();
            return;
        }
        MediaProjectionManager manager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        if (manager == null) {
            Toast.makeText(this, "Layanan screen capture Android tidak tersedia di perangkat ini.", Toast.LENGTH_LONG).show();
            return;
        }
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CAPTURE);
    }

    private boolean matchesScreenAspectRatio(int width, int height) {
        WindowManager manager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (manager == null) return false;
        Display display = manager.getDefaultDisplay();
        DisplayMetrics metrics = new DisplayMetrics();
        display.getRealMetrics(metrics);
        if (metrics.widthPixels <= 0 || metrics.heightPixels <= 0) return false;
        float actualRatio = metrics.widthPixels / (float) metrics.heightPixels;
        float requestedRatio = width / (float) height;
        return Math.abs(requestedRatio - actualRatio) / actualRatio <= 0.08f;
    }

    private int parseDimension(EditText field, int fallback) {
        try {
            String text = field.getText().toString().trim();
            return text.isEmpty() ? fallback : Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= 23) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        }
    }

    private boolean isAccessibilityEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName service = new ComponentName(this, GameAccessibilityService.class);
        String fullTarget = service.flattenToString();
        String shortTarget = service.flattenToShortString();
        for (String component : enabled.split(":")) {
            if (fullTarget.equalsIgnoreCase(component) || shortTarget.equalsIgnoreCase(component)) return true;
        }
        return false;
    }

    private void stopBot() {
        BotController.stop("BlastBot dihentikan dari aplikasi.");
        stopService(new Intent(this, OverlayService.class));
        stopService(new Intent(this, ScreenCaptureService.class));
        Toast.makeText(this, "BlastBot dihentikan.", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_CAPTURE) return;
        if (resultCode != RESULT_OK || data == null) {
            Toast.makeText(this, "Izin screen capture dibatalkan.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent capture = new Intent(this, ScreenCaptureService.class)
                .setAction(ScreenCaptureService.ACTION_START)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(capture); else startService(capture);
        Intent overlay = new Intent(this, OverlayService.class);
        startService(overlay);
        Toast.makeText(this, "BlastBot aktif. Pindah ke Block Blast.", Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (permissionStatus != null) {
            boolean overlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
            boolean accessibility = isAccessibilityEnabled();
            permissionStatus.setText("Overlay: " + (overlay ? "Aktif" : "Belum aktif")
                    + "   •   Aksesibilitas: " + (accessibility ? "Aktif" : "Belum aktif"));
            permissionStatus.setTextColor(overlay && accessibility ? 0xFF72FFD1 : 0xFFF0BC72);
        }
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
