package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;

import java.util.Map;

public class ScannedArticleActivity extends CloudActivity {
    private DatabaseReference room;
    private DatabaseReference annotations;
    private String articleId;
    private String articleText;
    private DataSnapshot notes;
    private TextView body;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (isFinishing()) return;
        room = CloudGroups.room(getIntent());
        articleId = getIntent().getStringExtra(CloudGroups.ARTICLE);
        if (room == null || !CloudGroups.validKey(articleId)) {
            finish();
            return;
        }

        ScreenLayout.showPage(this, R.layout.activity_scanned_article, getString(R.string.article_title));
        body = findViewById(R.id.scannedBody);
        showConnection(findViewById(R.id.cloudStatus));
        configureSelection();

        watch(room.child("articles").child(articleId), snapshot -> {
            TextView heading = findViewById(R.id.scannedHeading);
            String title = snapshot.child("title").getValue(String.class);
            heading.setText(title == null ? getString(R.string.cloud_article_loading) : title);
            TextView where = findViewById(R.id.scannedLocation);
            String location = snapshot.child("location").getValue(String.class);
            where.setVisibility(location == null || location.isEmpty() ? View.GONE : View.VISIBLE);
            where.setText(getString(R.string.article_posted_from, location));
            articleText = snapshot.child("text").getValue(String.class);
            renderNotes();
        });
        annotations = room.child("annotations").child(articleId);
        watch(annotations, snapshot -> {
            notes = snapshot;
            renderNotes();
        });
    }

    private void configureSelection() {
        body.setCustomSelectionActionModeCallback(new ActionMode.Callback() {
            private static final int ANNOTATE = 1;

            @Override
            public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                if (articleText == null) return false;
                menu.add(Menu.NONE, ANNOTATE, Menu.NONE, R.string.cloud_annotate)
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
                return true;
            }

            @Override
            public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
                return false;
            }

            @Override
            public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                if (item.getItemId() != ANNOTATE) return false;
                int start = Math.min(body.getSelectionStart(), body.getSelectionEnd());
                int end = Math.max(body.getSelectionStart(), body.getSelectionEnd());
                if (start >= 0 && end > start && articleText != null && end <= articleText.length()) {
                    askText(R.string.cloud_annotate, CloudGroups.NOTE_LIMIT, "", text -> {
                        Map<String, Object> annotation = CloudGroups.entry(currentUid, text);
                        annotation.put("start", start);
                        annotation.put("end", end);
                        annotations.push().setValue(annotation, ScannedArticleActivity.this::writeResult);
                    });
                }
                mode.finish();
                return true;
            }

            @Override
            public void onDestroyActionMode(ActionMode mode) {}
        });
    }

    private void renderNotes() {
        LinearLayout list = findViewById(R.id.scannedNotes);
        list.removeAllViews();
        if (articleText == null) {
            body.setText("");
            return;
        }
        SpannableString highlighted = new SpannableString(articleText);
        int background = MaterialColors.getColor(body, com.google.android.material.R.attr.colorPrimaryContainer);
        int foreground = MaterialColors.getColor(body, com.google.android.material.R.attr.colorOnPrimaryContainer);
        if (notes != null) {
            for (DataSnapshot note : notes.getChildren()) {
                Integer start = note.child("start").getValue(Integer.class);
                Integer end = note.child("end").getValue(Integer.class);
                String text = note.child("text").getValue(String.class);
                if (start == null || end == null || start < 0 || end <= start || end > articleText.length()
                        || text == null) continue;
                highlighted.setSpan(new BackgroundColorSpan(background), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                highlighted.setSpan(new ForegroundColorSpan(foreground), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                addAnnotation(list, note, articleText.substring(start, end), text);
            }
        }
        body.setText(highlighted);
        if (list.getChildCount() == 0) {
            TextView empty = new TextView(this);
            empty.setText(R.string.cloud_no_annotations);
            list.addView(empty);
        }
    }

    private void addAnnotation(LinearLayout list, DataSnapshot note, String quote, String text) {
        MaterialButton row = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        String excerpt = quote.length() > 130 ? quote.substring(0, 130) + "…" : quote;
        row.setText(getString(R.string.cloud_annotation_display, excerpt, sender(note), text));
        row.setMaxLines(5);
        row.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.setOnClickListener(view -> {
            boolean own = currentUid.equals(note.child("author").getValue(String.class));
            if (!own) {
                openDiscussion(note);
                return;
            }
            new MaterialAlertDialogBuilder(this).setTitle(R.string.cloud_annotation)
                    .setItems(new CharSequence[]{getString(R.string.cloud_passage_discussion),
                            getString(R.string.cloud_edit_annotation)}, (dialog, choice) -> {
                        if (choice == 0) openDiscussion(note);
                        else askText(R.string.cloud_edit_annotation, CloudGroups.NOTE_LIMIT, text,
                                edited -> note.getRef().child("text").setValue(edited, this::writeResult));
                    }).show();
        });
        list.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void openDiscussion(DataSnapshot note) {
        startActivity(CloudGroups.address(new Intent(this, CloudGroupActivity.class), room)
                .putExtra(CloudGroups.ARTICLE, articleId).putExtra(CloudGroups.ANNOTATION, note.getKey()));
    }
}
