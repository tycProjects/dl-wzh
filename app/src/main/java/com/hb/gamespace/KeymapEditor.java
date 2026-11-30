package com.hb.gamespace;

import android.content.Context;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keymap editor drawn over the game. Toolbar: Exit / Add component / Save / Share / Import.
 * Components: Trigger Areas (big circle, resize with the 4 blue dots) and touch points that belong to an area.
 * Gear = configure, red X = delete, drag = move (orange guide lines show the position).
 */
public class KeymapEditor implements CompView.Host {

    private static final String TYPE_HELP =
            "Press: holds the touch (volume button: while the button is held; screen trigger: about half a second).\n"
                    + "Tap: one tap.\n"
                    + "Crazy Tap: rapid taps (volume button: while held; screen trigger: a short burst).\n"
                    + "Twice Tap: two quick taps.\n"
                    + "Release Tap: one tap when you let go.";

    private final OverlayService svc;
    private final WindowManager wm;
    private final Context ui;

    private FrameLayout root;
    private String pkg;
    private final List<KeymapStore.Area> areas = new ArrayList<KeymapStore.Area>();
    private final Map<Object, CompView> views = new HashMap<Object, CompView>();
    private final Map<KeymapStore.Action, KeymapStore.Area> owner = new HashMap<KeymapStore.Action, KeymapStore.Area>();
    private GuideView guide;
    private KeymapStore.Area activeArea;
    private boolean dirty;
    private boolean exitArmed;
    private LinearLayout addMenu;

    KeymapEditor(OverlayService svc) {
        this.svc = svc;
        this.wm = svc.wmgr();
        this.ui = svc.ui();
    }

    public boolean showing() {
        return root != null;
    }

    // ------------------------------------------------------------------ open / close

    public void show(String pkgName) {
        if (root != null) return;
        pkg = pkgName;
        areas.clear();
        areas.addAll(KeymapStore.load(svc, pkg));
        views.clear();
        owner.clear();
        activeArea = areas.isEmpty() ? null : areas.get(0);
        dirty = false;
        exitArmed = false;
        KeymapEngine.editing = true;
        svc.refreshMarkers();   // removes the live touch areas while editing

        root = new FrameLayout(ui);
        root.setBackgroundColor(0x44000000);
        guide = new GuideView(ui);
        root.addView(guide, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        for (int i = 0; i < areas.size(); i++) {
            addAreaView(areas.get(i));
            for (int j = 0; j < areas.get(i).actions.size(); j++) addActionView(areas.get(i), areas.get(i).actions.get(j));
        }
        buildToolbar();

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
            KeymapEngine.editing = false;
            svc.toast("Could not open the keymap editor.");
            return;
        }
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(250L).start();
        svc.toast("Add a Trigger Area, drag it, then tap the gear to add the touches it should trigger.");
    }

    public void hide() {
        if (root == null) return;
        svc.sheet().hide();
        try {
            wm.removeView(root);
        } catch (Exception ignored) {
            // already removed
        }
        root = null;
        views.clear();
        owner.clear();
        KeymapEngine.editing = false;
        svc.refreshMarkers();
    }

    // ------------------------------------------------------------------ toolbar

