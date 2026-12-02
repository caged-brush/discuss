package com.example.myapplication;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteException;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class GroupChatActivity extends SignedInActivity {
    static final String EXTRA_GROUP_ID = "group_id";
    private static final String EXTRA_ARTICLE_MESSAGE_ID = "article_message_id";
    private String groupId;
    private long articleMessageId;
    private RecyclerView messagesView;
    private MessageAdapter adapter;

    static Intent discussionIntent(Context context, String groupId, long articleMessageId) {
        return new Intent(context, GroupChatActivity.class)
                .putExtra(EXTRA_GROUP_ID, groupId)
                .putExtra(EXTRA_ARTICLE_MESSAGE_ID, articleMessageId);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        groupId = getIntent().getStringExtra(EXTRA_GROUP_ID);
        String name = groupId == null ? null : db.getGroupName(groupId, currentUid);
        if (name == null) {
            showMessage(getString(R.string.group_unavailable));
            finish();
            return;
        }
        articleMessageId = getIntent().getLongExtra(EXTRA_ARTICLE_MESSAGE_ID, 0);
        boolean inDiscussion = articleMessageId != 0;
        ScreenLayout.showPage(this, R.layout.activity_group_chat,
                inDiscussion ? getString(R.string.article_discussion) : name);

        messagesView = findViewById(R.id.rvChatMessages);
        adapter = new MessageAdapter(currentUid, this::openMessage, this::openProfile, this::openDiscussion);
        messagesView.setAdapter(adapter);
        EditText composer = findViewById(R.id.etMessage);
        if (inDiscussion) {
            composer.setHint(R.string.discussion_reply_hint);
            TextView empty = findViewById(R.id.chatEmpty);
            empty.setText(R.string.discussion_empty);
        } else {
            TextView sharedArticles = findViewById(R.id.chatHeaderAction);
            sharedArticles.setText(R.string.shared_articles);
            sharedArticles.setOnClickListener(view ->
                    startActivity(new Intent(this, SharedArticlesActivity.class).putExtra(EXTRA_GROUP_ID, groupId)));
            sharedArticles.setVisibility(View.VISIBLE);
            showScannedArticlesLink();
        }
        findViewById(R.id.btnSendMessage).setOnClickListener(view -> {
            try {
                String body = composer.getText().toString();
                if (inDiscussion) db.sendDiscussionReply(groupId, currentUid, articleMessageId, body);
                else db.sendMessage(groupId, currentUid, body);
                composer.setText("");
                loadMessages();
            } catch (IllegalArgumentException exception) {
                composer.setError(exception.getMessage());
            } catch (SQLiteException exception) {
                showMessage(getString(R.string.send_message_failed));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        if (articleMessageId != 0 && !showDiscussionArticle()) {
            showMessage(getString(R.string.discussion_unavailable));
            finish();
            return;
        }
        loadMessages();
    }

    /** Articles scanned and shared from this group live in its synced room; link to it once there is one. */
    private void showScannedArticlesLink() {
        String roomId = CloudGroups.linkedRoom(this, currentUid, groupId);
        if (roomId == null) return;
        View link = findViewById(R.id.chatScannedAction);
        link.setOnClickListener(view -> startActivity(CloudGroups.address(
                new Intent(this, CloudGroupActivity.class),
                CloudGroups.root().child("syncedGroups").child(currentUid).child(roomId))));
        link.setVisibility(View.VISIBLE);
    }

    private boolean showDiscussionArticle() {
        try (Cursor article = db.getDiscussionArticle(groupId, currentUid, articleMessageId)) {
            if (!article.moveToFirst()) return false;
            String title = article.getString(0);
            String url = article.getString(1);
            if (!ArticleView.isArticleUrl(url)) return false;
            TextView articleLink = findViewById(R.id.chatHeaderAction);
            articleLink.setText(getString(R.string.discussion_article_link, title));
            articleLink.setOnClickListener(view ->
                    startActivity(ArticleView.intent(this, title, url, null, null)));
            articleLink.setVisibility(View.VISIBLE);
            return true;
        }
    }

    private void loadMessages() {
        List<MessageAdapter.Message> messages = new ArrayList<>();
        try (Cursor cursor = db.getMessages(groupId, currentUid, articleMessageId)) {
            while (cursor.moveToNext()) {
                messages.add(new MessageAdapter.Message(cursor.getLong(5), cursor.getString(0), cursor.getString(1),
                        cursor.getString(2), cursor.getString(3), cursor.getLong(4)));
            }
        }
        adapter.submitList(messages, () -> {
            findViewById(R.id.chatEmpty).setVisibility(messages.isEmpty() ? View.VISIBLE : View.GONE);
            if (!messages.isEmpty()) messagesView.scrollToPosition(messages.size() - 1);
        });
    }

    private void openMessage(MessageAdapter.Message message) {
        if (ArticleView.isArticleUrl(message.articleUrl)) {
            startActivity(ArticleView.intent(this, message.body, message.articleUrl, null, null));
        } else {
            openProfile(message);
        }
    }

    private void openDiscussion(MessageAdapter.Message message) {
        startActivity(discussionIntent(this, groupId, message.id));
    }

    private void openProfile(MessageAdapter.Message message) {
        startActivity(new Intent(this, ProfileActivity.class).putExtra(ProfileActivity.EXTRA_UID, message.senderUid));
    }
}
