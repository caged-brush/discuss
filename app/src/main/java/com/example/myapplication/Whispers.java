package com.example.myapplication;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;

/**
 * Whispers are the link between the two worlds: a reader writes what might really be going on
 * beneath a real headline, seriously or as a troll. They are stored by news article so every
 * reader sees them under that story, and they also feed the Beneath tab.
 */
final class Whispers {
    static final String EARNEST = "earnest";
    static final String TROLL = "troll";
    static final int LIMIT = 1500;

    private Whispers() {}

    static DatabaseReference root() {
        return FirebaseDatabase.getInstance().getReference("whispers");
    }

    static DatabaseReference votes(String whisperId) {
        return FirebaseDatabase.getInstance().getReference("whisperVotes").child(whisperId);
    }

    /** A stable Firebase-safe key for a news article, from its URL. */
    static String key(String url) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static Map<String, Object> entry(String uid, String url, String headline, String kind, String text) {
        Map<String, Object> value = new HashMap<>();
        value.put("author", uid);
        value.put("newsKey", key(url));
        value.put("url", url);
        value.put("headline", headline.length() > 300 ? headline.substring(0, 300) : headline);
        value.put("kind", kind);
        value.put("text", text);
        value.put("createdAt", ServerValue.TIMESTAMP);
        return value;
    }
}
