package com.example.myapplication;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Builds what the AI is told: the system prompt with today's articles, and the first request. */
final class DigestPrompt {
    /** Keeps the prompt small and the digest focused. */
    static final int MAX_ARTICLES = 15;
    static final int MAX_DESCRIPTION_CHARS = 280;

    private DigestPrompt() { }

    /**
     * Drops empty, removed and duplicate articles, removes a publisher repeated at the end of
     * a title, and keeps the first {@link #MAX_ARTICLES}.
     */
    static List<NewsItem> clean(List<NewsItem> items) {
        List<NewsItem> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (NewsItem item : items) {
            if (item == null || isBlank(item.title) || "[Removed]".equalsIgnoreCase(item.title.trim())) {
                continue;
            }
            NewsItem tidy = item.withTitle(withoutSourceSuffix(item.title.trim(), item.source));
            // Syndicated stories repeat the same headline, only differing in punctuation
            String key = tidy.title.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "");
            if (!seen.add(key)) {
                continue;
            }
            result.add(tidy);
            if (result.size() == MAX_ARTICLES) {
                break;
            }
        }
        return result;
    }

    private static final String[] TITLE_SEPARATORS = {" - ", " | ", " \u2014 ", " \u2013 "};

    /**
     * NewsAPI headlines usually end with the publisher, as in "Team wins the cup - ESPN". The
     * digest shows the source separately, so a repeated publisher at the end is dropped. It
     * also handles "9to5Google" against a source named "9to5google.com", and a tail such as
     * "ABC News - Breaking News, Latest News and Videos".
     */
    static String withoutSourceSuffix(String title, String source) {
        if (title == null || source == null || source.trim().isEmpty()) {
            return title;
        }
        String name = source.trim();
        String looseName = loose(name);
        // Try the last separator first, then work backwards through earlier ones
        for (int end = title.length(); end > 0; ) {
            int bestIndex = -1;
            int bestLength = 0;
            for (String separator : TITLE_SEPARATORS) {
                int index = title.lastIndexOf(separator, end - 1);
                if (index > bestIndex) {
                    bestIndex = index;
                    bestLength = separator.length();
                }
            }
            if (bestIndex <= 0) {
                break;
            }
            String suffix = title.substring(bestIndex + bestLength).trim();
            if (loose(suffix).equals(looseName) || startsWithNameThenSeparator(suffix, name)) {
                return title.substring(0, bestIndex).trim();
            }
            end = bestIndex;
        }
        return title;
    }

    private static boolean startsWithNameThenSeparator(String suffix, String name) {
        for (String separator : TITLE_SEPARATORS) {
            String prefix = name + separator;
            if (suffix.regionMatches(true, 0, prefix, 0, prefix.length())) {
                return true;
            }
        }
        return false;
    }

    /** Lower-case letters and digits only, without a trailing ".com" style domain ending. */
    private static String loose(String text) {
        String withoutDomain = text.trim().replaceAll("(?i)\\.(com|net|org|co|io|tv|news)(\\.[a-z]{2})?$", "");
        return withoutDomain.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "");
    }

    /**
     * @param topicName English name of the topic, for example "sports"
     * @param language  English name of the language to answer in, for example "Chinese"
     * @param items     already cleaned; their order gives the [n] numbers the AI cites
     */
    static String systemPrompt(String topicName, String language, List<NewsItem> items) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are the news digest assistant inside the Discuss app. ")
                .append("Below are today's ").append(topicName)
                .append(" articles that the app has received, numbered [1] to [")
                .append(items.size()).append("]. Work only from these articles: do not add outside ")
                .append("facts, and say so when they do not answer a question.\n\n")
                .append("When asked for a digest, write 4 to 6 bullet points covering the most ")
                .append("important developments. Group related articles, lead with the biggest ")
                .append("story, use one or two sentences per bullet, and cite the supporting ")
                .append("article numbers like [2][5]. Keep the whole digest under 200 words.\n")
                .append("For follow-up questions, answer briefly and cite article numbers.\n")
                .append("Reply in ").append(language).append(" unless the user writes in another ")
                .append("language. Use plain text with simple '-' bullets, and **bold** only for ")
                .append("short key phrases.\n\n")
                .append("Articles:\n");
        for (int i = 0; i < items.size(); i++) {
            NewsItem item = items.get(i);
            prompt.append('[').append(i + 1).append("] ").append(oneLine(item.title));
            if (!isBlank(item.source)) {
                prompt.append(" — ").append(oneLine(item.source));
            }
            if (item.publishedAt != null && item.publishedAt.length() >= 10) {
                prompt.append(", ").append(item.publishedAt, 0, 10);
            }
            prompt.append('\n');
            if (!isBlank(item.description)) {
                prompt.append("    ").append(truncate(oneLine(item.description), MAX_DESCRIPTION_CHARS))
                        .append('\n');
            }
        }
        return prompt.toString();
    }

    /** The user message that asks for the first digest of a topic. */
    static String initialRequest(String topicName) {
        return "Give me today's digest of the " + topicName + " news.";
    }

    static String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }

    static String truncate(String text, int maxChars) {
        return text.length() <= maxChars ? text : text.substring(0, maxChars - 1).trim() + "…";
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
