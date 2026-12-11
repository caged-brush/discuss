package com.example.myapplication;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

public class DBHandler extends SQLiteOpenHelper {
    private static final String DB_NAME = "discuss";
    private static final int DB_VERSION = 6;
    private static final String BLOCK_EXISTS =
            "EXISTS (SELECT 1 FROM block WHERE (blocker_uid=? AND blocked_uid=%1$s) "
                    + "OR (blocked_uid=? AND blocker_uid=%1$s))";

    public DBHandler(Context context) {
        this(context, DB_NAME);
    }

    DBHandler(Context context, String name) {
        super(context, name, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(
                "CREATE TABLE users( " +
                        "uid TEXT PRIMARY KEY NOT NULL, " +
                        "username TEXT NOT NULL COLLATE NOCASE UNIQUE, " +
                        "first_name TEXT NOT NULL DEFAULT '', " +
                        "last_name TEXT NOT NULL DEFAULT '', " +
                        "created_at INTEGER NOT NULL" +
                        ")"
        );

        db.execSQL("CREATE TABLE contacts(" +
                "owner_uid TEXT NOT NULL, " +
                "contact_uid TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, " +
                "PRIMARY KEY (owner_uid,contact_uid), " +
                "CHECK (owner_uid <>contact_uid), " +
                "FOREIGN KEY (owner_uid) REFERENCES users(uid) " +
                "ON DELETE CASCADE, " +
                "FOREIGN KEY (contact_uid) REFERENCES users(uid)" +
                "ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE TABLE block (" +
                "blocker_uid TEXT NOT NULL, " +
                "blocked_uid TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, " +
                "PRIMARY KEY (blocker_uid, blocked_uid), " +
                "CHECK (blocker_uid <> blocked_uid), " +
                "FOREIGN KEY (blocker_uid) REFERENCES users(uid) " +
                "ON DELETE CASCADE, " +
                "FOREIGN KEY (blocked_uid) REFERENCES users(uid) " +
                "ON DELETE CASCADE" +
                ")"
        );

        db.execSQL(
                "CREATE TABLE user_ratings (" +
                        "rater_uid TEXT NOT NULL, " +
                        "target_uid TEXT NOT NULL, " +
                        "value INTEGER NOT NULL " +
                        "CHECK (typeof(value)= 'integer' AND value BETWEEN 1 AND 5), " +
                        "updated_at INTEGER NOT NULL, " +
                        "PRIMARY KEY (rater_uid, target_uid), " +
                        "CHECK (rater_uid <> target_uid), " +
                        "FOREIGN KEY (rater_uid) REFERENCES users(uid) " +
                        "ON DELETE CASCADE, " +
                        "FOREIGN KEY (target_uid) REFERENCES users(uid) " +
                        "ON DELETE CASCADE" +
                        ")"
        );

        createArticleTables(db);

        db.execSQL(
                "CREATE TABLE chat_groups (" +
                "group_id TEXT PRIMARY KEY NOT NULL, " +
                "group_name TEXT NOT NULL, " +
                "creator_uid TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, " +
                "FOREIGN KEY (creator_uid) REFERENCES users(uid) ON DELETE CASCADE" +
                ")"
        );

        db.execSQL(
                "CREATE TABLE group_members (" +
                "group_id TEXT NOT NULL, " +
                "member_uid TEXT NOT NULL, " +
                "joined_at INTEGER NOT NULL, " +
                "PRIMARY KEY (group_id, member_uid), " +
                "FOREIGN KEY (group_id) REFERENCES chat_groups(group_id) ON DELETE CASCADE, " +
                "FOREIGN KEY (member_uid) REFERENCES users(uid) ON DELETE CASCADE" +
                ")"
        );
        createMessagesTable(db);
        createNewsRatingsTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // The earlier local-auth build and the Firebase build both used version 2.
        if (hasLegacyArticleCatalog(db)) {
            migrateLegacyCatalog(db);
        } else if (oldVersion == 1) {
            createMessagesTable(db);
        } else if (oldVersion < 5) {
            db.execSQL("ALTER TABLE messages ADD COLUMN parent_message_id INTEGER "
                    + "REFERENCES messages(message_id) ON DELETE CASCADE");
            createDiscussionIndex(db);
        }
        if (oldVersion < 6) {
            createNewsRatingsTable(db);
        }
    }

    /** Ratings are keyed by URL so any news article can be rated, saved or not. */
    private void createNewsRatingsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS news_ratings ("
                + "source_url TEXT NOT NULL, "
                + "user_uid TEXT NOT NULL, "
                + "rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5), "
                + "rated_at INTEGER NOT NULL, "
                + "PRIMARY KEY (source_url, user_uid), "
                + "FOREIGN KEY (user_uid) REFERENCES users(uid) ON DELETE CASCADE)");
    }

