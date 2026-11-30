package com.hb.gamespace;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;

/** A random ID made on first run. The admin can message everyone or just this ID. */
public final class UserId {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private UserId() {
    }

    public static String get(Context c) {
        SharedPreferences p = Prefs.get(c);
        String id = p.getString("user_id", null);
        if (id == null) {
            SecureRandom r = new SecureRandom();
            StringBuilder sb = new StringBuilder("HB-");
            for (int i = 0; i < 6; i++) sb.append(ALPHABET.charAt(r.nextInt(ALPHABET.length())));
            id = sb.toString();
            p.edit().putString("user_id", id).apply();
        }
        return id;
    }

    public static String nickname(Context c) {
        return Prefs.get(c).getString("nickname", "Player");
    }
}
