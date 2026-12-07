package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;

import java.util.ArrayList;
import java.util.List;

public class CloudGroupActivity extends CloudActivity {
    private DatabaseReference room;
    private String roomName;
    private String passageText;
    private DataSnapshot passageAnnotation;
    private final List<String> articleIds = new ArrayList<>();
    private final List<String> articleTitles = new ArrayList<>();
    private final List<DataSnapshot> chatMessages = new ArrayList<>();
    private final List<DataSnapshot> chatArticles = new ArrayList<>();
    private final List<Shown> shown = new ArrayList<>();
    private ArrayAdapter<String> chatAdapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (isFinishing()) return;
        room = CloudGroups.room(getIntent());
        String articleId = getIntent().getStringExtra(CloudGroups.ARTICLE);
        String annotationId = getIntent().getStringExtra(CloudGroups.ANNOTATION);
        boolean discussion = CloudGroups.validKey(articleId) && CloudGroups.validKey(annotationId);
        if (room == null || ((articleId != null || annotationId != null) && !discussion)) {
            finish();
            return;
        }

        ScreenLayout.showPage(this, R.layout.activity_cloud_chat,
                getString(discussion ? R.string.cloud_passage_discussion : R.string.cloud_groups));
        showConnection(findViewById(R.id.cloudStatus));
        DatabaseReference messages = discussion ? room.child("replies").child(articleId).child(annotationId)
                : room.child("messages");
        if (discussion) {
            TextView note = findViewById(R.id.cloudDiscussionNote);
            note.setVisibility(View.VISIBLE);
            watch(room.child("annotations").child(articleId).child(annotationId), snapshot -> {
                passageAnnotation = snapshot;
                renderPassage(note);
            });
            watch(room.child("articles").child(articleId).child("text"), snapshot -> {
                passageText = snapshot.getValue(String.class);
                renderPassage(note);
            });
        } else {
            setUpGroupActions();
        }

        EditText composer = findViewById(R.id.cloudComposer);
        findViewById(R.id.cloudSend).setOnClickListener(view -> {
            String text = composer.getText().toString().trim();
            if (text.isEmpty()) return;
            messages.push().setValue(CloudGroups.entry(currentUid, text), this::writeResult);
            composer.setText("");
        });

