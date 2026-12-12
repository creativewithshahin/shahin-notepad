package com.shahin.notepad;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String SEEDED = "seeded_v2";

    private Prefs() {}

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences("shahin_notepad", Context.MODE_PRIVATE);
    }

    public static boolean seeded(Context c) { return get(c).getBoolean(SEEDED, false); }
    public static void setSeeded(Context c) { get(c).edit().putBoolean(SEEDED, true).apply(); }
}
