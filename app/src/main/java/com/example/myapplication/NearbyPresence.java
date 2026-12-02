package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ServerValue;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Opt-in listing of the user under their town (never coordinates) so people in the same town can
 * find and add them. Entries live at nearby/&lt;town&gt;/&lt;uid&gt;.
 */
final class NearbyPresence {
    private NearbyPresence() {}

    /** A database-safe town key such as "kamloops, british columbia, canada", or null without a place. */
    static String townKey(Place place) {
        if (place == null) return null;
        String label = place.fullLabel().toLowerCase(Locale.ROOT).replaceAll("[.$#\\[\\]/]", "_").trim();
        return label.isEmpty() ? null : label;
    }

    static boolean enabled(Context context, String uid) {
        return prefs(context, uid).getBoolean("enabled", false);
    }

    static void setEnabled(Context context, String uid, boolean enabled) {
        prefs(context, uid).edit().putBoolean("enabled", enabled).apply();
    }

    /** Lists the user under the town, and removes the listing for the town they were in before. */
    static void publish(Context context, String uid, String name, Place place) {
        String key = townKey(place);
        if (key == null) return;
        String previous = prefs(context, uid).getString("town", null);
        if (previous != null && !previous.equals(key)) town(previous).child(uid).removeValue();
        Map<String, Object> entry = new HashMap<>();
        entry.put("name", name == null || name.trim().isEmpty() ? "User" : name.trim());
        entry.put("updatedAt", ServerValue.TIMESTAMP);
        town(key).child(uid).setValue(entry);
        prefs(context, uid).edit().putString("town", key).apply();
    }

    /** Removes the user's listing. */
    static void hide(Context context, String uid) {
        String previous = prefs(context, uid).getString("town", null);
        if (previous != null) town(previous).child(uid).removeValue();
        prefs(context, uid).edit().remove("town").apply();
    }

    static DatabaseReference town(String key) {
        return CloudGroups.root().child("nearby").child(key);
    }

    private static SharedPreferences prefs(Context context, String uid) {
        return context.getSharedPreferences("nearby_" + uid, Context.MODE_PRIVATE);
    }
}
