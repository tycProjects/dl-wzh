package com.hb.gamespace;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.View;
import android.view.WindowManager;

/** Clipboard helpers for overlay windows (used for sharing / importing keymaps and macros). */
public final class ClipHelper {

    public interface Callback {
        void onText(String text);
    }

    private ClipHelper() {
    }

    public static void copy(Context c, String label, String text) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(label, text));
    }

    /**
     * Android only lets a focused window read the clipboard, so the overlay takes focus for a moment,
     * reads, and goes back to non-focusable.
     */
    public static void readText(final OverlayService svc, final View windowRoot, final Callback cb) {
        final WindowManager wm = svc.wmgr();
        final WindowManager.LayoutParams lp = (WindowManager.LayoutParams) windowRoot.getLayoutParams();
        lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        try {
            wm.updateViewLayout(windowRoot, lp);
        } catch (Exception e) {
            cb.onText(null);
            return;
        }
        svc.hnd().postDelayed(new Runnable() {
            @Override
            public void run() {
                String text = null;
                try {
                    ClipboardManager cm = (ClipboardManager) svc.getSystemService(Context.CLIPBOARD_SERVICE);
                    ClipData cd = cm.getPrimaryClip();
                    if (cd != null && cd.getItemCount() > 0) {
                        CharSequence t = cd.getItemAt(0).coerceToText(svc);
                        if (t != null) text = t.toString();
                    }
                } catch (Exception ignored) {
                    // clipboard blocked
                }
                lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                try {
                    wm.updateViewLayout(windowRoot, lp);
                } catch (Exception ignored) {
                    // window gone
                }
                cb.onText(text);
            }
        }, 300L);
    }
}
