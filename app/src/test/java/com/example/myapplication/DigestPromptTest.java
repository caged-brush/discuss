package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DigestPromptTest {
    private static NewsItem item(String title, String source, String description, String publishedAt) {
        String id = title == null ? "untitled" : String.valueOf(title.hashCode());
        return new NewsItem(title, source, description, "https://example.com/" + id, null, publishedAt);
    }

    @Test
    public void cleanDropsEmptyRemovedAndDuplicateArticles() {
        List<NewsItem> cleaned = DigestPrompt.clean(Arrays.asList(
                item("Team wins the cup", "A", "d", null),
                null,
                item("  ", "B", "d", null),
                item("[Removed]", "C", "d", null),
                item(null, "D", "d", null),
                // Same headline apart from case and punctuation
                item("TEAM WINS THE CUP!", "E", "d", null),
                item("Star signs new deal", "F", "d", null)));
        assertEquals(2, cleaned.size());
        assertEquals("Team wins the cup", cleaned.get(0).title);
        assertEquals("Star signs new deal", cleaned.get(1).title);
    }

    @Test
    public void cleanRemovesTheRepeatedPublisherFromTitles() {
        List<NewsItem> cleaned = DigestPrompt.clean(Arrays.asList(
                item("Team wins the cup - Daily News", "Daily News", "d", null),
                // The same story under its clean title is then a duplicate
                item("Team wins the cup", "Other Wire", "d", null)));
        assertEquals(1, cleaned.size());
        assertEquals("Team wins the cup", cleaned.get(0).title);
        assertEquals("Daily News", cleaned.get(0).source);
    }

    @Test
    public void aRepeatedPublisherNameIsDroppedFromTheEndOfATitle() {
        assertEquals("Team wins the cup", DigestPrompt.withoutSourceSuffix("Team wins the cup - ESPN", "ESPN"));
        assertEquals("Team wins the cup", DigestPrompt.withoutSourceSuffix("Team wins the cup | espn", "ESPN"));
        // A different publisher, or a title that is only the publisher, stays as it is
        assertEquals("Team wins - Other Site", DigestPrompt.withoutSourceSuffix("Team wins - Other Site", "ESPN"));
        assertEquals("ESPN", DigestPrompt.withoutSourceSuffix("ESPN", "ESPN"));
        assertNull(DigestPrompt.withoutSourceSuffix(null, "ESPN"));
        assertEquals("Title - ESPN", DigestPrompt.withoutSourceSuffix("Title - ESPN", null));
        // The source may be written as a domain
        assertEquals("WhatsApp rolls out backup", DigestPrompt.withoutSourceSuffix(
                "WhatsApp rolls out backup - 9to5Google", "9to5google.com"));
        // The publisher may be followed by a tagline
        assertEquals("What parents need to know", DigestPrompt.withoutSourceSuffix(
                "What parents need to know - ABC News - Breaking News, Latest News and Videos", "ABC News"));
        // A dash inside the headline is not a publisher
        assertEquals("Apple - the company - launches a watch", DigestPrompt.withoutSourceSuffix(
                "Apple - the company - launches a watch", "Apple Insider"));
    }

    @Test
    public void cleanKeepsOrderAndCapsTheCount() {
        List<NewsItem> many = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            many.add(item("Headline number " + i, "S", "d", null));
        }
        List<NewsItem> cleaned = DigestPrompt.clean(many);
        assertEquals(DigestPrompt.MAX_ARTICLES, cleaned.size());
        assertEquals("Headline number 0", cleaned.get(0).title);
        assertEquals("Headline number " + (DigestPrompt.MAX_ARTICLES - 1),
                cleaned.get(DigestPrompt.MAX_ARTICLES - 1).title);
    }

    @Test
    public void systemPromptNumbersTheArticlesAndSetsTopicAndLanguage() {
        String prompt = DigestPrompt.systemPrompt("sports", "Chinese", Arrays.asList(
                item("Team wins the cup", "Daily News", "A late goal decided it.", "2026-11-18T09:30:00Z"),
                item("Star signs new deal", null, null, null)));
        assertTrue(prompt.contains("today's sports articles"));
        assertTrue(prompt.contains("numbered [1] to [2]"));
        assertTrue(prompt.contains("Reply in Chinese"));
        assertTrue(prompt.contains("[1] Team wins the cup — Daily News, 2026-11-18\n    A late goal decided it."));
        assertTrue(prompt.contains("[2] Star signs new deal\n"));
    }

    @Test
    public void longDescriptionsAreShortenedAndWhitespaceCollapsed() {
        StringBuilder text = new StringBuilder("Start\n\n  middle ");
        for (int i = 0; i < 100; i++) {
            text.append("word ");
        }
        String prompt = DigestPrompt.systemPrompt("sports", "English",
                Arrays.asList(item("Title", "S", text.toString(), null)));
        String line = prompt.substring(prompt.indexOf("    Start"));
        line = line.substring(0, line.indexOf('\n'));
        assertTrue(line.startsWith("    Start middle word"));
        assertTrue(line.endsWith("…"));
        assertTrue(line.length() <= 4 + DigestPrompt.MAX_DESCRIPTION_CHARS);
        assertFalse(line.contains("  middle"));
    }

    @Test
    public void initialRequestNamesTheTopic() {
        assertEquals("Give me today's digest of the sports news.", DigestPrompt.initialRequest("sports"));
    }
}
