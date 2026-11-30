package com.hb.gamespace;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/**
 * "Manage my macro" screen over the game: list of macros plus RECORD MACRO / SETUP TRIGGER / ? / IMPORT / CLOSE.
 * A trigger is a floating ▶ button you place on the screen; tap it to run or stop the macro.
 */
public class MacroManager {

    private final OverlayService svc;
    private final WindowManager wm;
    private final Context ui;

    private FrameLayout root;
    private LinearLayout list;
    private TextView help;
    private String pkg;
    private String selectedId;

    MacroManager(OverlayService svc) {
        this.svc = svc;
        this.wm = svc.wmgr();
        this.ui = svc.ui();
    }

    public boolean showing() {
        return root != null;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(ui);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    private TextView button(String label, View.OnClickListener l, float weight) {
        TextView b = text(label, 12f, 0xFFFFFFFF, true);
        b.setGravity(Gravity.CENTER);
        b.setBackgroundResource(R.drawable.bg_button_outline);
        b.setPadding(svc.dp(6), svc.dp(12), svc.dp(6), svc.dp(12));
        b.setClickable(true);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight);
        lp.setMargins(svc.dp(3), svc.dp(3), svc.dp(3), svc.dp(3));
        b.setLayoutParams(lp);
        return b;
    }

