package com.example.myapplication;

import android.content.Context;

import java.util.Calendar;

/** Legends keep hours: most glow after dark, old news glows by day. The map can also force either. */
final class Night {
    static final int AUTO = 0;
    static final int NIGHT = 1;
    static final int DAY = 2;

    private Night() {}

    static int mode(Context context) {
        return prefs(context).getInt("night_mode", AUTO);
    }

    static void set(Context context, int mode) {
        prefs(context).edit().putInt("night_mode", mode).apply();
    }

    /** Cycles Auto, Night, Day and returns the new mode. */
    static int next(Context context) {
        int next = (mode(context) + 1) % 3;
        prefs(context).edit().putInt("night_mode", next).apply();
        return next;
    }

    static boolean isNight(Context context) {
        int mode = mode(context);
        if (mode == NIGHT) return true;
        if (mode == DAY) return false;
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return hour >= 19 || hour < 6;
    }

    private static android.content.SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences("appearance", Context.MODE_PRIVATE);
    }
}
