package com.example.myapplication;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageButton;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The AI news assistant: pick a topic to get a digest of today's headlines, then ask follow-up
 * questions. It needs no per-user data and is only reachable from the signed-in browse screen
 * (the activity is not exported), so it does not extend SignedInActivity.
 */
public class NewsDigestActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_news_digest);
        ScreenInsets.apply(findViewById(R.id.main));

        NewsDigestViewModel model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return (T) new NewsDigestViewModel(new News_Fetcher(), DeepSeekClient.fromBuildConfig(),
                        Locale.getDefault().getDisplayLanguage(Locale.ENGLISH));
            }
        }).get(NewsDigestViewModel.class);

        RecyclerView messages = findViewById(R.id.digestMessages);
        DigestAdapter adapter = new DigestAdapter();
        messages.setAdapter(adapter);

        ChipGroup topics = findViewById(R.id.digestTopics);
        List<Chip> chips = new ArrayList<>();
        for (NewsTopic topic : NewsTopic.ALL) {
            Chip chip = new Chip(this);
            chip.setText(getString(R.string.digest_topic_chip, topic.emoji, getString(topic.labelRes)));
            chip.setOnClickListener(view -> model.selectTopic(topic));
            topics.addView(chip);
            chips.add(chip);
        }

        EditText question = findViewById(R.id.digestQuestion);
        ImageButton send = findViewById(R.id.digestSend);
        send.setOnClickListener(view -> {
            String text = question.getText().toString();
            if (text.trim().isEmpty()) return;
            question.setText("");
            model.ask(text);
        });

        model.getEntries().observe(this, entries ->
                adapter.submitList(entries, () -> scrollToNewest(messages, entries)));
        model.getBusy().observe(this, busy -> {
            for (Chip chip : chips) chip.setEnabled(!busy);
            send.setEnabled(!busy);
            send.setAlpha(busy ? 0.4f : 1f);
        });
    }

    /** Keeps the start of a new reply in view instead of jumping past it to its sources. */
    private static void scrollToNewest(RecyclerView messages, List<DigestEntry> entries) {
        int last = entries.size() - 1;
        if (last < 0) return;
        LinearLayoutManager layout = (LinearLayoutManager) messages.getLayoutManager();
        if (layout == null) return;
        DigestEntry.Type type = entries.get(last).type;
        if (type == DigestEntry.Type.SOURCES && last > 0) {
            layout.scrollToPositionWithOffset(last - 1, 0);
        } else if (type == DigestEntry.Type.ASSISTANT) {
            layout.scrollToPositionWithOffset(last, 0);
        } else {
            messages.scrollToPosition(last);
        }
    }
}
