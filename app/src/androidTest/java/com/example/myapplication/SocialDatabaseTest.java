package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class SocialDatabaseTest {
    private static final String ALICE = "alice-auth-uid";
    private static final String BOB = "bob-auth-uid";
    private static final String CAROL = "carol-auth-uid";
    private static final String URL = "https://example.com/news";

    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final String databaseName = "social-test-" + UUID.randomUUID();
    private DBHandler db;

    @Before
    public void setUp() {
        db = new DBHandler(context, databaseName);
        db.ensureUser(ALICE, "Alice");
        db.ensureUser(BOB, "Bob");
        db.ensureUser(CAROL, "Bob");
    }

    @After
    public void tearDown() {
        db.close();
        context.deleteDatabase(databaseName);
    }

    @Test
    public void usernamesStayUniqueAndArticleRatingsAverage() {
        assertFalse(db.updateUsername(ALICE, "bob"));
        assertTrue(db.updateUsername(ALICE, "Alicia"));
        assertEquals(ALICE, db.findUserUid("alicia"));

        assertEquals(0, db.getArticleRating(ALICE, URL));
        assertEquals(0, db.getArticleRatingSummary(URL)[1], 0);
        db.rateArticle(ALICE, URL, 4);
        db.rateArticle(BOB, URL, 2);
        db.rateArticle(ALICE, URL, 5);
        assertEquals(5, db.getArticleRating(ALICE, URL));
        double[] summary = db.getArticleRatingSummary(URL);
        assertEquals(3.5, summary[0], 0.001);
        assertEquals(2, summary[1], 0);

        db.deleteUser(BOB);
        assertEquals(1, db.getArticleRatingSummary(URL)[1], 0);
    }

    @Test
    public void contactsAreScopedAndRatingsUpdate() {
        assertEquals(BOB, db.findUserUid("bOB"));
        assertEquals(CAROL, db.findUserUid(CAROL));
        assertNull(db.findUserUid("missing"));
        db.ensureUser(BOB, "Changed name");
        assertEquals(BOB, db.findUserUid("Bob"));
        db.addContact(ALICE, BOB);
        db.addContact(ALICE, BOB);
        assertEquals(1, count(db.getContacts(ALICE)));
        assertEquals(0, count(db.getContacts(BOB)));

        db.rateUser(ALICE, BOB, 3);
        db.rateUser(CAROL, BOB, 5);
        assertEquals(4.0, db.getAverageRating(BOB), 0);
        db.rateUser(ALICE, BOB, 1);
        assertEquals(1, db.getUserRating(ALICE, BOB));
        assertEquals(3.0, db.getAverageRating(BOB), 0);
        db.removeContact(ALICE, BOB);
        assertEquals(0, count(db.getContacts(ALICE)));
    }

    @Test
    public void articleSharingAndMessagesPersistAndRespectMembershipAndBlocks() {
        db.addContact(ALICE, BOB);
        db.saveArticle("Original title", null, null, URL, ALICE);
        db.saveArticle("Updated title", null, null, URL, ALICE);
        db.saveArticle("Bob's copy", null, null, URL, BOB);
        assertEquals(1, count(db.getSavedArticles(ALICE)));
        String aliceArticle = SavedArticle.load(db, ALICE).get(0).id;
        String bobArticle = SavedArticle.load(db, BOB).get(0).id;
        assertNotEquals(aliceArticle, bobArticle);

        String group = db.createGroupWithMembers("News group", ALICE,
                Collections.singletonList(BOB), Collections.singletonList(aliceArticle));
        assertEquals("News group", db.getGroupName(group, BOB));
        assertEquals(1, count(db.getGroups(ALICE)));
        assertEquals(1, count(db.getGroups(BOB)));
        assertEquals(0, count(db.getGroups(CAROL)));
        assertEquals(0, count(db.getMessages(group, CAROL)));
        assertThrows(IllegalArgumentException.class, () -> db.sendMessage(group, CAROL, "Not a member"));
        assertThrows(IllegalArgumentException.class, () -> db.sendMessage(group, ALICE, " \n "));
        db.sendMessage(group, BOB, "Reply");

        db.close();
        db = new DBHandler(context, databaseName);
        try (Cursor history = db.getMessages(group, ALICE)) {
            assertTrue(history.moveToFirst());
            assertEquals(ALICE, history.getString(0));
            assertEquals("Updated title", history.getString(2));
            assertEquals(URL, history.getString(3));
            assertTrue(history.moveToNext());
            assertEquals("Reply", history.getString(2));
            assertFalse(history.moveToNext());
        }

        db.blockUser(ALICE, BOB);
        assertEquals(1, count(db.getBlockedUsers(ALICE)));
        assertEquals(1, count(db.getMessages(group, ALICE)));
        assertEquals(1, count(db.getMessages(group, BOB)));
        assertThrows(IllegalArgumentException.class, () -> db.rateUser(BOB, ALICE, 5));
        assertThrows(IllegalArgumentException.class, () -> db.createGroupWithMembers("Blocked", ALICE,
                Collections.singletonList(BOB), Collections.emptyList()));
        assertEquals(1, count(db.getGroups(ALICE)));

        db.unblockUser(ALICE, BOB);
        assertEquals(0, count(db.getBlockedUsers(ALICE)));
        assertEquals(2, count(db.getMessages(group, ALICE)));
        assertThrows(IllegalArgumentException.class, () -> db.createGroupWithMembers("Wrong library", ALICE,
                Collections.singletonList(BOB), Collections.singletonList(bobArticle)));
        assertEquals(1, count(db.getGroups(BOB)));
    }

    @Test
    public void sharedNewsHasAnIndependentGroupDiscussion() {
        db.addContact(ALICE, BOB);
        String group = db.createGroupWithMembers("News group", ALICE,
                Collections.singletonList(BOB), Collections.emptyList());
        String otherGroup = db.createGroupWithMembers("Other group", ALICE,
                Collections.singletonList(BOB), Collections.emptyList());
        db.shareArticle(group, ALICE, "Breaking news", URL);
        assertEquals(0, count(db.getSavedArticles(ALICE)));

        long articleMessageId;
        try (Cursor history = db.getMessages(group, BOB)) {
            assertTrue(history.moveToFirst());
            assertEquals("Breaking news", history.getString(2));
            assertEquals(URL, history.getString(3));
            articleMessageId = history.getLong(5);
        }
        assertThrows(IllegalArgumentException.class, () -> db.shareArticle(group, CAROL, "Outside group", URL));
        assertThrows(IllegalArgumentException.class, () -> db.shareArticle(group, ALICE, "Invalid", "file:///news"));
        assertThrows(IllegalArgumentException.class, () ->
                db.sendDiscussionReply(otherGroup, BOB, articleMessageId, "Wrong group"));
        assertThrows(IllegalArgumentException.class, () ->
                db.sendDiscussionReply(group, CAROL, articleMessageId, "Outside group"));
        db.sendDiscussionReply(group, BOB, articleMessageId, "What do you think?");

        db.close();
        db = new DBHandler(context, databaseName);
        assertEquals(1, count(db.getMessages(group, BOB)));
        assertEquals(0, count(db.getMessages(otherGroup, BOB, articleMessageId)));
        assertEquals(0, count(db.getMessages(group, CAROL, articleMessageId)));
        try (Cursor replies = db.getMessages(group, ALICE, articleMessageId)) {
            assertTrue(replies.moveToFirst());
            assertEquals("What do you think?", replies.getString(2));
            assertFalse(replies.moveToNext());
        }

        db.blockUser(ALICE, BOB);
        assertEquals(0, count(db.getDiscussionArticle(group, BOB, articleMessageId)));
        assertEquals(0, count(db.getMessages(group, BOB, articleMessageId)));
        assertEquals(0, count(db.getMessages(group, ALICE, articleMessageId)));
        assertThrows(IllegalArgumentException.class, () ->
                db.sendDiscussionReply(group, BOB, articleMessageId, "Blocked"));
    }

    @Test
    public void sharedArticlesListCountsOnlyVisibleRepliesForEachShare() {
        db.addContact(ALICE, BOB);
        String group = db.createGroupWithMembers("News group", ALICE,
                Collections.singletonList(BOB), Collections.emptyList());
        String otherGroup = db.createGroupWithMembers("Other group", ALICE,
                Collections.singletonList(BOB), Collections.emptyList());
        assertEquals(0, count(db.getSharedArticles(group, ALICE)));

        db.shareArticle(group, ALICE, "First share", URL);
        long firstShareId;
        try (Cursor articles = db.getSharedArticles(group, BOB)) {
            assertTrue(articles.moveToFirst());
            firstShareId = articles.getLong(0);
            assertEquals(0, articles.getInt(3));
        }
        db.sendDiscussionReply(group, BOB, firstShareId, "First reply");
        db.sendDiscussionReply(group, ALICE, firstShareId, "Second reply");
        db.shareArticle(group, BOB, "Second share", URL);
        db.sendMessage(group, ALICE, "General chat");
        db.shareArticle(otherGroup, ALICE, "Other group share", URL);

        try (Cursor articles = db.getSharedArticles(group, ALICE)) {
            assertTrue(articles.moveToFirst());
            assertEquals("Second share", articles.getString(1));
            assertEquals(URL, articles.getString(2));
            assertEquals(0, articles.getInt(3));
            assertTrue(articles.moveToNext());
            assertEquals(firstShareId, articles.getLong(0));
            assertEquals(2, articles.getInt(3));
            assertFalse(articles.moveToNext());
        }
        assertEquals(0, count(db.getSharedArticles(group, CAROL)));

        db.blockUser(ALICE, BOB);
        try (Cursor articles = db.getSharedArticles(group, ALICE)) {
            assertTrue(articles.moveToFirst());
            assertEquals(firstShareId, articles.getLong(0));
            assertEquals(1, articles.getInt(3));
            assertFalse(articles.moveToNext());
        }
    }

    @Test
    public void upgradingV4KeepsSharedArticlesAvailableForDiscussion() {
        db.createGroup("legacy-group", "Legacy group", ALICE);
        SQLiteDatabase sqlite = db.getWritableDatabase();
        sqlite.execSQL("DROP TABLE messages");
        sqlite.execSQL("CREATE TABLE messages (message_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "group_id TEXT NOT NULL REFERENCES chat_groups(group_id) ON DELETE CASCADE, "
                + "sender_uid TEXT NOT NULL REFERENCES users(uid) ON DELETE CASCADE, "
                + "body TEXT NOT NULL, article_url TEXT, created_at INTEGER NOT NULL)");
        sqlite.execSQL("CREATE INDEX messages_by_group ON messages(group_id, message_id)");
        sqlite.execSQL("INSERT INTO messages VALUES (1, 'legacy-group', ?, 'Older story', ?, 100)",
                new Object[]{ALICE, URL});
        sqlite.setVersion(4);
        db.close();

        db = new DBHandler(context, databaseName);
        assertEquals(6, db.getReadableDatabase().getVersion());
        assertEquals(1, count(db.getDiscussionArticle("legacy-group", ALICE, 1)));
        db.sendDiscussionReply("legacy-group", ALICE, 1, "First reply");
        assertEquals(1, count(db.getMessages("legacy-group", ALICE)));
        assertEquals(1, count(db.getMessages("legacy-group", ALICE, 1)));
        try (Cursor articles = db.getSharedArticles("legacy-group", ALICE)) {
            assertTrue(articles.moveToFirst());
            assertEquals("Older story", articles.getString(1));
            assertEquals(1, articles.getInt(3));
        }
    }

    @Test
    public void upgradingV1PreservesUsersAndGroupsAndEnablesMessages() {
        db.addContact(ALICE, BOB);
        db.rateUser(ALICE, BOB, 4);
        db.createGroup("legacy-group", "Legacy group", ALICE);
        SQLiteDatabase sqlite = db.getWritableDatabase();
        sqlite.execSQL("DROP TABLE messages");
        sqlite.setVersion(1);
        db.close();

        db = new DBHandler(context, databaseName);
        assertEquals(6, db.getReadableDatabase().getVersion());
        assertEquals(BOB, db.findUserUid("Bob"));
        assertEquals(1, count(db.getContacts(ALICE)));
        assertEquals(4.0, db.getAverageRating(BOB), 0);
        assertEquals(1, count(db.getGroups(ALICE)));
        db.sendMessage("legacy-group", ALICE, "After upgrade");
        assertEquals(1, count(db.getMessages("legacy-group", ALICE)));
    }

    @Test
    public void upgradingLocalAuthV3PreservesChatAndCatalogData() {
        db.createGroup("legacy-group", "Legacy group", ALICE);
        SQLiteDatabase sqlite = db.getWritableDatabase();
        sqlite.execSQL("DROP TABLE messages");
        sqlite.execSQL("DROP TABLE article_ratings");
        sqlite.execSQL("DROP TABLE articles");
        sqlite.execSQL("CREATE TABLE articles (article_id TEXT PRIMARY KEY, title TEXT, category TEXT)");
        sqlite.execSQL("CREATE TABLE article_ratings (article_id TEXT REFERENCES articles(article_id), "
                + "user_uid TEXT, rating INTEGER)");
        sqlite.execSQL("CREATE TABLE saved_articles (uid TEXT, article_id TEXT REFERENCES articles(article_id))");
        sqlite.execSQL("CREATE TABLE messages (message_id INTEGER PRIMARY KEY, group_id TEXT, "
                + "sender_uid TEXT, body TEXT, article_id TEXT REFERENCES articles(article_id), "
                + "sent_at INTEGER, media_path TEXT)");
        sqlite.execSQL("CREATE INDEX messages_by_group ON messages(group_id, sent_at)");
        sqlite.execSQL("INSERT INTO articles VALUES ('old-article', 'Catalog story', 'News')");
        sqlite.execSQL("INSERT INTO saved_articles VALUES (?, 'old-article')", new Object[]{ALICE});
        sqlite.execSQL("INSERT INTO article_ratings VALUES ('old-article', ?, 4)", new Object[]{ALICE});
        sqlite.execSQL("INSERT INTO messages VALUES (1, 'legacy-group', ?, 'Original message', null, 100, null)",
                new Object[]{ALICE});
        sqlite.execSQL("INSERT INTO messages VALUES (2, 'legacy-group', ?, '', 'old-article', 200, null)",
                new Object[]{ALICE});
        sqlite.execSQL("INSERT INTO messages VALUES (3, 'legacy-group', ?, '', null, 300, 'photo.jpg')",
                new Object[]{ALICE});
        sqlite.setVersion(3);
        db.close();

        db = new DBHandler(context, databaseName);
        sqlite = db.getReadableDatabase();
        assertEquals(6, sqlite.getVersion());
        assertEquals(0, count(sqlite.rawQuery("PRAGMA foreign_key_check", null)));
        assertEquals(1, count(sqlite.rawQuery("SELECT * FROM saved_articles JOIN legacy_articles USING(article_id)", null)));
        assertEquals(1, count(sqlite.rawQuery("SELECT * FROM legacy_article_ratings", null)));
        assertEquals(1, count(sqlite.rawQuery("SELECT * FROM legacy_messages WHERE media_path = 'photo.jpg'", null)));
        try (Cursor history = db.getMessages("legacy-group", ALICE)) {
            assertTrue(history.moveToNext());
            assertEquals("Original message", history.getString(2));
            assertEquals(100, history.getLong(4));
            assertTrue(history.moveToNext());
            assertEquals("Catalog story", history.getString(2));
            assertTrue(history.moveToNext());
            assertEquals("Legacy attachment", history.getString(2));
            assertFalse(history.moveToNext());
        }
        db.saveArticle("Current story", null, null, URL, ALICE);
        assertEquals(1, count(db.getSavedArticles(ALICE)));
        db.sendMessage("legacy-group", ALICE, "After upgrade");
        assertEquals(4, count(db.getMessages("legacy-group", ALICE)));
    }

    private static int count(Cursor cursor) {
        try (Cursor rows = cursor) {
            return rows.getCount();
        }
    }
}
