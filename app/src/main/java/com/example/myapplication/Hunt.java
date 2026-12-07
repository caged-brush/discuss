package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * Treasure hunts on top of the Pirate Age routes. A route from mark A to mark B means "B is found by
 * way of A": a mark with an incoming route stays sealed until the reader has opened a mark that
 * leads to it. Marks nothing leads to are open starting points, and a chest at the end is the prize.
 */
final class Hunt {
    static final int CLUE_LIMIT = 200;

    private Hunt() {}

    static boolean isChest(String emoji) {
        return "@chest".equals(emoji) || "💰".equals(emoji);
    }

    static Set<String> found(Context context, String uid) {
        return new HashSet<>(prefs(context, uid).getStringSet("found", new HashSet<>()));
    }

    static void add(Context context, String uid, String icon) {
        Set<String> all = found(context, uid);
        if (all.add(icon)) prefs(context, uid).edit().putStringSet("found", all).apply();
    }

    /** True when the reader may read this mark: an author, a starting point, or one reached by route. */
    static boolean open(Context context, String uid, boolean own, Set<String> leadsHere) {
        if (own || leadsHere.isEmpty()) return true;
        Set<String> found = found(context, uid);
        for (String from : leadsHere) if (found.contains(from)) return true;
        return false;
    }

    private static SharedPreferences prefs(Context context, String uid) {
        return context.getApplicationContext().getSharedPreferences("hunt_" + uid, Context.MODE_PRIVATE);
    }
}
