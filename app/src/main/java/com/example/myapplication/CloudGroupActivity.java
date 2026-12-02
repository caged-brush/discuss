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
        List<DataSnapshot> entries = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.item_cloud_message);
        list.setAdapter(adapter);
        watch(messages.orderByKey(), snapshot -> {
            entries.clear();
            List<String> labels = new ArrayList<>();
            for (DataSnapshot entry : snapshot.getChildren()) {
                entries.add(entry);
                labels.add(getString(R.string.cloud_message_display, sender(entry),
                        entry.child("text").getValue(String.class)));
            }
            adapter.setNotifyOnChange(false);
            adapter.clear();
            adapter.addAll(labels);
            adapter.notifyDataSetChanged();
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            DataSnapshot entry = entries.get(position);
            if (!currentUid.equals(entry.child("author").getValue(String.class))) return false;
            askText(R.string.cloud_edit_message, CloudGroups.NOTE_LIMIT, entry.child("text").getValue(String.class),
                    text -> entry.getRef().child("text").setValue(text, this::writeResult));
            return true;
        });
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
        invite.setOnClickListener(view -> askText(R.string.cloud_invite_uid, 128, "", uid -> {
            if (!CloudGroups.validKey(uid)) {
                showMessage(getString(R.string.cloud_invalid_uid));
                return;
            }
            if (roomName != null) CloudGroups.directory(uid).child(currentUid).child(room.getKey())
                    .setValue(roomName, (error, reference) -> {
                        writeResult(error, reference);
                        if (error == null && !isDestroyed() && !isFinishing()) {
                            showMessage(getString(R.string.cloud_invited));
                        }
                    });
        }));
        findViewById(R.id.cloudScan).setOnClickListener(view ->
                startActivity(CloudGroups.address(new Intent(this, ScanArticleActivity.class), room)));
        watch(room.child("articles"), snapshot -> {
            articleIds.clear();
            articleTitles.clear();
            for (DataSnapshot article : snapshot.getChildren()) {
                String title = article.child("title").getValue(String.class);
                if (title == null) continue;
                articleIds.add(article.getKey());
                articleTitles.add(title);
            }
            java.util.Collections.reverse(articleIds);
            java.util.Collections.reverse(articleTitles);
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