    public void show(String pkgName) {
        if (root != null) return;
        pkg = pkgName;
        selectedId = null;
        boolean land = svc.screenW() > svc.screenH();
        int panelW = land ? Math.min(svc.screenW() * 55 / 100, svc.dp(560)) : svc.screenW();

        root = new FrameLayout(ui);
        root.setBackgroundColor(0x77000000);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hide();
            }
        });

        LinearLayout panel = new LinearLayout(ui);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundResource(R.drawable.bg_macro_panel);
        panel.setClickable(true);
        root.addView(panel, new FrameLayout.LayoutParams(panelW, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END));

        TextView title = text("Manage my macro", 20f, 0xFFFFFFFF, true);
        title.setGravity(Gravity.CENTER);
        title.setBackgroundColor(0x66000000);
        title.setPadding(svc.dp(12), svc.dp(16), svc.dp(12), svc.dp(16));
        panel.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        Switch consent = new Switch(ui);
        consent.setText("I will only use macros where automation is allowed");
        consent.setTextColor(0xFFFFFFFF);
        consent.setTextSize(12f);
        consent.setPadding(svc.dp(14), svc.dp(10), svc.dp(14), svc.dp(6));
        consent.setChecked(Prefs.get(svc).getBoolean(Prefs.K_MACRO_ACK, false));
        consent.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                Prefs.get(svc).edit().putBoolean(Prefs.K_MACRO_ACK, on).apply();
            }
        });
        panel.addView(consent, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        help = text("RECORD MACRO: the game stays visible; tap the places you want, then press STOP & SAVE.\n"
                + "SETUP TRIGGER: select a macro, then a floating ▶ button appears. Drag it where you like; "
                + "tap it to run or stop the macro.\nIMPORT: paste a macro you copied with ⧉.", 12f, 0xFFE9C8FF, false);
        help.setPadding(svc.dp(14), svc.dp(4), svc.dp(14), svc.dp(8));
        help.setVisibility(View.GONE);
        panel.addView(help);

        ScrollView sv = new ScrollView(ui);
        list = new LinearLayout(ui);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(svc.dp(10), svc.dp(6), svc.dp(10), svc.dp(6));
        sv.addView(list);
        panel.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        View.OnClickListener rec = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                record();
            }
        };
        View.OnClickListener trig = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setupTrigger();
            }
        };
        View.OnClickListener q = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                help.setVisibility(help.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        };
        View.OnClickListener imp = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                importMacro();
            }
        };
        View.OnClickListener cls = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hide();
            }
        };

        if (land) {
            LinearLayout r = new LinearLayout(ui);
            r.setPadding(svc.dp(6), svc.dp(6), svc.dp(6), svc.dp(10));
            r.addView(button("RECORD MACRO", rec, 2f));
            r.addView(button("SETUP TRIGGER", trig, 2f));
            r.addView(button("?", q, 0.6f));
            r.addView(button("IMPORT", imp, 1.4f));
            r.addView(button("CLOSE", cls, 1.4f));
            panel.addView(r);
        } else {
            LinearLayout r1 = new LinearLayout(ui);
            r1.setPadding(svc.dp(6), svc.dp(4), svc.dp(6), 0);
            r1.addView(button("RECORD MACRO", rec, 1f));
            r1.addView(button("SETUP TRIGGER", trig, 1f));
            LinearLayout r2 = new LinearLayout(ui);
            r2.setPadding(svc.dp(6), 0, svc.dp(6), svc.dp(12));
            r2.addView(button("?", q, 0.5f));
            r2.addView(button("IMPORT", imp, 1f));
            r2.addView(button("CLOSE", cls, 1f));
            panel.addView(r1);
            panel.addView(r2);
        }

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        try {
            wm.addView(root, lp);
        } catch (Exception e) {
            root = null;
            svc.toast("Could not open the macro screen.");
            return;
        }
        refresh();
        panel.setTranslationX(panelW);
        panel.animate().translationX(0f).setDuration(280L)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
    }

    public void hide() {
        if (root == null) return;
        try {
            wm.removeView(root);
        } catch (Exception ignored) {
            // already removed
        }
        root = null;
    }

    // ------------------------------------------------------------------ list

    private void refresh() {
        if (root == null || list == null) return;
        list.removeAllViews();
        List<Macro> all = MacroStore.load(svc);
        int shown = 0;
        for (int i = 0; i < all.size(); i++) {
            final Macro m = all.get(i);
            if (pkg == null || !pkg.equals(m.pkg)) continue;
            shown++;
            list.addView(itemFor(m));
        }
        if (shown == 0) {
            TextView t = text("No macros for this game yet.\nTap RECORD MACRO to make one.", 14f, 0xFFC9BCE6, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, svc.dp(40), 0, 0);
            list.addView(t);
        }
    }

    private View itemFor(final Macro m) {
        LinearLayout row = new LinearLayout(ui);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(svc.dp(12), svc.dp(10), svc.dp(8), svc.dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(svc.dp(12));
        g.setColor(m.id.equals(selectedId) ? 0x66B14CFF : 0x26FFFFFF);
        row.setBackground(g);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = svc.dp(8);
        row.setLayoutParams(rp);
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedId = m.id;
                refresh();
            }
        });

        LinearLayout info = new LinearLayout(ui);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(text(m.name, 15f, 0xFFFFFFFF, true));
        info.addView(text(m.steps.size() + " steps · ×" + m.loops + (m.triggerEnabled ? " · trigger ON" : ""),
                11f, 0xFFC9BCE6, false));
        row.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(action("▶", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hide();
                svc.runMacroNow(m);
            }
        }));
        row.addView(action("⧉", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ClipHelper.copy(svc, "HB macro", m.toJson().toString());
                    svc.toast("Macro copied. Paste it anywhere to share.");
                } catch (JSONException e) {
                    svc.toast("Could not copy this macro.");
                }
            }
        }));
        row.addView(action("✕", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<Macro> all = MacroStore.load(svc);
                for (int i = 0; i < all.size(); i++) {
                    if (all.get(i).id.equals(m.id)) {
                        all.remove(i);
                        break;
                    }
                }
                MacroStore.save(svc, all);
                svc.refreshTriggers();
                refresh();
            }
        }));
        return row;
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView t = text(label, 18f, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(svc.dp(44), svc.dp(44)));
        return t;
    }

    // ------------------------------------------------------------------ buttons

    private void record() {
        if (pkg == null) {
            svc.toast("Start a game from HB GAME SPACE first.");
            return;
        }
        SharedPreferences p = Prefs.get(svc);
        if (!p.getBoolean(Prefs.K_MACRO_ACK, false)) {
            svc.toast("Turn on the confirmation switch first.");
            return;
        }
        MacroAccessibilityService s = MacroAccessibilityService.instance;
        if (s == null) {
            svc.toast("Turn on the accessibility service first (Settings > Permissions management).");
            return;
        }
        List<Macro> all = MacroStore.load(svc);
        int n = 0;
        for (int i = 0; i < all.size(); i++) {
            if (pkg.equals(all.get(i).pkg)) n++;
        }
        Macro m = new Macro();
        m.id = MacroStore.newId();
        m.pkg = pkg;
        m.name = "Macro " + (n + 1);
        all.add(m);
        MacroStore.save(svc, all);
        hide();
        if (!s.startRecording(m.id, 400L)) svc.toast("A macro is already running or recording.");
        else svc.toast("Recording: tap on the game, then press STOP & SAVE.");
    }

    private void setupTrigger() {
        Macro m = selectedId == null ? null : MacroStore.find(svc, selectedId);
        if (m == null) {
            svc.toast("Tap a macro in the list first.");
            return;
        }
        if (m.steps.isEmpty()) {
            svc.toast("Record this macro first.");
            return;
        }
        m.triggerEnabled = !m.triggerEnabled;
        if (m.triggerEnabled && m.triggerX < 0) {
            m.triggerX = svc.screenW() - svc.dp(50);
            m.triggerY = svc.screenH() / 2f;
        }
        MacroStore.update(svc, m);
        svc.refreshTriggers();
        svc.toast(m.triggerEnabled ? "Trigger added. Drag the ▶ button; tap it to run or stop."
                : "Trigger removed.");
        refresh();
    }

    private void importMacro() {
        if (root == null) return;
        ClipHelper.readText(svc, root, new ClipHelper.Callback() {
            @Override
            public void onText(String text) {
                if (root == null) return;
                if (text == null || text.trim().length() == 0) {
                    svc.toast("Clipboard is empty. Copy a macro first.");
                    return;
                }
                try {
                    Macro imp = Macro.fromJson(new JSONObject(text.trim()));
                    imp.id = MacroStore.newId();
                    imp.pkg = pkg;
                    imp.triggerEnabled = false;
                    MacroStore.update(svc, imp);
                    svc.toast("Imported \"" + imp.name + "\"");
                    refresh();
                } catch (JSONException e) {
                    svc.toast("That is not a macro.");
                }
            }
        });
    }
}
