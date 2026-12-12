package com.shahin.notepad;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

public final class Prefs {
    public static final String ROLE = "role";
    public static final String ONBOARDED = "onboarded";
    public static final String ACCENT = "accent";
    public static final String SORT = "sort";
    private static final String PIN_HASH = "pin_hash";
    private static final String PIN_SALT = "pin_salt";
    private static final String PIN_ON = "pin_on";
    private static final String SEEDED = "seeded_v1";

    private Prefs() {}

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences("shahin_notepad", Context.MODE_PRIVATE);
    }

    public static boolean seeded(Context c) { return get(c).getBoolean(SEEDED, false); }
    public static void setSeeded(Context c) { get(c).edit().putBoolean(SEEDED, true).apply(); }

    public static boolean pinEnabled(Context c) {
        return get(c).getBoolean(PIN_ON, false) && get(c).getString(PIN_HASH, null) != null;
    }

    public static void setPin(Context c, String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        get(c).edit()
                .putString(PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(PIN_HASH, hash(salt, pin))
                .putBoolean(PIN_ON, true)
                .apply();
    }

    public static void clearPin(Context c) {
        get(c).edit().remove(PIN_HASH).remove(PIN_SALT).putBoolean(PIN_ON, false).apply();
    }

    public static boolean checkPin(Context c, String pin) {
        String stored = get(c).getString(PIN_HASH, null);
        String saltB64 = get(c).getString(PIN_SALT, null);
        if (stored == null || saltB64 == null || pin == null) return false;
        try {
            byte[] salt = Base64.decode(saltB64, Base64.NO_WRAP);
            return MessageDigest.isEqual(
                    stored.getBytes(StandardCharsets.UTF_8),
                    hash(salt, pin).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    private static String hash(byte[] salt, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            byte[] out = md.digest(pin.getBytes(StandardCharsets.UTF_8));
            // Stretch a little so a stolen hash is slower to brute-force.
            for (int i = 0; i < 2000; i++) out = md.digest(out);
            return Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }
}