    private TextView chip(String text, View.OnClickListener l) {
        TextView t = new TextView(ui);
        t.setText(text);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(14f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(svc.dp(16), svc.dp(11), svc.dp(16), svc.dp(11));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(ui);
        r.setGravity(Gravity.CENTER);
        return r;
    }

    private void buildToolbar() {
        LinearLayout bar = new LinearLayout(ui);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundResource(R.drawable.bg_toolbar);

        LinearLayout r1 = row();
        r1.addView(chip("Exit", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onExit();
            }
        }));
        r1.addView(chip("Add component", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addMenu.setVisibility(addMenu.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        }));
        r1.addView(chip("Save", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                KeymapStore.save(svc, pkg, areas);
                dirty = false;
                exitArmed = false;
                svc.toast("Keymap saved");
            }
        }));
        LinearLayout r2 = row();
        r2.addView(chip("Share", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipHelper.copy(svc, "HB keymap", KeymapStore.export(areas));
                svc.toast("Keymap copied. Paste it anywhere to share (positions fit this screen size).");
            }
        }));
        r2.addView(chip("Import", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                importFromClipboard();
            }
        }));
        addMenu = row();
        addMenu.setVisibility(View.GONE);
        addMenu.addView(chip("Trigger Area", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addMenu.setVisibility(View.GONE);
                KeymapStore.Area a = KeymapStore.newArea(svc.screenW() / 2f, svc.screenH() / 2f, svc.dp(70));
                areas.add(a);
                activeArea = a;
                addAreaView(a);
                dirty = true;
            }
        }));
        addMenu.addView(chip("Touch point", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addMenu.setVisibility(View.GONE);
                if (activeArea == null) {
                    svc.toast("Add a Trigger Area first.");
                    return;
                }
                addActionTo(activeArea);
            }
        }));
        bar.addView(r1);
        bar.addView(r2);
        bar.addView(addMenu);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = svc.dp(28);
        root.addView(bar, lp);
    }

    // ------------------------------------------------------------------ components

    private String actionLabel(KeymapStore.Action k) {
        return KeymapStore.typeName(k.type) + "\n(" + Math.round(k.x) + "," + Math.round(k.y) + ")";
    }

    private void addAreaView(KeymapStore.Area a) {
        CompView v = new CompView(ui, true, a, a.cx, a.cy, a.r, this);
        v.label = a.name;
        views.put(a, v);
        root.addView(v, new FrameLayout.LayoutParams(v.sizePx(), v.sizePx()));
        v.place();
    }

    private void addActionView(KeymapStore.Area a, KeymapStore.Action k) {
        owner.put(k, a);
        CompView v = new CompView(ui, false, k, k.x, k.y, svc.dp(30), this);
        v.label = actionLabel(k);
        views.put(k, v);
        root.addView(v, new FrameLayout.LayoutParams(v.sizePx(), v.sizePx()));
        v.place();
    }

    private KeymapStore.Action addActionTo(KeymapStore.Area a) {
        float x = Math.min(svc.screenW() - svc.dp(40), a.cx + a.r + svc.dp(70));
        float y = a.cy;
        KeymapStore.Action k = KeymapStore.newAction(KeymapStore.T_TAP, x, y);
        a.actions.add(k);
        addActionView(a, k);
        dirty = true;
        return k;
    }

    private void refreshLabels() {
        for (Map.Entry<Object, CompView> e : views.entrySet()) {
            CompView v = e.getValue();
            if (v.model instanceof KeymapStore.Area) v.label = ((KeymapStore.Area) v.model).name;
            else v.label = actionLabel((KeymapStore.Action) v.model);
            v.invalidate();
        }
    }

    // ---- CompView.Host

    @Override
    public void onMoved(CompView v) {
        dirty = true;
        if (v.model instanceof KeymapStore.Area) {
            KeymapStore.Area a = (KeymapStore.Area) v.model;
            a.cx = v.cx;
            a.cy = v.cy;
            activeArea = a;
        } else {
            KeymapStore.Action k = (KeymapStore.Action) v.model;
            k.x = v.cx;
            k.y = v.cy;
            v.label = actionLabel(k);
        }
    }

    @Override
    public void onResized(CompView v) {
        dirty = true;
        if (v.model instanceof KeymapStore.Area) ((KeymapStore.Area) v.model).r = v.r;
    }

    @Override
    public void onGuide(float x, float y, boolean on) {
        if (guide != null) guide.setGuide(x, y, on);
    }

    @Override
    public void onGear(CompView v) {
        if (v.model instanceof KeymapStore.Area) {
            activeArea = (KeymapStore.Area) v.model;
            openAreaConfig(activeArea);
        } else {
            openActionConfig((KeymapStore.Action) v.model, null);
        }
    }

    @Override
    public void onDelete(CompView v) {
        dirty = true;
        if (v.model instanceof KeymapStore.Area) {
            KeymapStore.Area a = (KeymapStore.Area) v.model;
            for (int i = 0; i < a.actions.size(); i++) removeView(a.actions.get(i));
            removeView(a);
            areas.remove(a);
            if (activeArea == a) activeArea = areas.isEmpty() ? null : areas.get(0);
        } else {
            KeymapStore.Action k = (KeymapStore.Action) v.model;
            KeymapStore.Area a = owner.get(k);
            if (a != null) a.actions.remove(k);
            removeView(k);
        }
    }

    private void removeView(Object model) {
        CompView cv = views.remove(model);
        if (cv != null && root != null) root.removeView(cv);
        if (model instanceof KeymapStore.Action) owner.remove(model);
    }

    // ------------------------------------------------------------------ configuration screens

    private void openAreaConfig(final KeymapStore.Area a) {
        svc.sheet().show("Configuration", new Runnable() {
            @Override
            public void run() {
                refreshLabels();
            }
        });
        renderAreaConfig(a);
    }

    private void renderAreaConfig(final KeymapStore.Area a) {
        final OverlaySheet s = svc.sheet();
        s.clear();
        s.addHeading("Introduction");
        s.addInfo("After adding different components to this trigger group component, you can trigger those "
                + "components together simply by only pressing this component.");
        s.addDashed();
        s.addNameRow("Name", a.name, "RENAME", new Runnable() {
            @Override
            public void run() {
                s.promptText("Rename", a.name, new OverlaySheet.TextCb() {
                    @Override
                    public void on(String text) {
                        if (text.length() > 0) {
                            a.name = text;
                            dirty = true;
                            refreshLabels();
                            renderAreaConfig(a);
                        }
                    }
                });
            }
        });
        s.addChoice("Trigger mode", KeymapStore.MODE_NAMES, a.mode, new OverlaySheet.IntCb() {
            @Override
            public void on(int v) {
                a.mode = v;
                dirty = true;
                renderAreaConfig(a);
            }
        }, "Touch: touching the circle triggers the components.\nVolume button: a volume button triggers them "
                + "(the volume does not change).\nTouch+volume: either one.\n\nAndroid cannot let a touch pass through to "
                + "the game and also trigger, so a touched area always blocks the original touch.");
        if (a.mode != KeymapStore.M_TOUCH) {
            s.addChoice("Volume key", new String[]{"Volume up", "Volume down"}, a.volKey, new OverlaySheet.IntCb() {
                @Override
                public void on(int v) {
                    a.volKey = v;
                    dirty = true;
                    renderAreaConfig(a);
                }
            }, null);
        }
        s.addPlusHeader("Components to trigger", new Runnable() {
            @Override
            public void run() {
                addActionTo(a);
                renderAreaConfig(a);
            }
        });
        for (int i = 0; i < a.actions.size(); i++) {
            final KeymapStore.Action k = a.actions.get(i);
            s.addListRow(KeymapStore.typeName(k.type) + "  (" + Math.round(k.x) + "," + Math.round(k.y) + ")",
                    "CONFIGURE", new Runnable() {
                        @Override
                        public void run() {
                            openActionConfig(k, a);
                        }
                    }, "DELETE", new Runnable() {
                        @Override
                        public void run() {
                            a.actions.remove(k);
                            removeView(k);
                            dirty = true;
                            renderAreaConfig(a);
                        }
                    });
        }
    }

    private void openActionConfig(final KeymapStore.Action k, final KeymapStore.Area back) {
        svc.sheet().show("Configuration", new Runnable() {
            @Override
            public void run() {
                refreshLabels();
            }
        });
        renderActionConfig(k, back);
    }

    private void renderActionConfig(final KeymapStore.Action k, final KeymapStore.Area back) {
        final OverlaySheet s = svc.sheet();
        s.clear();
        s.addHeading("Introduction");
        s.addInfo("Simulates screen touching with different types to choose from");
        s.addDashed();
        s.addChoice("Types", KeymapStore.TYPE_NAMES, k.type, new OverlaySheet.IntCb() {
            @Override
            public void on(int v) {
                k.type = v;
                dirty = true;
                refreshLabels();
                renderActionConfig(k, back);
            }
        }, TYPE_HELP);
        if (back != null) {
            s.addListRow("Back to " + back.name, "BACK", new Runnable() {
                @Override
                public void run() {
                    renderAreaConfig(back);
                }
            }, "DELETE", new Runnable() {
                @Override
                public void run() {
                    back.actions.remove(k);
                    removeView(k);
                    dirty = true;
                    renderAreaConfig(back);
                }
            });
        }
    }

    // ------------------------------------------------------------------ toolbar actions

    private void onExit() {
        if (dirty && !exitArmed) {
            exitArmed = true;
            svc.toast("Unsaved changes. Tap Exit again to discard them.");
            return;
        }
        hide();
    }

    private void importFromClipboard() {
        if (root == null) return;
        ClipHelper.readText(svc, root, new ClipHelper.Callback() {
            @Override
            public void onText(String text) {
                if (root == null) return;
                if (text == null || text.trim().length() == 0) {
                    svc.toast("Clipboard is empty. Copy a keymap first.");
                    return;
                }
                try {
                    List<KeymapStore.Area> imp = KeymapStore.importJson(text);
                    for (int i = 0; i < imp.size(); i++) {
                        areas.add(imp.get(i));
                        addAreaView(imp.get(i));
                        for (int j = 0; j < imp.get(i).actions.size(); j++) addActionView(imp.get(i), imp.get(i).actions.get(j));
                    }
                    dirty = true;
                    svc.toast("Imported " + imp.size() + " trigger area(s). Tap Save to keep them.");
                } catch (JSONException e) {
                    svc.toast("That is not a keymap.");
                }
            }
        });
    }
}