        ListView list = findViewById(R.id.cloudMessages);
        TextView empty = findViewById(R.id.cloudMessagesEmpty);
        empty.setText(discussion ? R.string.discussion_empty : R.string.no_messages);
        list.setEmptyView(empty);
        chatAdapter = new ArrayAdapter<>(this, R.layout.item_cloud_message);
        list.setAdapter(chatAdapter);
        watch(messages.orderByKey(), snapshot -> {
            chatMessages.clear();
            for (DataSnapshot entry : snapshot.getChildren()) chatMessages.add(entry);
            renderChat();
        });
        list.setOnItemClickListener((parent, view, position, id) -> {
            Shown item = shown.get(position);
            if (item.article) {
                startActivity(CloudGroups.address(new Intent(this, ScannedArticleActivity.class), room)
                        .putExtra(CloudGroups.ARTICLE, item.snapshot.getKey()));
            }
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            DataSnapshot entry = shown.get(position).snapshot;
            if (shown.get(position).article
                    || !currentUid.equals(entry.child("author").getValue(String.class))) return false;
            askText(R.string.cloud_edit_message, CloudGroups.NOTE_LIMIT, entry.child("text").getValue(String.class),
                    text -> entry.getRef().child("text").setValue(text, this::writeResult));
            return true;
        });
    }

    @Override
    protected void namesChanged() {
        if (chatAdapter != null) renderChat();
    }

    /** One row of the chat: a message, or a scanned article shared into the group. */
    private static final class Shown {
        final DataSnapshot snapshot;
        final boolean article;
        final long time;

        Shown(DataSnapshot snapshot, boolean article) {
            this.snapshot = snapshot;
            this.article = article;
            Long created = snapshot.child("createdAt").getValue(Long.class);
            this.time = created == null ? Long.MAX_VALUE : created;
        }
    }

    /** Messages and shared articles in one timeline, so a shared article shows up where it was shared. */
    private void renderChat() {
        shown.clear();
        for (DataSnapshot message : chatMessages) shown.add(new Shown(message, false));
        for (DataSnapshot article : chatArticles) shown.add(new Shown(article, true));
        java.util.Collections.sort(shown, (a, b) -> Long.compare(a.time, b.time));
        List<String> labels = new ArrayList<>();
        for (Shown item : shown) {
            DataSnapshot entry = item.snapshot;
            if (item.article) {
                String location = entry.child("location").getValue(String.class);
                ArticleTag tag = ArticleTag.find(entry.child("tag").getValue(String.class));
                String cardTitle = entry.child("title").getValue(String.class);
                String meta = (tag == null ? "" : tag.display(this))
                        + (location == null || location.isEmpty() ? ""
                        : (tag == null ? "" : " · ") + "📍 " + location);
                if (!meta.isEmpty()) cardTitle += "\n" + meta;
                labels.add(getString(R.string.cloud_article_card, sender(entry),
                        cardTitle,
                        excerpt(entry.child("text").getValue(String.class))));
            } else {
                labels.add(getString(R.string.cloud_message_display, sender(entry),
                        entry.child("text").getValue(String.class)));
            }
        }
        chatAdapter.setNotifyOnChange(false);
        chatAdapter.clear();
        chatAdapter.addAll(labels);
        chatAdapter.notifyDataSetChanged();
    }

    private static String excerpt(String text) {
        if (text == null) return "";
        String flat = text.replaceAll("\\s+", " ").trim();
        return flat.length() > 160 ? flat.substring(0, 160) + "…" : flat;
    }

    private void renderPassage(TextView note) {
        if (passageAnnotation == null) return;
        String text = passageAnnotation.child("text").getValue(String.class);
        Integer start = passageAnnotation.child("start").getValue(Integer.class);
        Integer end = passageAnnotation.child("end").getValue(Integer.class);
        if (passageText == null || start == null || end == null || start < 0 || end <= start
                || end > passageText.length()) {
            note.setText(text);
            return;
        }
        String quote = passageText.substring(start, end);
        note.setText(getString(R.string.cloud_discussion_context, quote, text));
    }

    private void invite(java.util.Collection<String> uids) {
        if (roomName == null) return;
        CloudGroups.addMembers(currentUid, room.getKey(), roomName, uids, (error, reference) -> {
            writeResult(error, reference);
            if (error == null && !isDestroyed() && !isFinishing()) {
                showMessage(getString(R.string.cloud_invited));
            }
        });
    }

    /** For someone who is not a contact yet: paste their user ID. */
    private void inviteByUid() {
        askText(R.string.cloud_invite_uid, 128, "", uid -> {
            if (!CloudGroups.validKey(uid)) {
                showMessage(getString(R.string.cloud_invalid_uid));
                return;
            }
            invite(java.util.Collections.singletonList(uid));
        });
    }

    private void setUpGroupActions() {
        findViewById(R.id.cloudGroupActions).setVisibility(View.VISIBLE);
        MaterialToolbar toolbar = findViewById(R.id.screenToolbar);
        View invite = findViewById(R.id.cloudInvite);
        boolean owner = currentUid.equals(room.getParent().getKey());
        watch(room.child("title"), snapshot -> {
            roomName = snapshot.getValue(String.class);
            if (roomName != null) toolbar.setTitle(roomName);
            invite.setVisibility(owner && roomName != null ? View.VISIBLE : View.GONE);
        });
        invite.setOnClickListener(view -> FriendPicker.show(this, db, currentUid, R.string.cloud_invite, false,
                R.string.cloud_invite, R.string.cloud_enter_uid, this::inviteByUid,
                (ignored, friends) -> invite(friends)));
        findViewById(R.id.cloudScan).setOnClickListener(view ->
                startActivity(CloudGroups.address(new Intent(this, ScanArticleActivity.class), room)));
        watch(room.child("articles"), snapshot -> {
            articleIds.clear();
            articleTitles.clear();
            chatArticles.clear();
            for (DataSnapshot article : snapshot.getChildren()) {
                String title = article.child("title").getValue(String.class);
                if (title == null) continue;
                chatArticles.add(article);
                articleIds.add(article.getKey());
                articleTitles.add(title);
            }
            java.util.Collections.reverse(articleIds);
            java.util.Collections.reverse(articleTitles);
            renderChat();
        });
        findViewById(R.id.cloudScannedArticles).setOnClickListener(view -> {
            if (articleIds.isEmpty()) {
                showMessage(getString(R.string.no_shared_articles));
                return;
            }
            List<String> ids = new ArrayList<>(articleIds);
            new MaterialAlertDialogBuilder(this).setTitle(R.string.cloud_scanned_articles)
                    .setItems(articleTitles.toArray(new String[0]), (dialog, position) ->
                            startActivity(CloudGroups.address(new Intent(this, ScannedArticleActivity.class), room)
                                    .putExtra(CloudGroups.ARTICLE, ids.get(position))))
                    .setNegativeButton(R.string.action_cancel, null).show();
        });
    }
}
