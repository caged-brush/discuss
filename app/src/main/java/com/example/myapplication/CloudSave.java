package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Backs the game's progress up to the user's own node in Firebase, so a new phone can pick up where the old one
 * stopped. The database rules let only the owner read or write {@code gameSaves/<uid>}. Progress is still
 * kept on the device first; this is a copy, restored only onto a fresh install.
 */
final class CloudSave {
    private static final String[] FILES = {"expedition_", "story_", "puzzle_", "hunt_"};
    private static final long MIN_GAP_MS = 20_000;
    private static long lastPush;

    private CloudSave() {}

    private static DatabaseReference node(String uid) {
        return FirebaseDatabase.getInstance().getReference("gameSaves").child(uid);
    }

    /** Every game preference file of this player as one JSON string, each value tagged with its type. */
    static String export(Context context, String uid) {
        try {
            JSONObject all = new JSONObject();
            for (String file : FILES) {
                SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(file + uid, Context.MODE_PRIVATE);
                JSONObject one = new JSONObject();
                for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                    one.put(entry.getKey(), tag(entry.getValue()));
                }
                all.put(file, one);
            }
            return all.toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    private static JSONObject tag(Object value) throws JSONException {
        JSONObject out = new JSONObject();
        if (value instanceof Boolean) out.put("t", "b").put("v", value);
        else if (value instanceof Integer) out.put("t", "i").put("v", value);
        else if (value instanceof Long) out.put("t", "l").put("v", value);
        else if (value instanceof Float) out.put("t", "f").put("v", ((Float) value).doubleValue());
        else if (value instanceof Set) {
            JSONArray array = new JSONArray();
            for (Object item : (Set<?>) value) array.put(String.valueOf(item));
            out.put("t", "s").put("v", array);
        } else out.put("t", "t").put("v", String.valueOf(value));
        return out;
    }

    /** Writes an exported save into the preference files. Returns false when the text is not a save. */
    static boolean restore(Context context, String uid, String json) {
        try {
            JSONObject all = new JSONObject(json);
            for (String file : FILES) {
                JSONObject one = all.optJSONObject(file);
                if (one == null) continue;
                SharedPreferences.Editor edit = context.getApplicationContext()
                        .getSharedPreferences(file + uid, Context.MODE_PRIVATE).edit().clear();
                java.util.Iterator<String> keys = one.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    JSONObject item = one.getJSONObject(key);
                    switch (item.getString("t")) {
                        case "b": edit.putBoolean(key, item.getBoolean("v")); break;
                        case "i": edit.putInt(key, item.getInt("v")); break;
                        case "l": edit.putLong(key, item.getLong("v")); break;
                        case "f": edit.putFloat(key, (float) item.getDouble("v")); break;
                        case "s": {
                            Set<String> set = new HashSet<>();
                            JSONArray array = item.getJSONArray("v");
                            for (int i = 0; i < array.length(); i++) set.add(array.getString(i));
                            edit.putStringSet(key, set);
                            break;
                        }
                        default: edit.putString(key, item.getString("v"));
                    }
                }
                edit.apply();
            }
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    /** Uploads the save, at most every 20 seconds, and only once the story has begun. */
    static void push(Context context, String uid) {
        if (uid == null || !Story.prologueSeen(context, uid)) return;
        long now = System.currentTimeMillis();
        if (now - lastPush < MIN_GAP_MS) return;
        lastPush = now;
        String data = export(context, uid);
        if (data.length() > 39000) return;
        java.util.Map<String, Object> value = new java.util.HashMap<>();
        value.put("data", data);
        value.put("at", now);
        node(uid).setValue(value);
    }

    interface Restored {
        void done();
    }

    /** On a fresh install (the prologue not yet seen here), brings back the cloud copy if there is one. */
    static void restoreIfFresh(Context context, String uid, Restored callback) {
        if (uid == null || Story.prologueSeen(context, uid)) return;
        node(uid).child("data").get().addOnSuccessListener(snapshot -> {
            String json = snapshot.getValue(String.class);
            if (json != null && !Story.prologueSeen(context, uid) && restore(context, uid, json)) callback.done();
        });
    }
}
