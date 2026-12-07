package com.example.myapplication;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Word Weave: pick a few words from the article, in the order you like, to make one interesting sentence.
 * Picks must be spread out so a ready-made run of the article does not count. The GM scores the sentence.
 */
final class Weave {
    static final int PICKS = 5;
    /** Two picks must be at least this many words apart in the text, so at least two words lie between them. */
    static final int MIN_GAP = 3;
    static final int PASSAGE_WORDS = 110;

    private Weave() {}

    static final class Judgement {
        final int score;
        final String comment;

        Judgement(int score, String comment) {
            this.score = score;
            this.comment = comment;
        }
    }

    /** True when the word at {@code index} is far enough from every word already picked. */
    static boolean farEnough(List<Integer> picked, int index) {
        for (int other : picked) if (Math.abs(other - index) < MIN_GAP) return false;
        return true;
    }

    /** The sentence in the order the player picked, with outer punctuation trimmed from each word. */
    static String sentence(List<String> words, List<Integer> order) {
        StringBuilder out = new StringBuilder();
        for (int index : order) {
            String word = words.get(index).replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$", "");
            if (out.length() > 0) out.append(' ');
            out.append(word);
        }
        return out.toString();
    }

    /** The article's opening, cut back to a full sentence when it is long, or the headline and summary if the page gave nothing. */
    static List<String> passage(String article, String headline, String summary) {
        List<String> words = Puzzle.tokens(article == null ? "" : article);
        if (words.size() < 30) {
            String text = (headline == null ? "" : headline.trim());
            if (summary != null && !summary.trim().isEmpty()) text += (text.endsWith(".") ? " " : ". ") + summary.trim();
            words = Puzzle.tokens(text);
        }
        if (words.size() > PASSAGE_WORDS) {
            words = new ArrayList<>(words.subList(0, PASSAGE_WORDS));
            for (int i = words.size() - 1; i >= 60; i--) {
                if (words.get(i).matches(".*[.!?][\"')]*$")) {
                    words = new ArrayList<>(words.subList(0, i + 1));
                    break;
                }
            }
        }
        return words;
    }

    static String request(String headline, String sentence) {
        return "## Story\n- Headline: " + headline.replaceAll("\\s+", " ").trim() + "\n## Player sentence\n- Words: "
                + PICKS + "\n- Sentence: " + sentence + "\n";
    }

    /** Reads the GM's JSON verdict. Null when it is not a score. */
    static Judgement parse(String reply) {
        if (reply == null) return null;
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            JSONObject json = new JSONObject(reply.substring(start, end + 1));
            int score = Math.max(0, Math.min(100, json.getInt("score")));
            String comment = json.optString("comment", "").trim();
            return new Judgement(score, comment.length() > 160 ? comment.substring(0, 160) : comment);
        } catch (JSONException e) {
            return null;
        }
    }

    /** Used when no GM is reachable: rewards varied, weightier words, capped well below what a human-like judge gives. */
    static Judgement offline(String sentence) {
        String[] words = sentence.split("\\s+");
        Set<Integer> lengths = new java.util.HashSet<>();
        int content = 0;
        for (String word : words) {
            String w = Puzzle.normalize(word);
            lengths.add(w.length());
            if (w.length() >= 5) content++;
        }
        int score = Math.min(60, 15 + 9 * content + 3 * lengths.size());
        return new Judgement(score, "The GM is away, so the Weight scored this by the weight of your words alone.");
    }
}