    private boolean hasLegacyArticleCatalog(SQLiteDatabase db) {
        try (Cursor columns = db.rawQuery("PRAGMA table_info(articles)", null)) {
            int name = columns.getColumnIndexOrThrow("name");
            while (columns.moveToNext()) {
                if ("category".equals(columns.getString(name))) {
                    return true;
                }
            }
        }
        return false;
    }

    private void migrateLegacyCatalog(SQLiteDatabase db) {
        // Catalog articles have no source URL. Preserve them and their links from
        // saved articles, ratings and groups instead of creating broken news links.
        db.execSQL("ALTER TABLE articles RENAME TO legacy_articles");
        db.execSQL("ALTER TABLE article_ratings RENAME TO legacy_article_ratings");
        createArticleTables(db);

        // Keep original rows, including media metadata, for older chat content.
        db.execSQL("ALTER TABLE messages RENAME TO legacy_messages");
        db.execSQL("DROP INDEX messages_by_group");
        createMessagesTable(db);
        db.execSQL("INSERT INTO messages (message_id, group_id, sender_uid, body, created_at) "
                + "SELECT m.message_id, m.group_id, m.sender_uid, "
                + "CASE WHEN length(trim(m.body)) > 0 THEN m.body "
                + "WHEN length(trim(a.title)) > 0 THEN a.title ELSE 'Legacy attachment' END, "
                + "m.sent_at FROM legacy_messages m "
                + "LEFT JOIN legacy_articles a ON a.article_id = m.article_id");
    }

