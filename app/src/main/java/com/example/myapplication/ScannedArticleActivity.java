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
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.snackbar.Snackbar;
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
    private String articleTitle;
    private String articleAuthor;
    private boolean actionsReady;
    private boolean truthReady;
    private ArticleTag articleTag;
    private boolean showingVotes;
    private DataSnapshot continuationParts;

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

        // The cover picture lives in its own node so story lists stay light.
        room.child("images").child(articleId).get().addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed() || !task.isSuccessful() || task.getResult() == null) return;
            android.graphics.Bitmap cover = Covers.decode(task.getResult().getValue(String.class));
            if (cover == null) return;
            android.widget.ImageView view = findViewById(R.id.scannedCover);
            view.setImageBitmap(cover);
            view.setVisibility(View.VISIBLE);
        });

        watch(room.child("articles").child(articleId), snapshot -> {
            TextView heading = findViewById(R.id.scannedHeading);
            String title = snapshot.child("title").getValue(String.class);
            heading.setText(title == null ? getString(R.string.cloud_article_loading) : title);
            TextView where = findViewById(R.id.scannedLocation);
            String location = snapshot.child("location").getValue(String.class);
            ArticleTag tag = ArticleTag.find(snapshot.child("tag").getValue(String.class));
            String meta = (tag == null ? "" : tag.display(this))
                    + (location == null || location.isEmpty() ? ""
                    : (tag == null ? "" : " · ") + getString(R.string.article_posted_from, location));
            where.setVisibility(meta.isEmpty() ? View.GONE : View.VISIBLE);
            where.setText(meta);
            articleTitle = title;
            articleAuthor = snapshot.child("author").getValue(String.class);
            articleTag = tag;
            setUpReaderActions();
            setUpTruth();
            if (continuationParts != null) renderContinuations(continuationParts);
            articleText = snapshot.child("text").getValue(String.class);
            renderNotes();
        });
        DatabaseReference parts = room.child("continuations").child(articleId);
        watch(parts, snapshot -> {
            continuationParts = snapshot;
            renderContinuations(snapshot);
        });
        findViewById(R.id.continueStory).setOnClickListener(view ->
                askText(R.string.continue_story, 2000, "", text ->
                        parts.push().setValue(CloudGroups.entry(currentUid, text), this::writeResult)));
        annotations = room.child("annotations").child(articleId);
        watch(annotations, snapshot -> {
            notes = snapshot;
            renderNotes();
        });
    }

    @Override
    protected void namesChanged() {
        if (continuationParts != null) renderContinuations(continuationParts);
        if (articleText != null) renderNotes();
    }

    /** Beneath stories can be continued by anyone in the group; other tags hide the section. */
    private void renderContinuations(DataSnapshot parts) {
        View section = findViewById(R.id.continuationSection);
        boolean open = articleTag != null && articleTag.beneath;
        section.setVisibility(open ? View.VISIBLE : View.GONE);
        if (!open) return;
        LinearLayout list = findViewById(R.id.continuationList);
        list.removeAllViews();
        if (!parts.hasChildren()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.continuations_empty);
            list.addView(empty);
            return;
        }
        for (DataSnapshot part : parts.getChildren()) {
            String text = part.child("text").getValue(String.class);
            if (text == null) continue;
            TextView view = new TextView(this);
            view.setText(text + "\n— " + sender(part));
            view.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
            view.setPadding(0, 16, 0, 0);
            list.addView(view);
        }
    }

    /** The same Interested / Not interested and Share choices a news article has. */
    private void setUpReaderActions() {
        if (actionsReady || articleAuthor == null) return;
        actionsReady = true;
        boolean own = articleAuthor.equals(currentUid);
        String key = "discuss:" + articleId;
        // Interested taps are kept per author, so a profile can add them up (see articleLikes in the rules).
        DatabaseReference likes = CloudGroups.root().child("articleLikes").child(articleAuthor).child(articleId);
        TextView count = findViewById(R.id.scannedLikes);
        watch(likes, snapshot -> {
            long total = snapshot.getChildrenCount();
            count.setText(getResources().getQuantityString(R.plurals.article_interested_count, (int) total, (int) total));
        });
        MaterialButtonToggleGroup feedback = findViewById(R.id.scannedFeedback);
        NewsRecommendations recommendations = new NewsRecommendations(this, currentUid);
        if (own) {
            feedback.setVisibility(View.GONE);
        } else {
            int saved = recommendations.feedbackFor(key);
            if (saved > 0) feedback.check(R.id.scannedInterested);
            else if (saved < 0) feedback.check(R.id.scannedNotInterested);
            feedback.addOnButtonCheckedListener((group, buttonId, isChecked) -> {
                int checked = group.getCheckedButtonId();
                if (!isChecked && checked != View.NO_ID) return;
                int value = checked == R.id.scannedInterested ? 1 : checked == R.id.scannedNotInterested ? -1 : 0;
                String text = articleText == null ? "" : articleText.substring(0, Math.min(300, articleText.length()));
                recommendations.feedback(key, articleTitle, text, value);
                if (value > 0) likes.child(currentUid).setValue(true, this::writeResult);
                else likes.child(currentUid).removeValue(this::writeResult);
                Snackbar.make(findViewById(R.id.main), value > 0 ? R.string.news_feedback_more
                        : value < 0 ? R.string.news_feedback_less : R.string.news_feedback_cleared,
                        Snackbar.LENGTH_SHORT).show();
            });
        }
        findViewById(R.id.scannedShare).setOnClickListener(view -> {
            String text = articleText == null ? "" : articleText;
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, articleTitle)
                    .putExtra(Intent.EXTRA_TEXT, articleTitle + "\n\n" + text), null));
        });
    }

    /** Readers of any article except Daily life say whether they believe it; the tally shows to everyone. */
    private void setUpTruth() {
        if (truthReady || articleAuthor == null || articleTag == null
                || !articleTag.canRateCredibility()) return;
        truthReady = true;
        findViewById(R.id.scannedTruthSection).setVisibility(View.VISIBLE);
        boolean own = articleAuthor.equals(currentUid);
        boolean fiction = articleTag.beneath;
        if (fiction) {
            ((TextView) findViewById(R.id.scannedTruthPrompt)).setText(R.string.truth_prompt_beneath);
            ((MaterialButton) findViewById(R.id.truthTrue)).setText(R.string.truth_believe);
            ((MaterialButton) findViewById(R.id.truthUnsure)).setText(R.string.truth_maybe);
            ((MaterialButton) findViewById(R.id.truthFalse)).setText(R.string.truth_disbelieve);
        }
        DatabaseReference votes = CloudGroups.root().child("articleTruth").child(articleAuthor).child(articleId);
        MaterialButtonToggleGroup group = findViewById(R.id.scannedTruth);
        TextView summary = findViewById(R.id.scannedTruthSummary);
        if (own) {
            group.setVisibility(View.GONE);
            ((TextView) findViewById(R.id.scannedTruthPrompt)).setText(R.string.truth_own);
        } else {
            group.addOnButtonCheckedListener((buttons, buttonId, isChecked) -> {
                if (showingVotes) return;
                int checked = buttons.getCheckedButtonId();
                if (!isChecked && checked != View.NO_ID) return;
                if (checked == View.NO_ID) {
                    votes.child(currentUid).removeValue(this::writeResult);
                } else {
                    String vote = checked == R.id.truthTrue ? "true" : checked == R.id.truthFalse ? "false" : "unsure";
                    votes.child(currentUid).setValue(vote, this::writeResult);
                }
            });
        }
        watch(votes, snapshot -> {
            int yes = 0, no = 0, unsure = 0;
            for (DataSnapshot vote : snapshot.getChildren()) {
                String value = vote.getValue(String.class);
                if ("true".equals(value)) yes++;
                else if ("false".equals(value)) no++;
                else if ("unsure".equals(value)) unsure++;
            }
            if (yes + no + unsure == 0) {
                summary.setText(R.string.truth_none);
            } else if (yes + no == 0) {
                summary.setText(getString(R.string.truth_only_unsure, unsure));
            } else {
                summary.setText(getString(fiction ? R.string.truth_summary_beneath : R.string.truth_summary, Math.round(100f * yes / (yes + no)), yes, no, unsure));
            }
            if (!own) {
                // Show this reader's own vote, without writing it back.
                String mine = snapshot.child(currentUid).getValue(String.class);
                showingVotes = true;
                group.clearChecked();
                if ("true".equals(mine)) group.check(R.id.truthTrue);
                else if ("false".equals(mine)) group.check(R.id.truthFalse);
                else if ("unsure".equals(mine)) group.check(R.id.truthUnsure);
                showingVotes = false;
            }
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
