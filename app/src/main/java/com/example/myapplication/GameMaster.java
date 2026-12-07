package com.example.myapplication;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Game Master: turns a real news story into a {@link Puzzle}. When an {@link AiClient} is configured
 * (DeepSeek) the AI writes it, following the Markdown rules in assets/gm_rules.md; if there is no key,
 * the call fails, or the reply breaks the rules, a built-in generator makes a plainer puzzle instead,
 * so a story always has one.
 */
final class GameMaster {
    interface Callback {
        /** May be called on a background thread. Null when the story is too short for a puzzle. */
        void onPuzzle(Puzzle puzzle);
    }

    private final AiClient ai;
    private final String rules;

    GameMaster(AiClient ai, String rules) {
        this.ai = ai;
        this.rules = rules == null ? "" : rules;
    }

    void puzzleFor(String id, String headline, String source, String summary, String article, int weight, Callback callback) {
        if (ai == null || !ai.isConfigured() || rules.isEmpty()) {
            callback.onPuzzle(offline(id, headline, summary, article, weight));
            return;
        }
        List<AiMessage> messages = new ArrayList<>();
        messages.add(AiMessage.system(rules));
        messages.add(AiMessage.user(request(headline, source, summary, article, weight)));
        ai.chat(messages, new AiClient.Callback() {
            @Override
            public void onReply(String text) {
                Puzzle puzzle = Puzzle.parse(id, text);
                callback.onPuzzle(puzzle != null ? puzzle : offline(id, headline, summary, article, weight));
            }

            @Override
            public void onError(AiException error) {
                callback.onPuzzle(offline(id, headline, summary, article, weight));
            }
        });
    }

    /** The Markdown the GM reads: what the story says and how hard the Weight is pushing. */
    static String request(String headline, String source, String summary, String article, int weight) {
        String text = oneLine(article);
        if (text.length() > MAX_ARTICLE_CHARS) text = text.substring(0, MAX_ARTICLE_CHARS);
        return "## Story\n- Headline: " + oneLine(headline) + "\n- Source: " + oneLine(source)
                + "\n- Summary: " + oneLine(summary) + (text.isEmpty() ? "" : "\n- Article text: " + text)
                + "\n## Player\n- Weight: " + weight + "\n";
    }

    static final int MAX_ARTICLE_CHARS = 1800;
    private static final int PASSAGE_WORDS = 70;

    /**
     * The article paragraphs worth showing: long enough to be prose, without cookie and sign-up boilerplate,
     * joined up to {@link #MAX_ARTICLE_CHARS}.
     */
    static String articleText(List<String> paragraphs) {
        StringBuilder out = new StringBuilder();
        for (String paragraph : paragraphs) {
            String p = oneLine(paragraph);
            String lower = p.toLowerCase(java.util.Locale.ROOT);
            if (p.length() < 60 || lower.contains("cookie") || lower.contains("subscribe") || lower.contains("sign up")
                    || lower.contains("newsletter") || lower.contains("all rights reserved")) continue;
            if (out.length() > 0) out.append(' ');
            out.append(p);
            if (out.length() >= MAX_ARTICLE_CHARS) break;
        }
        return out.length() > MAX_ARTICLE_CHARS ? out.substring(0, MAX_ARTICLE_CHARS) : out.toString();
    }

    private static String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "the", "and", "for", "that", "with", "this", "from", "have", "has", "had", "was", "were", "are", "but", "not",
            "its", "his", "her", "their", "they", "will", "would", "could", "should", "about", "after", "before", "into",
            "over", "than", "then", "there", "when", "where", "which", "while", "been", "being", "also", "more", "most",
            "said", "says", "just", "what", "who", "how", "why", "can", "you", "your", "our", "out", "all", "new"));

    /** A plain puzzle: pick the words that carry the news. Deterministic for a story, harder as the Weight grows. */
    static Puzzle offline(String id, String headline, String summary, String article, int weight) {
        String text = oneLine(article);
        if (Puzzle.tokens(text).size() < 20) {
            text = oneLine(headline);
            String body = oneLine(summary);
            if (!body.isEmpty()) text = text + (text.endsWith(".") ? " " : ". ") + body;
        }
        List<String> words = Puzzle.tokens(text);
        // Show the opening of the article, cut back to the last full sentence when there is one.
        if (words.size() > PASSAGE_WORDS) {
            words = new ArrayList<>(words.subList(0, PASSAGE_WORDS));
            for (int i = words.size() - 1; i >= 20; i--) {
                if (words.get(i).matches(".*[.!?][\"')]*$")) {
                    words = new ArrayList<>(words.subList(0, i + 1));
                    break;
                }
            }
        }
        if (words.size() < 8) return null;
        Expedition.Tier tier = weight < 25 ? Expedition.Tier.C : weight < 50 ? Expedition.Tier.B
                : weight < 75 ? Expedition.Tier.A : Expedition.Tier.S;
        int count = tier == Expedition.Tier.C ? 2 : tier == Expedition.Tier.S ? 4 : 3;
        // The offline puzzle must have exactly one right answer, so it asks for the longest words,
        // using only words that appear once and stopping before a tie.
        java.util.Map<String, Integer> times = new java.util.HashMap<>();
        for (String word : words) times.merge(Puzzle.normalize(word), 1, Integer::sum);
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            String word = Puzzle.normalize(words.get(i));
            if (times.get(word) == 1 && !word.matches("\\d+")) candidates.add(i);
        }
        final List<String> shown = words;
        candidates.sort((x, y) -> Puzzle.normalize(shown.get(y)).length() - Puzzle.normalize(shown.get(x)).length());
        int n = Math.min(count, candidates.size() - 1);
        while (n >= 1 && Puzzle.normalize(words.get(candidates.get(n - 1))).length()
                == Puzzle.normalize(words.get(candidates.get(n))).length()) n--;
        if (n < 1) return null;
        Set<Integer> answer = new HashSet<>(candidates.subList(0, n));
        String question = "The Weight scrambles the story. Pick the " + n + " longest word" + (n == 1 ? "" : "s") + ".";
        return new Puzzle(id, tier, question, words, answer,
                "Count the letters. Words that appear twice do not count.",
                "The Weight pushed back, but the story held. Someone, somewhere, meant for you to read it.");
    }
}