    private void createArticleTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE articles ("
                + "article_id TEXT PRIMARY KEY NOT NULL, "
                + "title TEXT NOT NULL, "
                + "author TEXT NOT NULL DEFAULT '', "
                + "content_snippet TEXT NOT NULL DEFAULT '', "
                + "source_url TEXT NOT NULL DEFAULT '', "
                + "saved_by_uid TEXT NOT NULL, "
                + "saved_at INTEGER NOT NULL, "
                + "FOREIGN KEY (saved_by_uid) REFERENCES users(uid) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE article_ratings ("
                + "article_id TEXT NOT NULL, "
                + "user_uid TEXT NOT NULL, "
                + "rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5), "
                + "rated_at INTEGER NOT NULL, "
                + "PRIMARY KEY (article_id, user_uid), "
                + "FOREIGN KEY (article_id) REFERENCES articles(article_id) ON DELETE CASCADE, "
                + "FOREIGN KEY (user_uid) REFERENCES users(uid) ON DELETE CASCADE)");
    }

    private void createMessagesTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE messages ("
                + "message_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "group_id TEXT NOT NULL REFERENCES chat_groups(group_id) ON DELETE CASCADE, "
                + "sender_uid TEXT NOT NULL REFERENCES users(uid) ON DELETE CASCADE, "
                + "body TEXT NOT NULL CHECK (length(trim(body)) > 0), "
                + "article_url TEXT, created_at INTEGER NOT NULL, "
                + "parent_message_id INTEGER REFERENCES messages(message_id) ON DELETE CASCADE)");
        db.execSQL("CREATE INDEX messages_by_group ON messages(group_id, message_id)");
        createDiscussionIndex(db);
    }

    private void createDiscussionIndex(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX messages_by_discussion ON messages(parent_message_id, message_id)");
    }

    /** Removes the account's local data. Foreign keys cascade to contacts, groups, articles and messages. */
    public void deleteUser(String uid) {
        getWritableDatabase().delete("users", "uid = ?", new String[]{uid});
    }

    public void ensureUser(String uid, String displayName) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor cursor = getUser(uid)) {
                if (cursor.moveToFirst()) {
                    db.setTransactionSuccessful();
                    return;
                }
            }
            String username = displayName == null ? "" : displayName.trim();
            if (username.isEmpty()) {
                username = uid;
            }
            ContentValues profile = new ContentValues();
            profile.put("uid", uid);
            profile.put("created_at", System.currentTimeMillis());
            profile.put("username", username);
            int suffix = 1;
            while (db.insertWithOnConflict("users", null, profile, SQLiteDatabase.CONFLICT_IGNORE) == -1) {
                profile.put("username", username + "#" + suffix++);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void addContact(String ownerUid, String contactUid) {
        ContentValues values = new ContentValues();
        values.put("owner_uid", ownerUid);
        values.put("contact_uid", contactUid);
        values.put("created_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("contacts", null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void removeContact(String ownerUid, String contactUid) {
        getWritableDatabase().delete("contacts", "owner_uid=? AND contact_uid=?", new String[]{ownerUid, contactUid});
    }

    public void blockUser(String blockerUid, String blockedUid) {
        ContentValues values = new ContentValues();
        values.put("blocker_uid", blockerUid);
        values.put("blocked_uid", blockedUid);
        values.put("created_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("block", null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void unblockUser(String blockerUid, String blockedUid) {
        getWritableDatabase().delete("block", "blocker_uid=? AND blocked_uid=?",
                new String[]{blockerUid, blockedUid});
    }

    public boolean isBlockedBy(String blockerUid, String blockedUid) {
        try (Cursor cursor = getReadableDatabase().query("block", new String[]{"1"},
                "blocker_uid=? AND blocked_uid=?", new String[]{blockerUid, blockedUid},
                null, null, null)) {
            return cursor.moveToFirst();
        }
    }

    public boolean hasBlockBetween(String firstUid, String secondUid) {
        return isBlockedBy(firstUid, secondUid) || isBlockedBy(secondUid, firstUid);
    }

    public Cursor getBlockedUsers(String uid) {
        return getReadableDatabase().rawQuery("SELECT u.* FROM block b JOIN users u ON u.uid=b.blocked_uid "
                + "WHERE b.blocker_uid=? ORDER BY u.username", new String[]{uid});
    }

    public void saveArticle(String title, String author, String contentSnippet, String sourceUrl, String savedByUid) {
        String articleId = UUID.nameUUIDFromBytes((savedByUid + "\n" + sourceUrl)
                .getBytes(StandardCharsets.UTF_8)).toString();
        ContentValues values = new ContentValues();
        values.put("title", title);
        values.put("author", author == null ? "" : author);
        values.put("content_snippet", contentSnippet == null ? "" : contentSnippet);
        values.put("source_url", sourceUrl);
        values.put("saved_by_uid", savedByUid);
        values.put("saved_at", System.currentTimeMillis());
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (db.update("articles", values, "saved_by_uid=? AND source_url=?",
                    new String[]{savedByUid, sourceUrl}) == 0) {
                values.put("article_id", articleId);
                db.insertOrThrow("articles", null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    boolean isArticleSaved(String uid, String sourceUrl) {
        try (Cursor cursor = getReadableDatabase().query("articles", new String[]{"article_id"},
                "saved_by_uid=? AND source_url=?", new String[]{uid, sourceUrl}, null, null, null, "1")) {
            return cursor.moveToFirst();
        }
    }

    void removeSavedArticle(String uid, String sourceUrl) {
        getWritableDatabase().delete("articles", "saved_by_uid=? AND source_url=?", new String[]{uid, sourceUrl});
    }

    public Cursor getSavedArticles(String uid) {
        return getReadableDatabase().query("articles", null, "saved_by_uid=?", new String[]{uid},
                null, null, "saved_at DESC, article_id");
    }

    public void rateUser(String raterUid, String targetUid, int value) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (hasBlockBetween(raterUid, targetUid)) {
                throw new IllegalArgumentException("Rating is unavailable for this user.");
            }
            ContentValues values = new ContentValues();
            values.put("rater_uid", raterUid);
            values.put("target_uid", targetUid);
            values.put("value", value);
            values.put("updated_at", System.currentTimeMillis());
            db.replaceOrThrow("user_ratings", null, values);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public int getUserRating(String raterUid, String targetUid) {
        try (Cursor cursor = getReadableDatabase().query("user_ratings", new String[]{"value"},
                "rater_uid=? AND target_uid=?", new String[]{raterUid, targetUid}, null, null, null)) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    public double getAverageRating(String targetUid) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT AVG(value) FROM user_ratings WHERE target_uid=?", new String[]{targetUid})) {
            return cursor.moveToFirst() && !cursor.isNull(0) ? cursor.getDouble(0) : 0;
        }
    }

    public void rateArticle(String uid, String url, int rating) {
        ContentValues values = new ContentValues();
        values.put("source_url", url);
        values.put("user_uid", uid);
        values.put("rating", rating);
        values.put("rated_at", System.currentTimeMillis());
        getWritableDatabase().replaceOrThrow("news_ratings", null, values);
    }

    public int getArticleRating(String uid, String url) {
        try (Cursor cursor = getReadableDatabase().query("news_ratings", new String[]{"rating"},
                "source_url=? AND user_uid=?", new String[]{url, uid}, null, null, null)) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    /** Returns {average, count} over every account on this device; average is 0 when unrated. */
    public double[] getArticleRatingSummary(String url) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT AVG(rating), COUNT(*) FROM news_ratings WHERE source_url=?", new String[]{url})) {
            if (!cursor.moveToFirst() || cursor.isNull(0)) return new double[]{0, 0};
            return new double[]{cursor.getDouble(0), cursor.getInt(1)};
        }
    }

    /** Returns false when another local account already uses the username. */
    public boolean updateUsername(String uid, String username) {
        ContentValues values = new ContentValues();
        values.put("username", username);
        try {
            return getWritableDatabase().update("users", values, "uid=?", new String[]{uid}) == 1;
        } catch (SQLiteConstraintException duplicate) {
            return false;
        }
    }

    public void createGroup(String groupId, String groupName, String creatorUid) {
        ContentValues values = new ContentValues();
        values.put("group_id", groupId);
        values.put("group_name", groupName);
        values.put("creator_uid", creatorUid);
        values.put("created_at", System.currentTimeMillis());
        getWritableDatabase().insertOrThrow("chat_groups", null, values);
    }

    public void addMemberToGroup(String groupId, String memberUid) {
        ContentValues values = new ContentValues();
        values.put("group_id", groupId);
        values.put("member_uid", memberUid);
        values.put("joined_at", System.currentTimeMillis());
        getWritableDatabase().insertOrThrow("group_members", null, values);
    }

    public String createGroupWithMembers(String groupName, String creatorUid,
                                         List<String> contacts, List<String> articleIds) {
        if (groupName.trim().isEmpty() || contacts.isEmpty()) {
            throw new IllegalArgumentException("Enter a group name and select a contact.");
        }
        SQLiteDatabase db = getWritableDatabase();
        String groupId = UUID.randomUUID().toString();
        db.beginTransaction();
        try {
            createGroup(groupId, groupName.trim(), creatorUid);
            addMemberToGroup(groupId, creatorUid);
            for (String contactUid : contacts) {
                if (!hasContact(creatorUid, contactUid) || hasBlockBetween(creatorUid, contactUid)) {
                    throw new IllegalArgumentException("A selected contact is no longer available.");
                }
                addMemberToGroup(groupId, contactUid);
            }
            for (String articleId : articleIds) {
                try (Cursor cursor = db.query("articles", new String[]{"title", "source_url"},
                        "article_id=? AND saved_by_uid=?", new String[]{articleId, creatorUid},
                        null, null, null)) {
                    if (!cursor.moveToFirst() || !ArticleView.isArticleUrl(cursor.getString(1))) {
                        throw new IllegalArgumentException("A selected article is no longer available.");
                    }
                    insertMessage(db, groupId, creatorUid, cursor.getString(0), cursor.getString(1), 0);
                }
            }
            db.setTransactionSuccessful();
            return groupId;
        } finally {
            db.endTransaction();
        }
    }

    public Cursor getGroups(String uid) {
        return getReadableDatabase().rawQuery("SELECT g.group_id, g.group_name FROM chat_groups g "
                        + "LEFT JOIN group_members m ON m.group_id=g.group_id AND m.member_uid=? "
                        + "WHERE m.member_uid IS NOT NULL OR g.creator_uid=? "
                        + "ORDER BY g.created_at DESC, g.group_id",
                new String[]{uid, uid});
    }

    /** Every user in a local group (members plus its creator), so the group can be mirrored to the cloud. */
    public java.util.Set<String> getGroupParticipants(String groupId) {
        java.util.Set<String> uids = new java.util.LinkedHashSet<>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT creator_uid FROM chat_groups WHERE group_id=? "
                        + "UNION SELECT member_uid FROM group_members WHERE group_id=?",
                new String[]{groupId, groupId})) {
            while (cursor.moveToNext()) uids.add(cursor.getString(0));
        }
        return uids;
    }

    public String getGroupName(String groupId, String uid) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT g.group_name FROM chat_groups g LEFT JOIN group_members m "
                        + "ON m.group_id=g.group_id AND m.member_uid=? "
                        + "WHERE g.group_id=? AND (m.member_uid IS NOT NULL OR g.creator_uid=?)",
                new String[]{uid, groupId, uid})) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }

    public void sendMessage(String groupId, String senderUid, String body) {
        sendMessage(groupId, senderUid, body, null, 0);
    }

    void shareArticle(String groupId, String senderUid, String title, String url) {
        if (!ArticleView.isArticleUrl(url)) {
            throw new IllegalArgumentException("This article is unavailable.");
        }
        sendMessage(groupId, senderUid, title, url, 0);
    }

    void sendDiscussionReply(String groupId, String senderUid, long articleMessageId, String body) {
        if (articleMessageId <= 0) {
            throw new IllegalArgumentException("This article discussion is unavailable.");
        }
        sendMessage(groupId, senderUid, body, null, articleMessageId);
    }

    private void sendMessage(String groupId, String senderUid, String body, String articleUrl, long parentId) {
        if (body.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter a message.");
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (getGroupName(groupId, senderUid) == null) {
                throw new IllegalArgumentException("This group is unavailable.");
            }
            if (parentId != 0) {
                try (Cursor article = getDiscussionArticle(groupId, senderUid, parentId)) {
                    if (!article.moveToFirst() || !ArticleView.isArticleUrl(article.getString(1))) {
                        throw new IllegalArgumentException("This article discussion is unavailable.");
                    }
                }
            }
            insertMessage(db, groupId, senderUid, body.trim(), articleUrl, parentId);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void insertMessage(SQLiteDatabase db, String groupId, String uid, String body, String articleUrl,
                               long parentId) {
        ContentValues values = new ContentValues();
        values.put("group_id", groupId);
        values.put("sender_uid", uid);
        values.put("body", body);
        values.put("article_url", articleUrl);
        if (parentId != 0) values.put("parent_message_id", parentId);
        values.put("created_at", System.currentTimeMillis());
        db.insertOrThrow("messages", null, values);
    }

    public Cursor getMessages(String groupId, String uid) {
        return getMessages(groupId, uid, 0);
    }

    Cursor getSharedArticles(String groupId, String uid) {
        return getReadableDatabase().rawQuery(
                "SELECT m.message_id, m.body, m.article_url, "
                        + "(SELECT COUNT(*) FROM messages reply "
                        + "WHERE reply.parent_message_id=m.message_id AND reply.group_id=m.group_id "
                        + "AND NOT " + String.format(BLOCK_EXISTS, "reply.sender_uid") + ") AS reply_count "
                        + "FROM messages m JOIN chat_groups g ON g.group_id=m.group_id "
                        + "LEFT JOIN group_members member ON member.group_id=g.group_id AND member.member_uid=? "
                        + "WHERE m.group_id=? AND (member.member_uid IS NOT NULL OR g.creator_uid=?) "
                        + "AND m.parent_message_id IS NULL AND m.article_url IS NOT NULL "
                        + "AND NOT " + String.format(BLOCK_EXISTS, "m.sender_uid")
                        + " ORDER BY m.message_id DESC",
                new String[]{uid, uid, uid, groupId, uid, uid, uid});
    }

    Cursor getDiscussionArticle(String groupId, String uid, long articleMessageId) {
        return getReadableDatabase().rawQuery(
                "SELECT m.body, m.article_url FROM messages m "
                        + "JOIN chat_groups g ON g.group_id=m.group_id "
                        + "LEFT JOIN group_members member ON member.group_id=g.group_id AND member.member_uid=? "
                        + "WHERE m.group_id=? AND m.message_id=? AND m.article_url IS NOT NULL "
                        + "AND m.parent_message_id IS NULL AND (member.member_uid IS NOT NULL OR g.creator_uid=?) "
                        + "AND NOT " + String.format(BLOCK_EXISTS, "m.sender_uid"),
                new String[]{uid, groupId, Long.toString(articleMessageId), uid, uid, uid});
    }

    Cursor getMessages(String groupId, String uid, long articleMessageId) {
        String discussionFilter = " AND m.parent_message_id IS NULL";
        String[] args = {uid, groupId, uid, uid, uid};
        if (articleMessageId != 0) {
            discussionFilter = " AND m.parent_message_id=? AND EXISTS (SELECT 1 FROM messages root "
                    + "WHERE root.message_id=m.parent_message_id AND root.group_id=m.group_id "
                    + "AND root.article_url IS NOT NULL AND root.parent_message_id IS NULL "
                    + "AND NOT " + String.format(BLOCK_EXISTS, "root.sender_uid") + ")";
            args = new String[]{uid, groupId, uid, uid, uid, Long.toString(articleMessageId), uid, uid};
        }
        return getReadableDatabase().rawQuery(
                "SELECT m.sender_uid, u.username, m.body, m.article_url, m.created_at, m.message_id "
                        + "FROM messages m JOIN users u ON u.uid=m.sender_uid "
                        + "JOIN chat_groups g ON g.group_id=m.group_id "
                        + "LEFT JOIN group_members member ON member.group_id=g.group_id AND member.member_uid=? "
                        + "WHERE m.group_id=? AND (member.member_uid IS NOT NULL OR g.creator_uid=?) "
                        + "AND NOT " + String.format(BLOCK_EXISTS, "m.sender_uid")
                        + discussionFilter + " ORDER BY m.message_id", args);
    }

    public boolean hasContact(String ownerUid, String contactUid) {
        try (Cursor cursor = getReadableDatabase().query("contacts", new String[]{"1"},
                "owner_uid=? AND contact_uid=?", new String[]{ownerUid, contactUid}, null, null, null)) {
            return cursor.moveToFirst();
        }
    }

    public Cursor getContacts(String ownerUid) {
        return getReadableDatabase().rawQuery("SELECT u.* FROM contacts c "
                + "JOIN users u ON u.uid=c.contact_uid WHERE c.owner_uid=? ORDER BY u.username",
                new String[]{ownerUid});
    }

    public Cursor getUser(String uid) {
        return getReadableDatabase().query("users", null, "uid=?", new String[]{uid}, null, null, null);
    }

    public String findUserUid(String query) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT uid FROM users WHERE uid=? OR username=? ORDER BY (uid=?) DESC LIMIT 1",
                new String[]{query, query, query})) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }
}
