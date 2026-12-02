package com.example.myapplication;

import android.content.Context;
import android.content.Intent;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.util.Collection;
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

    /** Creates a synced group owned by {@code uid} and lists it for every member. Returns the new room. */
    static DatabaseReference create(String uid, String name, Collection<String> members,
                                    DatabaseReference.CompletionListener result) {
        DatabaseReference room = root().child("syncedGroups").child(uid).push();
        Map<String, Object> changes = new HashMap<>();
        changes.put("syncedGroups/" + uid + "/" + room.getKey() + "/title", name);
        changes.putAll(directoryEntries(uid, room.getKey(), name, members));
        root().updateChildren(changes, result);
        return room;
    }

    /** Lists an existing group for more members. Only the group's owner may do this (see the rules). */
    static void addMembers(String ownerUid, String roomId, String name, Collection<String> members,
                           DatabaseReference.CompletionListener result) {
        root().updateChildren(directoryEntries(ownerUid, roomId, name, members), result);
    }

    private static Map<String, Object> directoryEntries(String owner, String roomId, String name,
                                                        Collection<String> members) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("groupDirectory/" + owner + "/" + owner + "/" + roomId, name);
        for (String member : members) {
            if (validKey(member)) {
                changes.put("groupDirectory/" + member + "/" + owner + "/" + roomId, name);
            }
        }
        return changes;
    }

    /** The synced room already made for a local group, or null. */
    static String linkedRoom(Context context, String uid, String localGroupId) {
        return links(context, uid).getString(localGroupId, null);
    }

    static void linkRoom(Context context, String uid, String localGroupId, String roomId) {
        links(context, uid).edit().putString(localGroupId, roomId).apply();
    }

    private static android.content.SharedPreferences links(Context context, String uid) {
        return context.getSharedPreferences("cloud_links_" + uid, Context.MODE_PRIVATE);
    }

    static Map<String, Object> entry(String uid, String text) {
        Map<String, Object> value = new HashMap<>();
        value.put("author", uid);
        value.put("text", text);
        value.put("createdAt", ServerValue.TIMESTAMP);
        return value;
    }
}
