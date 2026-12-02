package com.example.myapplication;

import java.util.List;

/**
 * A plain digest made without AI: the top headlines with the first sentence of each. Used while
 * no DeepSeek key is set, and when the AI service fails, so the user still gets something.
 */
final class OfflineDigest {
    static final int MAX_ITEMS = 6;
    private static final int MAX_SENTENCE_CHARS = 160;

    private OfflineDigest() { }

    /** Markdown understood by {@link SimpleMarkdown}. Article numbers match the sources list. */
    static String summarize(List<NewsItem> items) {
        StringBuilder digest = new StringBuilder();
        int count = Math.min(MAX_ITEMS, items.size());
        for (int i = 0; i < count; i++) {
            NewsItem item = items.get(i);
            if (i > 0) {
                digest.append('\n');
            }
            digest.append("- **").append(plain(item.title)).append("**");
            String source = plain(item.source);
            if (!source.isEmpty()) {
                digest.append(" — ").append(source);
            }
            digest.append(" [").append(i + 1).append(']');
            String sentence = firstSentence(plain(item.description));
            if (!sentence.isEmpty()) {
                digest.append("\n  ").append(sentence);
            }
        }
        return digest.toString();
    }

    /** One line of text without Markdown markers that would confuse the renderer. */
    private static String plain(String text) {
        return DigestPrompt.oneLine(text).replace("*", "");
    }

    static String firstSentence(String text) {
        if (text.isEmpty()) {
            return "";
        }
        for (int i = 0; i < text.length() - 1; i++) {
            char c = text.charAt(i);
            if ((c == '.' || c == '!' || c == '?') && text.charAt(i + 1) == ' ') {
                return DigestPrompt.truncate(text.substring(0, i + 1), MAX_SENTENCE_CHARS);
            }
        }
        return DigestPrompt.truncate(text, MAX_SENTENCE_CHARS);
    }
}
