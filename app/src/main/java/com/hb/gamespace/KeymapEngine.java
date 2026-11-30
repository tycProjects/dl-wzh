package com.hb.gamespace;

import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs the actions of a trigger area. Touch areas call begin() when touched and end() when released;
 * volume-button areas call them from key events (received by the accessibility service).
 */
public final class KeymapEngine {

    /** Game package of the running session; the keymap only works while this game is in front. */
    public static volatile String activePkg;
    public static volatile boolean editing;

    private static List<KeymapStore.Area> cache;
    private static String cachePkg;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, Runnable> CRAZY = new HashMap<String, Runnable>();

    private KeymapEngine() {
    }

    public static synchronized void invalidate() {
        cachePkg = null;
        cache = null;
    }

    private static synchronized List<KeymapStore.Area> areas(MacroAccessibilityService svc, String pkg) {
        if (cache == null || cachePkg == null || !cachePkg.equals(pkg)) {
            cache = KeymapStore.load(svc, pkg);
            cachePkg = pkg;
        }
        return cache;
    }

    public static void stopAll() {
        for (Runnable r : CRAZY.values()) MAIN.removeCallbacks(r);
        CRAZY.clear();
    }

    /** Volume-button triggers. Returns true when the key was used (so the volume does not change). */
    static boolean handle(MacroAccessibilityService svc, KeyEvent e) {
        String pkg = activePkg;
        if (pkg == null) return false;
        int code = e.getKeyCode();
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false;
        boolean front = pkg.equals(svc.getForegroundPkg()) || pkg.equals(OverlayService.fgPkgStatic);
        if (!front || editing || !KeymapStore.enabled(svc) || svc.isReplaying()) return false;

        boolean used = false;
        List<KeymapStore.Area> list = areas(svc, pkg);
        for (int i = 0; i < list.size(); i++) {
            KeymapStore.Area a = list.get(i);
            if (a.mode == KeymapStore.M_TOUCH || a.actions.isEmpty()) continue;
            int want = a.volKey == 0 ? KeyEvent.KEYCODE_VOLUME_UP : KeyEvent.KEYCODE_VOLUME_DOWN;
            if (want != code) continue;
            used = true;
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) begin(svc, a, false);
            else if (e.getAction() == KeyEvent.ACTION_UP) end(svc, a, false);
        }
        return used;
    }

    public static void begin(MacroAccessibilityService svc, KeymapStore.Area a, boolean fromTouch) {
        for (int i = 0; i < a.actions.size(); i++) beginAction(svc, a.actions.get(i), fromTouch);
    }

    public static void end(MacroAccessibilityService svc, KeymapStore.Area a, boolean fromTouch) {
        for (int i = 0; i < a.actions.size(); i++) endAction(svc, a.actions.get(i), fromTouch);
    }

    private static void beginAction(final MacroAccessibilityService svc, final KeymapStore.Action x, boolean fromTouch) {
        switch (x.type) {
            case KeymapStore.T_PRESS:
                svc.touchDown(x.id, x.x, x.y);
                // Android cancels the finger on the screen when it injects a touch, so a screen trigger
                // cannot know when you let go: hold for a short fixed time instead.
                if (fromTouch) {
                    MAIN.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            svc.touchUp(x.id);
                        }
                    }, 450L);
                }
                break;
            case KeymapStore.T_TAP:
                svc.touchTap(x.x, x.y);
                break;
            case KeymapStore.T_TWICE:
                svc.touchTap(x.x, x.y);
                MAIN.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        svc.touchTap(x.x, x.y);
                    }
                }, 130L);
                break;
            case KeymapStore.T_CRAZY:
                startCrazy(svc, x, fromTouch);
                break;
            default:
                break;   // Release Tap fires in endAction
        }
    }

    private static void endAction(MacroAccessibilityService svc, KeymapStore.Action x, boolean fromTouch) {
        switch (x.type) {
            case KeymapStore.T_PRESS:
                if (!fromTouch) svc.touchUp(x.id);
                break;
            case KeymapStore.T_CRAZY:
                if (!fromTouch) {
                    Runnable r = CRAZY.remove(x.id);
                    if (r != null) MAIN.removeCallbacks(r);
                }
                break;
            case KeymapStore.T_RELEASE:
                svc.touchTap(x.x, x.y);
                break;
            default:
                break;
        }
    }

    /** Rapid taps, at most about 9 per second. From a volume key: while held. From the screen: a short burst. */
    private static void startCrazy(final MacroAccessibilityService svc, final KeymapStore.Action x, final boolean burst) {
        Runnable old = CRAZY.remove(x.id);
        if (old != null) MAIN.removeCallbacks(old);
        Runnable r = new Runnable() {
            private int count = 0;

            @Override
            public void run() {
                svc.touchTap(x.x, x.y);
                count++;
                if (burst && count >= 8) {
                    CRAZY.remove(x.id);
                    return;
                }
                MAIN.postDelayed(this, 110L);
            }
        };
        CRAZY.put(x.id, r);
        MAIN.post(r);
    }
}
