package com.example.myapplication;

import android.content.Intent;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.util.HashMap;
import java.util.Map;

final class CloudGroups {
    static final int ARTICLE_LIMIT = 30000;
    static final int TITLE_LIMIT = 160;
    static final int NOTE_LIMIT = 4000;
    static final String OWNER = "cloud_owner";
    static final String ROOM = "cloud_group";
    static final String ARTICLE = "cloud_article";
    static final String ANNOTATION = "cloud_annotation";

    private CloudGroups() {}

    static DatabaseReference root() {
        return FirebaseDatabase.getInstance().getReference();
    }

    static DatabaseReference directory(String uid) {
        return root().child("groupDirectory").child(uid);
    }

    static DatabaseReference room(Intent intent) {
        String owner = intent.getStringExtra(OWNER);
        String room = intent.getStringExtra(ROOM);
        if (!validKey(owner) || !validKey(room)) return null;
        return root().child("syncedGroups").child(owner).child(room);
    }

    static Intent address(Intent intent, DatabaseReference room) {
        return intent.putExtra(OWNER, room.getParent().getKey()).putExtra(ROOM, room.getKey());
    }

    static boolean validKey(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{1,128}");
    }

    static void create(String uid, String name, DatabaseReference.CompletionListener result) {
        DatabaseReference room = root().child("syncedGroups").child(uid).push();
        String id = room.getKey();
        Map<String, Object> changes = new HashMap<>();
        changes.put("syncedGroups/" + uid + "/" + id + "/title", name);
        changes.put("groupDirectory/" + uid + "/" + uid + "/" + id, name);
        root().updateChildren(changes, result);
    }

    static Map<String, Object> entry(String uid, String text) {
        Map<String, Object> value = new HashMap<>();
        value.put("author", uid);
        value.put("text", text);
        value.put("createdAt", ServerValue.TIMESTAMP);
        return value;
    }
}
