package com.hb.gamespace;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MacroActivity extends BaseActivity {

    private TextView tvService, tvStatus, tvEmpty;
    private CheckBox cbAck;
    private LinearLayout listBox;
    private List<Macro> macros = new ArrayList<Macro>();

    @Override
    protected int navIndex() {
        return 2;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_macro);
        setupNav();

        tvService = (TextView) findViewById(R.id.tvService);
        tvStatus = (TextView) findViewById(R.id.tvMacroStatus);
        tvEmpty = (TextView) findViewById(R.id.tvEmptyMacro);
        cbAck = (CheckBox) findViewById(R.id.cbAck);
        listBox = (LinearLayout) findViewById(R.id.macroList);

        cbAck.setChecked(Prefs.get(this).getBoolean(Prefs.K_MACRO_ACK, false));
        cbAck.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                Prefs.get(MacroActivity.this).edit().putBoolean(Prefs.K_MACRO_ACK, checked).apply();
            }
        });

        findViewById(R.id.btnEnableAccess).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAccessDialog();
            }
        });

        findViewById(R.id.btnNewMacro).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEditor(null);
            }
        });

        animateIn(findViewById(R.id.mcAccess), findViewById(R.id.mcAck), findViewById(R.id.btnNewMacro));
    }

    @Override
    protected void onResume() {
        super.onResume();
        MacroAccessibilityService.statusListener = new MacroAccessibilityService.StatusListener() {
            @Override
            public void onStatus(String text) {
                tvStatus.setText(text);
            }
        };
        refreshAll();
    }

    @Override
    protected void onPause() {
        MacroAccessibilityService.statusListener = null;
        super.onPause();
    }

    private void refreshAll() {
        boolean enabled = MacroAccessibilityService.isEnabledInSettings(this);
        boolean live = MacroAccessibilityService.instance != null;
        if (!enabled) tvService.setText("Accessibility service: OFF");
        else if (live) tvService.setText("Accessibility service: ON");
        else tvService.setText("Accessibility service: enabled, connecting…");

        macros = MacroStore.load(this);
        listBox.removeAllViews();
        tvEmpty.setVisibility(macros.isEmpty() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < macros.size(); i++) addMacroView(macros.get(i));
    }

    private void addMacroView(final Macro m) {
        View v = getLayoutInflater().inflate(R.layout.item_macro, listBox, false);
        ((TextView) v.findViewById(R.id.mName)).setText(m.name);
        String game = (m.pkg == null) ? "No game selected" : GameStore.label(this, m.pkg);
        ((TextView) v.findViewById(R.id.mInfo)).setText(game + " · " + m.steps.size() + " steps · ×" + m.loops);

        Switch sw = (Switch) v.findViewById(R.id.mSwitch);
        sw.setChecked(m.enabled);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                m.enabled = checked;
                MacroStore.update(MacroActivity.this, m);
            }
        });

        v.findViewById(R.id.mRecord).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                recordMacro(m);
            }
        });
        v.findViewById(R.id.mRun).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                runMacro(m);
            }
        });
        v.findViewById(R.id.mEdit).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                showEditor(m);
            }
        });
        v.findViewById(R.id.mDelete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                new AlertDialog.Builder(MacroActivity.this)
                        .setTitle("Delete \"" + m.name + "\"?")
                        .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                macros.remove(m);
                                MacroStore.save(MacroActivity.this, macros);
                                refreshAll();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        Fx.pressAll(v);
        listBox.addView(v);
    }

    // ------------------------------------------------------------ permission explanation

    private void showAccessDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Accessibility permission")
                .setMessage("HB GAME SPACE uses Accessibility ONLY to:\n\n"
                        + "1. Show a translucent overlay so you can place the taps and swipes you want to record.\n"
                        + "2. Replay those taps and swipes.\n\n"
                        + "It cannot read your screen content, passwords or messages.\n\n"
                        + "Macros run only inside the game you choose, stop automatically if you leave it, and "
                        + "a floating STOP button is always shown while one runs.\n\n"
                        + "Do not use macros where a game's rules forbid automation (for example online "
                        + "competitive play). You can switch the service off any time in Accessibility settings.\n\n"
                        + "On the next screen, open “Installed apps” or “Downloaded apps”, choose “HB Game Space "
                        + "Macros” and turn it on.")
                .setPositiveButton("Open Accessibility settings", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------ record / run

    private boolean preflight(Macro m, boolean needSteps) {
        SharedPreferences p = Prefs.get(this);
        if (!p.getBoolean(Prefs.K_MACRO_ACK, false)) {
            toast("Tick the confirmation box first.");
            return false;
        }
        if (m.pkg == null || !GameStore.isInstalled(this, m.pkg)) {
            toast("Pick an installed target game in Edit.");
            return false;
        }
        if (needSteps && m.steps.isEmpty()) {
            toast("Nothing recorded yet. Tap Rec first.");
            return false;
        }
        if (MacroAccessibilityService.instance == null) {
            showAccessDialog();
            return false;
        }
        return true;
    }

    private void recordMacro(final Macro m) {
        if (!preflight(m, false)) return;
        new AlertDialog.Builder(this)
                .setTitle("Record \"" + m.name + "\"")
                .setMessage("The game will open. After about 3 seconds a purple recording overlay appears.\n\n"
                        + "Tap or swipe where the macro should act; numbered markers show each step. "
                        + "Your taps are not sent to the game while recording.\n\n"
                        + "Press STOP & SAVE when finished. Existing steps will be replaced.")
                .setPositiveButton("Start", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        MacroAccessibilityService s = MacroAccessibilityService.instance;
                        if (s == null) {
                            toast("Accessibility service is not connected.");
                            return;
                        }
                        if (!s.startRecording(m.id, 3000L)) {
                            toast("A macro is already running or recording.");
                            return;
                        }
                        if (!GameStore.launch(MacroActivity.this, m.pkg)) toast("Could not open the game.");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void runMacro(Macro m) {
        if (!m.enabled) {
            toast("This macro is switched off.");
            return;
        }
        if (!preflight(m, true)) return;
        MacroAccessibilityService s = MacroAccessibilityService.instance;
        if (s == null) return;
        if (!s.play(m)) {
            toast("A macro is already running or recording.");
            return;
        }
        if (!GameStore.launch(this, m.pkg)) {
            s.stopReplay("Could not open the game.");
            return;
        }
        toast("Starts in " + m.startDelaySec + "s. Use the floating STOP button any time.");
    }

    // ------------------------------------------------------------ create / edit dialog

    private int parse(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private void showEditor(final Macro existing) {
        final List<String> games = GameStore.getGames(this);
        if (games.isEmpty()) {
            toast("Add a game in My Games first.");
            return;
        }
        View v = getLayoutInflater().inflate(R.layout.dialog_macro, null);
        final EditText eName = (EditText) v.findViewById(R.id.eName);
        final EditText eLoops = (EditText) v.findViewById(R.id.eLoops);
        final EditText eGap = (EditText) v.findViewById(R.id.eGap);
        final EditText eStart = (EditText) v.findViewById(R.id.eStart);
        final Spinner sp = (Spinner) v.findViewById(R.id.spGame);

        List<String> labels = new ArrayList<String>();
        for (int i = 0; i < games.size(); i++) labels.add(GameStore.label(this, games.get(i)));
        sp.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, labels));

        if (existing != null) {
            eName.setText(existing.name);
            eLoops.setText(String.valueOf(existing.loops));
            eGap.setText(String.valueOf(existing.gapMs));
            eStart.setText(String.valueOf(existing.startDelaySec));
            int idx = games.indexOf(existing.pkg);
            if (idx >= 0) sp.setSelection(idx);
        } else {
            eLoops.setText("1");
            eGap.setText("500");
            eStart.setText("5");
        }

        new AlertDialog.Builder(this)
                .setTitle(existing == null ? "New macro profile" : "Macro settings")
                .setView(v)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        Macro m = existing;
                        if (m == null) {
                            m = new Macro();
                            m.id = MacroStore.newId();
                            macros.add(m);
                        }
                        String n = eName.getText().toString().trim();
                        m.name = n.length() == 0 ? "Macro" : n;
                        m.pkg = games.get(sp.getSelectedItemPosition());
                        m.loops = clamp(parse(eLoops.getText().toString(), 1), 1, 9999);
                        m.gapMs = clamp(parse(eGap.getText().toString(), 500), 0, 60000);
                        m.startDelaySec = clamp(parse(eStart.getText().toString(), 5), 1, 60);
                        MacroStore.save(MacroActivity.this, macros);
                        refreshAll();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
