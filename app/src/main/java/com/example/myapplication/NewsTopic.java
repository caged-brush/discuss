package com.example.myapplication;

import androidx.annotation.StringRes;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** An area of interest the user can pick. The ids are NewsAPI's top-headlines categories. */
final class NewsTopic {
    /** NewsAPI category id, for example "sports". */
    final String category;
    /** English name used when talking to the AI, so prompts do not depend on the UI language. */
    final String promptName;
    @StringRes final int labelRes;
    final String emoji;

    private NewsTopic(String category, String promptName, int labelRes, String emoji) {
        this.category = category;
        this.promptName = promptName;
        this.labelRes = labelRes;
        this.emoji = emoji;
    }

    static final List<NewsTopic> ALL = Collections.unmodifiableList(Arrays.asList(
            new NewsTopic("general", "top stories", R.string.topic_general, "📰"),
            new NewsTopic("sports", "sports", R.string.topic_sports, "⚽"),
            new NewsTopic("technology", "technology", R.string.topic_technology, "💻"),
            new NewsTopic("business", "business", R.string.topic_business, "📈"),
            new NewsTopic("science", "science", R.string.topic_science, "🔬"),
            new NewsTopic("health", "health", R.string.topic_health, "🩺"),
            new NewsTopic("entertainment", "entertainment", R.string.topic_entertainment,
                    "🎬")));
}
