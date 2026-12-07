package com.example.myapplication;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.util.HashMap;
import java.util.Map;

/** Emoji icons that readers drop on the map to build out a worldview. Shared with everyone. */
final class MapIcons {
    static final int NOTE_LIMIT = 140;
    static final int STORY_TITLE_LIMIT = 80;
    static final int STORY_LIMIT = 1500;
    static final float SIZE_MIN = 0.6f;
    static final float SIZE_MAX = 2.2f;

    private MapIcons() {}

    static DatabaseReference root() {
        return FirebaseDatabase.getInstance().getReference("mapIcons");
    }

    static DatabaseReference routes() {
        return FirebaseDatabase.getInstance().getReference("mapRoutes");
    }

    /** A treasure route between two Pirate Age icons; a missing control point means a straight line. */
    static Map<String, Object> route(String uid, String from, String to) {
        Map<String, Object> value = new HashMap<>();
        value.put("author", uid);
        value.put("from", from);
        value.put("to", to);
        value.put("createdAt", ServerValue.TIMESTAMP);
        return value;
    }

    static Map<String, Object> entry(String uid, String emoji, World world, double lat, double lon, String note, String circle) {
        Map<String, Object> value = new HashMap<>();
        value.put("author", uid);
        value.put("emoji", emoji);
        value.put("world", world.id);
        value.put("lat", Math.round(lat * 1000) / 1000.0);
        value.put("lon", Math.round(lon * 1000) / 1000.0);
        if (note != null && !note.trim().isEmpty()) {
            value.put("note", note.trim().length() > NOTE_LIMIT ? note.trim().substring(0, NOTE_LIMIT) : note.trim());
        }
        if (circle != null) value.put("circle", circle);
        value.put("createdAt", ServerValue.TIMESTAMP);
        return value;
    }
}
