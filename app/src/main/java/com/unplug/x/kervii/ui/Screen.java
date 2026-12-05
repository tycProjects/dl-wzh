package com.unplug.x.kervii.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * One tab. build() fills the column; tick() runs every second: if sig() changed the screen is rebuilt,
 * otherwise only update() refreshes live values (countdowns, rings) so scroll position and dialogs stay intact.
 */
public abstract class Screen {
    protected final Context c;
    protected final ScrollView root;
    protected final LinearLayout col;
    private String lastSig = "";

    protected Screen(Context ctx) {
        c = ctx;
        root = new ScrollView(c);
        root.setFillViewport(false);
        root.setVerticalScrollBarEnabled(false);
        col = UI.vbox(c);
        col.setPadding(UI.dp(c, 16), UI.dp(c, 12), UI.dp(c, 16), UI.dp(c, 24));
        root.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public View view() { return root; }

    protected abstract void build();

    protected String sig() { return ""; }

    protected void update() { }

    public final void rebuild() {
        final int sy = root.getScrollY();
        col.removeAllViews();
        build();
        lastSig = sig();
        root.post(new Runnable() { @Override public void run() { root.scrollTo(0, sy); } });
    }

    public void onShow() { rebuild(); }

    public void tick() {
        if (!sig().equals(lastSig)) rebuild();
        else update();
    }
}
