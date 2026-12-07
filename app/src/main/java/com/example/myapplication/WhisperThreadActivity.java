package com.example.myapplication;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Everything readers have whispered beneath one real news story, with a box to add your own. */
public class WhisperThreadActivity extends CloudActivity {
    static final String EXTRA_URL = "whisper_url";
    static final String EXTRA_TITLE = "whisper_title";

    private String url;
    private String headline;
    private DataSnapshot whispers;
    private DataSnapshot votes;
    private LinearLayout list;
    private TextView empty;

    static Intent intent(android.content.Context context, String url, String title) {
        return new Intent(context, WhisperThreadActivity.class).putExtra(EXTRA_URL, url).putExtra(EXTRA_TITLE, title);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (isFinishing()) return;
        url = getIntent().getStringExtra(EXTRA_URL);
        headline = getIntent().getStringExtra(EXTRA_TITLE);
        if (url == null || headline == null || headline.trim().isEmpty()) headline = url;
        if (url == null) {
            finish();
            return;
        }
        ScreenLayout.showPage(this, R.layout.activity_whisper_thread, getString(R.string.whisper_title));
        ((TextView) findViewById(R.id.whisperHeadline)).setText(headline);
        list = findViewById(R.id.whisperList);
        empty = findViewById(R.id.whisperEmpty);
        findViewById(R.id.whisperRead).setOnClickListener(view -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (android.content.ActivityNotFoundException e) {
                showMessage(getString(R.string.article_unavailable));
            }
        });

        MaterialButtonToggleGroup kind = findViewById(R.id.whisperKind);
        kind.check(R.id.kindEarnest);
        TextInputEditText input = findViewById(R.id.whisperInput);
        findViewById(R.id.whisperPost).setOnClickListener(view -> {
            String text = input.getText() == null ? "" : input.getText().toString().trim();
            if (text.isEmpty()) {
                input.setError(getString(R.string.cloud_required));
                return;
            }
            String type = kind.getCheckedButtonId() == R.id.kindTroll ? Whispers.TROLL : Whispers.EARNEST;
            Whispers.root().push().setValue(Whispers.entry(currentUid, url, headline, type, text), this::writeResult);
            input.setText("");
        });

        watch(Whispers.root().orderByChild("newsKey").equalTo(Whispers.key(url)), snapshot -> {
            whispers = snapshot;
            render();
        });
        watch(com.google.firebase.database.FirebaseDatabase.getInstance().getReference("whisperVotes"), snapshot -> {
            votes = snapshot;
            render();
        });
    }

    @Override
    protected void namesChanged() {
        render();
    }

    private void render() {
        if (whispers == null || list == null) return;
        List<DataSnapshot> items = new ArrayList<>();
        for (DataSnapshot item : whispers.getChildren()) items.add(item);
        // Newest first.
        Collections.sort(items, (a, b) -> Long.compare(timeOf(b), timeOf(a)));
        list.removeAllViews();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        for (DataSnapshot item : items) list.addView(card(item));
    }

    private static long timeOf(DataSnapshot item) {
        Long created = item.child("createdAt").getValue(Long.class);
        return created == null ? 0 : created;
    }

    private View card(DataSnapshot item) {
        View card = getLayoutInflater().inflate(R.layout.item_whisper, list, false);
        String id = item.getKey();
        String author = item.child("author").getValue(String.class);
        boolean own = currentUid.equals(author);
        boolean troll = Whispers.TROLL.equals(item.child("kind").getValue(String.class));
        long created = timeOf(item);
        long now = System.currentTimeMillis();
        // The server clock can run slightly ahead of this phone; never show "in 0 min."
        CharSequence ago = created == 0 ? "" : DateUtils.getRelativeTimeSpanString(Math.min(created, now),
                now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE);
        ((TextView) card.findViewById(R.id.whisperMeta)).setText(getString(R.string.whisper_by,
                getString(troll ? R.string.whisper_kind_troll : R.string.whisper_kind_earnest).toUpperCase(),
                sender(item) + (ago.length() == 0 ? "" : " · " + ago)));
        ((TextView) card.findViewById(R.id.whisperText)).setText(item.child("text").getValue(String.class));

        int believe = 0, doubt = 0;
        String mine = null;
        if (votes != null) {
            for (DataSnapshot vote : votes.child(id).getChildren()) {
                String value = vote.getValue(String.class);
                if ("believe".equals(value)) believe++;
                else if ("doubt".equals(value)) doubt++;
                if (currentUid.equals(vote.getKey())) mine = value;
            }
        }
        ((TextView) card.findViewById(R.id.whisperTally)).setText(getString(R.string.whisper_tally, believe, doubt));

        MaterialButtonToggleGroup group = card.findViewById(R.id.whisperVote);
        if (own) {
            group.setVisibility(View.GONE);
            MaterialButton delete = card.findViewById(R.id.whisperDelete);
            delete.setVisibility(View.VISIBLE);
            delete.setOnClickListener(view -> Whispers.root().child(id).removeValue(this::writeResult));
        } else {
            if ("believe".equals(mine)) group.check(R.id.voteBelieve);
            else if ("doubt".equals(mine)) group.check(R.id.voteDoubt);
            group.addOnButtonCheckedListener((buttons, buttonId, isChecked) -> {
                int checked = buttons.getCheckedButtonId();
                if (!isChecked && checked != View.NO_ID) return;
                if (checked == View.NO_ID) {
                    Whispers.votes(id).child(currentUid).removeValue(this::writeResult);
                } else {
                    Whispers.votes(id).child(currentUid)
                            .setValue(checked == R.id.voteBelieve ? "believe" : "doubt", this::writeResult);
                }
            });
        }
        return card;
    }
}
