package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Archive legends are sealed until the reader has opened a real story from the same place. A story
 * read for "California" wakes every legend whose place mentions California, and so on.
 */
final class Unlocks {
    private Unlocks() {}

    static void add(Context context, String uid, String place) {
        if (place == null || place.trim().isEmpty()) return;
        SharedPreferences prefs = prefs(context, uid);
        Set<String> places = new HashSet<>(prefs.getStringSet("places", new HashSet<>()));
        if (places.add(place.trim().toLowerCase(Locale.ROOT))) prefs.edit().putStringSet("places", places).apply();
    }

    static boolean has(Context context, String uid, Lore lore) {
        String where = lore.place.toLowerCase(Locale.ROOT);
        for (String place : prefs(context, uid).getStringSet("places", new HashSet<>())) {
            if (where.contains(place)) return true;
        }
        return false;
    }

    static int count(Context context, String uid, Iterable<Lore> all) {
        int count = 0;
        for (Lore lore : all) if (has(context, uid, lore)) count++;
        return count;
    }

    private static SharedPreferences prefs(Context context, String uid) {
        return context.getApplicationContext().getSharedPreferences("unlocks_" + uid, Context.MODE_PRIVATE);
    }
}
