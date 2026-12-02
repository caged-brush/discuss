package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import com.kwabenaberko.newsapilib.models.Article;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class NewsRecommendations {
    static final String[] TOPICS = {"Technology", "Business", "Science", "Health", "Sports", "World"};
    static final String QUERY = "technology OR business OR science OR health OR sports OR world";
    private static final List<String> TOPIC_WORDS = Arrays.asList(
            "technology software digital computing artificial intelligence devices cybersecurity smartphone",
            "business economics markets finance companies trade inflation banking stocks economy",
            "science research space climate astronomy physics biology experiment scientists",
            "health medicine healthcare wellness medical disease hospital fitness",
            "sports football soccer basketball hockey baseball tennis athletes tournament",
            "world international government elections politics global diplomacy conflict");
    private static final Set<String> COMMON = new HashSet<>(Arrays.asList(
            "about", "after", "again", "against", "because", "before", "being", "could", "first",
            "from", "have", "into", "just", "more", "most", "news", "only", "other", "over",
            "people", "said", "says", "some", "than", "that", "their", "them", "then", "there",
            "these", "they", "this", "through", "under", "very", "were", "what", "when",
            "where", "which", "while", "will", "with", "would", "year", "years"));
    private static final int HISTORY_LIMIT = 150;
    private static final long TWO_WEEKS = 14L * 24 * 60 * 60 * 1000;
    private final SharedPreferences preferences;

    NewsRecommendations(Context context, String uid) {
        preferences = context.getSharedPreferences("news_preferences_" + uid, Context.MODE_PRIVATE);
    }

    Set<String> interests() {
        return new HashSet<>(preferences.getStringSet("interests", Collections.emptySet()));
    }

    void setInterests(Set<String> interests) {
        preferences.edit().putStringSet("interests", new HashSet<>(interests)).apply();
    }

    void opened(String url, String title, String description) {
        record(url, title, description, null);
    }

    /** Returns the saved feedback for an article: 1 interested, -1 not interested, 0 none. */
    int feedbackFor(String url) {
        JSONObject signal = history().get(url);
        return signal == null ? 0 : Integer.signum(signal.optInt("feedback"));
    }

    void feedback(String url, String title, String description, int feedback) {
        record(url, title, description, feedback);
    }

    private void record(String url, String title, String description, Integer feedback) {
        LinkedHashMap<String, JSONObject> history = history();
        JSONObject previous = history.remove(url);
        try {
            JSONObject signal = new JSONObject();
            signal.put("url", url);
            signal.put("words", new JSONArray(words(title, description)));
            signal.put("time", System.currentTimeMillis());
            signal.put("feedback", feedback == null ? previous == null ? 0 : previous.optInt("feedback") : feedback);
            history.put(url, signal);
        } catch (JSONException exception) {
            return;
        }
        if (history.size() > HISTORY_LIMIT) {
            Iterator<String> oldest = history.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
        preferences.edit().putString("history", new JSONArray(history.values()).toString()).apply();
    }

    List<Article> rank(List<Article> articles) {
        Set<String> interests = interests();
        Map<String, Double> weights = new HashMap<>();
        for (int index = 0; index < TOPICS.length; index++) {
            if (!interests.contains(TOPICS[index])) continue;
            for (String keyword : TOPIC_WORDS.get(index).split(" ")) weights.merge(keyword, 2.0, Double::sum);
        }

        long now = System.currentTimeMillis();
        Map<String, JSONObject> history = history();
        for (JSONObject signal : history.values()) {
            double age = Math.max(0, now - signal.optLong("time")) / (double) TWO_WEEKS;
            double weight = (0.25 + 1.25 * signal.optInt("feedback")) / (1 + age);
            JSONArray keywords = signal.optJSONArray("words");
            if (keywords == null) continue;
            for (int index = 0; index < keywords.length(); index++) {
                weights.merge(keywords.optString(index), weight, Double::sum);
            }
        }

        List<Article> ranked = new ArrayList<>(articles);
        Map<String, Double> score = new HashMap<>();
        for (Article article : ranked) {
            JSONObject signal = history.get(article.getUrl());
            double value = 0;
            for (String keyword : words(article.getTitle(), article.getDescription())) {
                value += weights.getOrDefault(keyword, 0.0);
            }
            if (signal != null) {
                int feedback = signal.optInt("feedback");
                value += feedback < 0 ? -1000 : feedback > 0 ? 3 : -0.75;
            }
            score.put(article.getUrl(), value);
        }
        ranked.sort((first, second) -> Double.compare(score.get(second.getUrl()), score.get(first.getUrl())));
        return ranked;
    }

    private LinkedHashMap<String, JSONObject> history() {
        LinkedHashMap<String, JSONObject> history = new LinkedHashMap<>();
        try {
            JSONArray entries = new JSONArray(preferences.getString("history", "[]"));
            for (int index = 0; index < entries.length(); index++) {
                JSONObject entry = entries.optJSONObject(index);
                if (entry != null) history.put(entry.optString("url"), entry);
            }
        } catch (JSONException ignored) {
            // Start with an empty history if a saved value is unreadable.
        }
        return history;
    }

    private static Set<String> words(String title, String description) {
        String input = (title == null ? "" : title) + " " + (description == null ? "" : description);
        Set<String> words = new java.util.LinkedHashSet<>();
        for (String word : input.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
            if (word.length() >= 4 && !COMMON.contains(word)) words.add(word);
            if (words.size() == 60) break;
        }
        return words;
    }
}
