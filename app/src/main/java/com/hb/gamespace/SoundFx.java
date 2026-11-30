package com.hb.gamespace;

import android.content.Context;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;

/**
 * Optional sound presets using Android's global equalizer. Many phones ignore global effects,
 * so every call is guarded and reports whether it worked.
 */
public final class SoundFx {

    private static Equalizer eq;
    private static BassBoost boost;

    private SoundFx() {
    }

    public static synchronized boolean apply(Context c, int preset) {
        Prefs.get(c).edit().putInt("sound_preset", preset).apply();
        release();
        if (preset == 0) return true;
        try {
            eq = new Equalizer(0, 0);
            eq.setEnabled(true);
            short bands = eq.getNumberOfBands();
            short[] range = eq.getBandLevelRange();
            int min = range[0];
            int max = range[1];
            for (short b = 0; b < bands; b++) {
                int hz = eq.getCenterFreq(b) / 1000;
                int level = 0;
                if (preset == 1) {
                    level = hz < 250 ? max : (hz < 800 ? max / 2 : 0);
                } else if (preset == 2) {
                    level = hz > 4000 ? max : (hz > 1500 ? max / 2 : 0);
                } else if (preset == 3) {
                    level = (hz >= 1500 && hz <= 6000) ? (max * 3) / 4 : (hz < 200 ? min / 2 : 0);
                }
                eq.setBandLevel(b, (short) Math.max(min, Math.min(max, level)));
            }
            if (preset == 1) {
                boost = new BassBoost(0, 0);
                boost.setStrength((short) 700);
                boost.setEnabled(true);
            }
            return true;
        } catch (Throwable t) {
            release();
            return false;
        }
    }

    public static void applySaved(Context c) {
        int p = Prefs.get(c).getInt("sound_preset", 0);
        if (p != 0) apply(c, p);
    }

    public static synchronized void release() {
        try {
            if (eq != null) eq.release();
        } catch (Throwable ignored) {
            // already released
        }
        try {
            if (boost != null) boost.release();
        } catch (Throwable ignored) {
            // already released
        }
        eq = null;
        boost = null;
    }
}
