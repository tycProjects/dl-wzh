package com.kozuo.shader;

import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.tabs.TabLayout;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private PresetManager presetManager;
    private ScheduleManager scheduleManager;

    // Current tab views
    private LinearLayout tabControls;
    private LinearLayout tabPresets;
    private LinearLayout tabSchedule;
    private LinearLayout tabPerApp;
    private LinearLayout tabSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
        presetManager   = new PresetManager(prefs);
        scheduleManager = new ScheduleManager(this, prefs);

        // ── Root layout ──────────────────────────────────────────────────────
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0D0D0D);

        // ── Header ───────────────────────────────────────────────────────────
        buildHeader(root);

        // ── Main ON/OFF switch ───────────────────────────────────────────────
        buildMasterSwitch(root);

        // ── Tab bar ──────────────────────────────────────────────────────────
        TabLayout tabs = new TabLayout(this);
        tabs.setBackgroundColor(0xFF1A1A1A);
        tabs.setTabTextColors(0xFF888888, 0xFFFFFFFF);
        tabs.setSelectedTabIndicatorColor(0xFF7C4DFF);
        tabs.addTab(tabs.newTab().setText("Controls"));
        tabs.addTab(tabs.newTab().setText("Presets"));
        tabs.addTab(tabs.newTab().setText("Schedule"));
        tabs.addTab(tabs.newTab().setText("Per-App"));
        tabs.addTab(tabs.newTab().setText("Settings"));
        root.addView(tabs, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(48)));

        // ── Tab content container ─────────────────────────────────────────────
        ScrollView scrollView = new ScrollView(this);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scrollView, svLp);

        LinearLayout contentHolder = new LinearLayout(this);
        contentHolder.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(contentHolder);

        // Build all tab content (hidden by default)
        tabControls = buildControlsTab();
        tabPresets  = buildPresetsTab();
        tabSchedule = buildScheduleTab();
        tabPerApp   = buildPerAppTab();
        tabSettings = buildSettingsTab();

        contentHolder.addView(tabControls);
        contentHolder.addView(tabPresets);
        contentHolder.addView(tabSchedule);
        contentHolder.addView(tabPerApp);
        contentHolder.addView(tabSettings);

        showTab(0);

        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { showTab(tab.getPosition()); }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        setContentView(root);

        // Handle intent extra (from floating button tap)
        String tab = getIntent().getStringExtra("tab");
        if ("presets".equals(tab)) {
            tabs.selectTab(tabs.getTabAt(1));
        }

        checkOverlayPermission();
    }

    // ── HEADER ───────────────────────────────────────────────────────────────
    private void buildHeader(LinearLayout root) {
        TextView title = new TextView(this);
        title.setText("⬛ Kozuo Shader");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(22);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setPadding(dpToPx(20), dpToPx(20), dpToPx(20), dpToPx(8));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("v2.0 — Full shader overlay engine");
        sub.setTextColor(0xFF7C4DFF);
        sub.setTextSize(12);
        sub.setPadding(dpToPx(20), 0, dpToPx(20), dpToPx(12));
        root.addView(sub);
    }

    // ── MASTER SWITCH ─────────────────────────────────────────────────────────
    private void buildMasterSwitch(LinearLayout root) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundColor(0xFF1A1A1A);
        row.setPadding(dpToPx(20), dpToPx(14), dpToPx(20), dpToPx(14));
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView label = new TextView(this);
        label.setText("SHADER ON/OFF");
        label.setTextColor(0xFFFFFFFF);
        label.setTextSize(15);
        label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        label.setLayoutParams(lp);
        row.addView(label);

        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(Constants.KEY_SHADER_ON, false));
        sw.setOnCheckedChangeListener((btn, checked) -> {
            prefs.edit().putBoolean(Constants.KEY_SHADER_ON, checked).apply();
            if (checked) startShader();
            else         stopShader();
        });
        row.addView(sw);

        // Divider
        View div = new View(this);
        div.setBackgroundColor(0xFF7C4DFF);
        div.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 2));

        root.addView(row);
        root.addView(div);
    }

    // ══════════════════════════════════════════════════════════════
    // TAB 1 — CONTROLS
    // ══════════════════════════════════════════════════════════════
    private LinearLayout buildControlsTab() {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(24));

        // ── DIM ──
        addSectionLabel(tab, "Dim");
        addSeekBar(tab, "Brightness Reduction", Constants.KEY_DIM, 0, 127, 0, 1f, false);

        // ── TINT ──
        addSectionLabel(tab, "Tint");
        addSeekBar(tab, "Hue (0°=Red, 120°=Green, 240°=Blue)", Constants.KEY_TINT_HUE, 0, 360, 0, 1f, false);
        addSeekBar(tab, "Tint Strength", Constants.KEY_TINT_STRENGTH, 0, 100, 0, 1f, false);

        // ── COLOUR FX ──
        addSectionLabel(tab, "Color Adjustments");
        addSeekBarFloat(tab, "Contrast", Constants.KEY_CONTRAST, 0.5f, 2.0f, 1.0f);
        addSeekBarFloat(tab, "Saturation", Constants.KEY_SATURATION, 0.0f, 2.0f, 1.0f);
        addSeekBarFloat(tab, "Temperature  (← Cool / Warm →)", Constants.KEY_TEMPERATURE, -1.0f, 1.0f, 0.0f);

        // ── VIGNETTE ──
        addSectionLabel(tab, "Vignette");
        addToggle(tab, "Enable Vignette", Constants.KEY_VIGNETTE, false);
        addSeekBar(tab, "Vignette Size", Constants.KEY_VIGNETTE_SIZE, 0, 100, 50, 1f, false);
        addToggle(tab, "Breathing Animation", Constants.KEY_VIGNETTE_BREATHE, false);

        // ── GRAIN ──
        addSectionLabel(tab, "Film Grain");
        addToggle(tab, "Enable Film Grain", Constants.KEY_GRAIN, false);
        addSeekBar(tab, "Grain Intensity", Constants.KEY_GRAIN_INTENSITY, 0, 100, 40, 1f, false);
        addToggle(tab, "Animated Grain (Film-like)", Constants.KEY_GRAIN_ANIMATED, true);

        // ── HAZE ──
        addSectionLabel(tab, "Haze / Dreamy Fade");
        addToggle(tab, "Enable Haze", Constants.KEY_HAZE, false);
        addSeekBar(tab, "Haze Intensity", Constants.KEY_HAZE_AMOUNT, 0, 80, 30, 1f, false);

        // ── CINEMATIC BARS ──
        addSectionLabel(tab, "Cinematic Bars");
        addToggle(tab, "Enable Cinematic Bars", Constants.KEY_CINEMA_BARS, false);
        addSeekBar(tab, "Bar Size (%)", Constants.KEY_BAR_SIZE, 0, 20, 10, 1f, false);

        return tab;
    }

    // ══════════════════════════════════════════════════════════════
    // TAB 2 — PRESETS
    // ══════════════════════════════════════════════════════════════
    private LinearLayout buildPresetsTab() {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(24));

        addSectionLabel(tab, "Built-in Presets");

        String[] builtIns = {
                Constants.PRESET_CINEMATIC,
                Constants.PRESET_MIDNIGHT,
                Constants.PRESET_GOLDEN_HOUR,
                Constants.PRESET_COLD_FILM,
                Constants.PRESET_CLEAN
        };
        String[] descriptions = {
                "Warm film look, vignette, grain, bars",
                "Deep blue night mode, dim, moody",
                "Orange warmth, haze, saturated",
                "Cyan cold tone, heavy grain, bars",
                "Reset everything to default"
        };

        for (int i = 0; i < builtIns.length; i++) {
            final String name = builtIns[i];
            final String desc = descriptions[i];
            addPresetCard(tab, name, desc, false);
        }

        addSectionLabel(tab, "Custom Presets");

        // Refresh custom preset list
        List<String> customs = presetManager.getCustomPresetNames();
        if (customs.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No custom presets yet. Save your current settings below.");
            empty.setTextColor(0xFF888888);
            empty.setTextSize(13);
            empty.setPadding(0, dpToPx(8), 0, dpToPx(8));
            tab.addView(empty);
        } else {
            for (String name : customs) {
                addPresetCard(tab, name, "Custom preset", true);
            }
        }

        // Save current as custom
        Button saveBtn = styledButton("💾  Save Current as Preset");
        saveBtn.setOnClickListener(v -> {
            EditText et = new EditText(this);
            et.setInputType(InputType.TYPE_CLASS_TEXT);
            et.setHint("Preset name...");
            new AlertDialog.Builder(this)
                    .setTitle("Save Preset")
                    .setView(et)
                    .setPositiveButton("Save", (d, w) -> {
                        String name = et.getText().toString().trim();
                        if (!name.isEmpty()) {
                            presetManager.saveCurrentAsCustom(name);
                            Toast.makeText(this, "Saved: " + name, Toast.LENGTH_SHORT).show();
                            refreshTab(1);
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        tab.addView(saveBtn, buttonLp());

        // Export / Import
        addSectionLabel(tab, "Export / Import");

        Button exportBtn = styledButton("📤  Export Current Settings");
        exportBtn.setOnClickListener(v -> exportSettings());
        tab.addView(exportBtn, buttonLp());

        Button importBtn = styledButton("📥  Import from File");
        importBtn.setOnClickListener(v -> importSettings());
        tab.addView(importBtn, buttonLp());

        return tab;
    }

    // ══════════════════════════════════════════════════════════════
    // TAB 3 — SCHEDULE
    // ══════════════════════════════════════════════════════════════
    private LinearLayout buildScheduleTab() {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(24));

        addSectionLabel(tab, "Auto Schedule");

        TextView info = new TextView(this);
        info.setText("Automatically enable/disable Kozuo Shader at set times. Great for night mode.");
        info.setTextColor(0xFF888888);
        info.setTextSize(13);
        info.setPadding(0, 0, 0, dpToPx(12));
        tab.addView(info);

        addToggle(tab, "Enable Auto Schedule", Constants.KEY_SCHEDULE_ON, false);

        // ON time picker
        int onH  = prefs.getInt(Constants.KEY_SCHEDULE_ON_H, 21);
        int onM  = prefs.getInt(Constants.KEY_SCHEDULE_ON_M, 0);
        int offH = prefs.getInt(Constants.KEY_SCHEDULE_OFF_H, 7);
        int offM = prefs.getInt(Constants.KEY_SCHEDULE_OFF_M, 0);

        TextView onTimeLabel = new TextView(this);
        onTimeLabel.setTextColor(0xFFFFFFFF);
        onTimeLabel.setTextSize(14);
        onTimeLabel.setPadding(0, dpToPx(8), 0, dpToPx(4));
        onTimeLabel.setText(String.format(Locale.US, "Shader ON at: %02d:%02d", onH, onM));
        tab.addView(onTimeLabel);

        Button pickOnBtn = styledButton("🕐  Pick ON Time");
        pickOnBtn.setOnClickListener(v -> {
            int h = prefs.getInt(Constants.KEY_SCHEDULE_ON_H, 21);
            int m = prefs.getInt(Constants.KEY_SCHEDULE_ON_M, 0);
            new TimePickerDialog(this, (tp, hh, mm) -> {
                prefs.edit().putInt(Constants.KEY_SCHEDULE_ON_H, hh)
                             .putInt(Constants.KEY_SCHEDULE_ON_M, mm).apply();
                onTimeLabel.setText(String.format(Locale.US, "Shader ON at: %02d:%02d", hh, mm));
                scheduleManager.reschedule();
            }, h, m, true).show();
        });
        tab.addView(pickOnBtn, buttonLp());

        TextView offTimeLabel = new TextView(this);
        offTimeLabel.setTextColor(0xFFFFFFFF);
        offTimeLabel.setTextSize(14);
        offTimeLabel.setPadding(0, dpToPx(8), 0, dpToPx(4));
        offTimeLabel.setText(String.format(Locale.US, "Shader OFF at: %02d:%02d", offH, offM));
        tab.addView(offTimeLabel);

        Button pickOffBtn = styledButton("🕐  Pick OFF Time");
        pickOffBtn.setOnClickListener(v -> {
            int h = prefs.getInt(Constants.KEY_SCHEDULE_OFF_H, 7);
            int m = prefs.getInt(Constants.KEY_SCHEDULE_OFF_M, 0);
            new TimePickerDialog(this, (tp, hh, mm) -> {
                prefs.edit().putInt(Constants.KEY_SCHEDULE_OFF_H, hh)
                             .putInt(Constants.KEY_SCHEDULE_OFF_M, mm).apply();
                offTimeLabel.setText(String.format(Locale.US, "Shader OFF at: %02d:%02d", hh, mm));
                scheduleManager.reschedule();
            }, h, m, true).show();
        });
        tab.addView(pickOffBtn, buttonLp());

        addSectionLabel(tab, "Night Preset");
        TextView nightInfo = new TextView(this);
        nightInfo.setText("Which preset to apply when the schedule turns ON:");
        nightInfo.setTextColor(0xFF888888);
        nightInfo.setTextSize(13);
        nightInfo.setPadding(0, 0, 0, dpToPx(8));
        tab.addView(nightInfo);

        String[] presetNames = {
                Constants.PRESET_CINEMATIC, Constants.PRESET_MIDNIGHT,
                Constants.PRESET_GOLDEN_HOUR, Constants.PRESET_COLD_FILM, Constants.PRESET_CLEAN
        };
        for (String p : presetNames) {
            Button btn = styledButtonSmall(p);
            btn.setOnClickListener(v -> {
                prefs.edit().putString(Constants.KEY_NIGHT_PRESET, p).apply();
                Toast.makeText(this, "Night preset: " + p, Toast.LENGTH_SHORT).show();
            });
            tab.addView(btn, buttonLp());
        }

        return tab;
    }

    // ══════════════════════════════════════════════════════════════
    // TAB 4 — PER-APP
    // ══════════════════════════════════════════════════════════════
    private LinearLayout buildPerAppTab() {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(24));

        addSectionLabel(tab, "Per-App Shader Profiles");

        TextView info = new TextView(this);
        info.setText("Apply a different shader preset for each app automatically. " +
                "Requires Usage Access permission.");
        info.setTextColor(0xFF888888);
        info.setTextSize(13);
        info.setPadding(0, 0, 0, dpToPx(12));
        tab.addView(info);

        addToggle(tab, "Enable Per-App Profiles", Constants.KEY_PER_APP_ON, false);

        Button permBtn = styledButton("🔑  Grant Usage Access Permission");
        permBtn.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        });
        tab.addView(permBtn, buttonLp());

        addSectionLabel(tab, "App Profiles");
        TextView profileInfo = new TextView(this);
        profileInfo.setText("Add apps and their target shader preset:");
        profileInfo.setTextColor(0xFF888888);
        profileInfo.setTextSize(13);
        profileInfo.setPadding(0, 0, 0, dpToPx(8));
        tab.addView(profileInfo);

        // Load existing profiles
        AppProfileManager apm = new AppProfileManager(prefs);
        List<String> appPackages = apm.getProfiledApps();
        for (String pkg : appPackages) {
            String presetName = apm.getPresetForApp(pkg);
            LinearLayout row = buildAppProfileRow(pkg, presetName, apm, tab);
            tab.addView(row);
        }

        Button addBtn = styledButton("➕  Add App Profile");
        addBtn.setOnClickListener(v -> {
            EditText et = new EditText(this);
            et.setHint("Package name (e.g. com.youtube.android)");
            new AlertDialog.Builder(this)
                    .setTitle("Add App Profile")
                    .setMessage("Enter the app's package name:")
                    .setView(et)
                    .setPositiveButton("Next", (d, w) -> {
                        String pkg = et.getText().toString().trim();
                        if (!pkg.isEmpty()) showPresetPickerForApp(pkg, apm, tab);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        tab.addView(addBtn, buttonLp());

        return tab;
    }

    private LinearLayout buildAppProfileRow(String pkg, String preset,
                                             AppProfileManager apm, LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dpToPx(8), 0, dpToPx(8));
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView pkgTv = new TextView(this);
        pkgTv.setText(pkg + "\n→ " + preset);
        pkgTv.setTextColor(0xFFCCCCCC);
        pkgTv.setTextSize(13);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        pkgTv.setLayoutParams(lp);
        row.addView(pkgTv);

        Button del = new Button(this);
        del.setText("✕");
        del.setTextColor(0xFFFF5555);
        del.setBackgroundColor(0x22FF5555);
        del.setOnClickListener(v -> {
            apm.removeProfile(pkg);
            parent.removeView(row);
        });
        row.addView(del);
        return row;
    }

    private void showPresetPickerForApp(String pkg, AppProfileManager apm, LinearLayout tab) {
        List<String> names = presetManager.getBuiltInPresetNames();
        names.addAll(presetManager.getCustomPresetNames());
        CharSequence[] items = names.toArray(new CharSequence[0]);
        new AlertDialog.Builder(this)
                .setTitle("Choose preset for\n" + pkg)
                .setItems(items, (d, which) -> {
                    String preset = names.get(which);
                    apm.saveProfile(pkg, preset);
                    refreshTab(3);
                    Toast.makeText(this, "Profile set for " + pkg, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    // ══════════════════════════════════════════════════════════════
    // TAB 5 — SETTINGS
    // ══════════════════════════════════════════════════════════════
    private LinearLayout buildSettingsTab() {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(24));

        addSectionLabel(tab, "Permissions");

        Button overlayBtn = styledButton("🪟  Overlay Permission (Required)");
        overlayBtn.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        tab.addView(overlayBtn, buttonLp());

        Button batteryBtn = styledButton("🔋  Battery Optimization (Disable for reliability)");
        batteryBtn.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        });
        tab.addView(batteryBtn, buttonLp());

        Button autoStartBtn = styledButton("🚀  Autostart Settings (Device-specific)");
        autoStartBtn.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        });
        tab.addView(autoStartBtn, buttonLp());

        addSectionLabel(tab, "Data");

        Button resetBtn = styledButton("🔄  Reset All Settings");
        resetBtn.setBackgroundColor(0x44FF4444);
        resetBtn.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Reset All Settings?")
                    .setMessage("This will clear all your presets, profiles, and settings.")
                    .setPositiveButton("Reset", (d, w) -> {
                        prefs.edit().clear().apply();
                        stopShader();
                        Toast.makeText(this, "All settings cleared.", Toast.LENGTH_SHORT).show();
                        refreshTab(4);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        tab.addView(resetBtn, buttonLp());

        addSectionLabel(tab, "About");
        TextView about = new TextView(this);
        about.setText("Kozuo Shader v2.0\nBuilt for smooth, non-blocking visual overlay.\n" +
                "All touches pass through — your phone never freezes.\n\n" +
                "Engine: Android Canvas + WindowManager\n" +
                "Rendering: RadialGradient, BitmapShader, ColorMatrix\n" +
                "Effects: Vignette, Grain, Tint, Haze, Bars, Contrast, Saturation, Temperature");
        about.setTextColor(0xFF888888);
        about.setTextSize(12);
        about.setPadding(0, dpToPx(8), 0, 0);
        tab.addView(about);

        return tab;
    }

    // ══════════════════════════════════════════════════════════════
    // HELPERS
    // ══════════════════════════════════════════════════════════════
    private void showTab(int index) {
        tabControls.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        tabPresets.setVisibility(index  == 1 ? View.VISIBLE : View.GONE);
        tabSchedule.setVisibility(index == 2 ? View.VISIBLE : View.GONE);
        tabPerApp.setVisibility(index   == 3 ? View.VISIBLE : View.GONE);
        tabSettings.setVisibility(index == 4 ? View.VISIBLE : View.GONE);
    }

    private void refreshTab(int index) {
        // Rebuild the specific tab and swap it
        switch (index) {
            case 1: rebuildChild(tabPresets,  buildPresetsTab()); break;
            case 3: rebuildChild(tabPerApp,   buildPerAppTab());  break;
            case 4: rebuildChild(tabSettings, buildSettingsTab());break;
        }
    }

    private void rebuildChild(LinearLayout target, LinearLayout newContent) {
        target.removeAllViews();
        for (int i = 0; i < newContent.getChildCount(); i++) {
            View child = newContent.getChildAt(i);
            target.addView(child);
        }
    }

    private void addSectionLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text.toUpperCase());
        tv.setTextColor(0xFF7C4DFF);
        tv.setTextSize(11);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dpToPx(16), 0, dpToPx(6));
        parent.addView(tv);

        View line = new View(this);
        line.setBackgroundColor(0xFF2A2A2A);
        line.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
        parent.addView(line);
    }

    private void addToggle(LinearLayout parent, String label, String key, boolean def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dpToPx(10), 0, dpToPx(10));
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(0xFFCCCCCC);
        tv.setTextSize(14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tv.setLayoutParams(lp);
        row.addView(tv);

        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, def));
        sw.setOnCheckedChangeListener((btn, checked) ->
                prefs.edit().putBoolean(key, checked).apply());
        row.addView(sw);
        parent.addView(row);
    }

    private void addSeekBar(LinearLayout parent, String label, String key,
                             int min, int max, int def, float scale, boolean isFloat) {
        TextView tv = new TextView(this);
        int cur = prefs.getInt(key, def);
        tv.setText(label + ": " + cur);
        tv.setTextColor(0xFFCCCCCC);
        tv.setTextSize(13);
        tv.setPadding(0, dpToPx(8), 0, dpToPx(2));
        parent.addView(tv);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(cur - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                int v = p + min;
                prefs.edit().putInt(key, v).apply();
                tv.setText(label + ": " + v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        parent.addView(sb);
    }

    private void addSeekBarFloat(LinearLayout parent, String label, String key,
                                  float min, float max, float def) {
        int steps = 200;
        float cur = prefs.getFloat(key, def);
        int progress = Math.round((cur - min) / (max - min) * steps);

        TextView tv = new TextView(this);
        tv.setText(label + ": " + String.format(Locale.US, "%.2f", cur));
        tv.setTextColor(0xFFCCCCCC);
        tv.setTextSize(13);
        tv.setPadding(0, dpToPx(8), 0, dpToPx(2));
        parent.addView(tv);

        SeekBar sb = new SeekBar(this);
        sb.setMax(steps);
        sb.setProgress(progress);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                float v = min + (p / (float) steps) * (max - min);
                prefs.edit().putFloat(key, v).apply();
                tv.setText(label + ": " + String.format(Locale.US, "%.2f", v));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        parent.addView(sb);
    }

    private void addPresetCard(LinearLayout parent, String name, String desc, boolean custom) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(0xFF1E1E1E);
        card.setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dpToPx(8), 0, 0);
        card.setLayoutParams(lp);

        TextView nameTv = new TextView(this);
        nameTv.setText(name);
        nameTv.setTextColor(0xFFFFFFFF);
        nameTv.setTextSize(15);
        nameTv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        card.addView(nameTv);

        TextView descTv = new TextView(this);
        descTv.setText(desc);
        descTv.setTextColor(0xFF888888);
        descTv.setTextSize(12);
        card.addView(descTv);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, dpToPx(8), 0, 0);

        Button applyBtn = styledButtonSmall("Apply");
        applyBtn.setOnClickListener(v -> {
            presetManager.applyPreset(name);
            Toast.makeText(this, "Applied: " + name, Toast.LENGTH_SHORT).show();
        });
        btnRow.addView(applyBtn);

        if (custom) {
            Button delBtn = styledButtonSmall("Delete");
            delBtn.setBackgroundColor(0x44FF4444);
            delBtn.setTextColor(0xFFFF6666);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dlp.setMargins(dpToPx(8), 0, 0, 0);
            delBtn.setLayoutParams(dlp);
            delBtn.setOnClickListener(v -> {
                presetManager.deleteCustomPreset(name);
                parent.removeView(card);
            });
            btnRow.addView(delBtn);
        }

        card.addView(btnRow);
        parent.addView(card);
    }

    // ── Export / Import ───────────────────────────────────────────────────────
    private void exportSettings() {
        try {
            String json = presetManager.exportCurrentSettingsJson();
            File dir  = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File file = new File(dir, "kozuo_shader_export.json");
            FileWriter fw = new FileWriter(file);
            fw.write(json);
            fw.close();
            Toast.makeText(this, "Exported to Downloads/kozuo_shader_export.json", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void importSettings() {
        try {
            File dir  = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File file = new File(dir, "kozuo_shader_export.json");
            if (!file.exists()) {
                Toast.makeText(this, "No export file found in Downloads.", Toast.LENGTH_LONG).show();
                return;
            }
            byte[] bytes = Files.readAllBytes(file.toPath());
            String json  = new String(bytes);
            boolean ok   = presetManager.importFromJson(json);
            Toast.makeText(this, ok ? "Imported successfully!" : "Import failed.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ── Shader start/stop ────────────────────────────────────────────────────
    private void startShader() {
        if (!Settings.canDrawOverlays(this)) {
            checkOverlayPermission();
            return;
        }
        Intent i = new Intent(this, OverlayService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(i);
        } else {
            startService(i);
        }
    }

    private void stopShader() {
        stopService(new Intent(this, OverlayService.class));
        prefs.edit().putBoolean(Constants.KEY_SHADER_ON, false).apply();
    }

    private void checkOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Overlay Permission Required")
                    .setMessage("Kozuo Shader needs 'Display over other apps' permission to show the shader overlay.")
                    .setPositiveButton("Grant", (d, w) -> {
                        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName())));
                    })
                    .setNegativeButton("Later", null)
                    .show();
        }
    }

    // ── Styled UI helpers ─────────────────────────────────────────────────────
    private Button styledButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(0xFFFFFFFF);
        b.setBackgroundColor(0xFF7C4DFF);
        b.setAllCaps(false);
        b.setTextSize(14);
        return b;
    }

    private Button styledButtonSmall(String text) {
        Button b = styledButton(text);
        b.setTextSize(12);
        b.setBackgroundColor(0xFF333333);
        return b;
    }

    private LinearLayout.LayoutParams buttonLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dpToPx(8), 0, 0);
        return lp;
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
