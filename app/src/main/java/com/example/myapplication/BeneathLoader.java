package com.example.myapplication;

import com.google.firebase.database.DataSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/** Collects the posts shared in the groups the user belongs to, newest first. */
final class BeneathLoader {
    static final class Post {
        final String owner;
        final String room;
        final String roomName;
        final String id;
        final String title;
        final String text;
        final ArticleTag tag;
        final long createdAt;
        /** Where the post is pinned, or null when it has no coordinates. */
        final Double lat;
        final Double lon;
        final String location;
        /** The worldview a Beneath post was written in. */
        final World world;

        Post(String owner, String room, String roomName, DataSnapshot article, ArticleTag tag) {
            this.owner = owner;
            this.room = room;
            this.roomName = roomName;
            this.id = article.getKey();
            this.title = article.child("title").getValue(String.class);
            this.text = article.child("text").getValue(String.class);
            this.tag = tag;
            Long created = article.child("createdAt").getValue(Long.class);
            this.createdAt = created == null ? 0 : created;
            this.lat = article.child("geo").child("lat").getValue(Double.class);
            this.lon = article.child("geo").child("lon").getValue(Double.class);
            this.location = article.child("location").getValue(String.class);
            World written = World.find(article.child("world").getValue(String.class));
            this.world = written == null ? World.PARALLEL : written;
        }
    }

    private BeneathLoader() {}

    /** Calls back on the main thread. {@code null} means the list could not be loaded at all. */
    static void load(String uid, Consumer<List<Post>> done) {
        load(uid, true, done);
    }

    /** With {@code beneathOnly} false, every tagged post comes back, fiction and real alike. */
    static void load(String uid, boolean beneathOnly, Consumer<List<Post>> done) {
        CloudGroups.directory(uid).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null) {
                done.accept(null);
                return;
            }
            List<String[]> rooms = new ArrayList<>();
            for (DataSnapshot owner : task.getResult().getChildren()) {
                for (DataSnapshot room : owner.getChildren()) {
                    String name = room.getValue(String.class);
                    if (CloudGroups.validKey(owner.getKey()) && CloudGroups.validKey(room.getKey())) {
                        rooms.add(new String[]{owner.getKey(), room.getKey(), name == null ? "" : name});
                    }
                }
            }
            if (rooms.isEmpty()) {
                done.accept(new ArrayList<>());
                return;
            }
            List<Post> posts = new ArrayList<>();
            AtomicInteger pending = new AtomicInteger(rooms.size());
            for (String[] room : rooms) {
                CloudGroups.root().child("syncedGroups").child(room[0]).child(room[1]).child("articles").get()
                        .addOnCompleteListener(result -> {
                            if (result.isSuccessful() && result.getResult() != null) {
                                for (DataSnapshot article : result.getResult().getChildren()) {
                                    ArticleTag tag = ArticleTag.find(article.child("tag").getValue(String.class));
                                    if (tag != null && (tag.beneath || !beneathOnly) && article.getKey() != null) {
                                        posts.add(new Post(room[0], room[1], room[2], article, tag));
                                    }
                                }
                            }
                            if (pending.decrementAndGet() == 0) {
                                Collections.sort(posts, (a, b) -> Long.compare(b.createdAt, a.createdAt));
                                done.accept(posts);
                            }
                        });
            }
        });
    }
}
