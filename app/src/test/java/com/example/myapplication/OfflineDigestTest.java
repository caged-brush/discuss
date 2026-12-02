package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class OfflineDigestTest {
    private static NewsItem item(String title, String source, String description) {
        return new NewsItem(title, source, description, "https://example.com", null, null);
    }

    @Test
    public void listsHeadlinesWithSourceNumberAndFirstSentence() {
        String digest = OfflineDigest.summarize(Arrays.asList(
                item("Team wins the cup", "Daily News", "A late goal decided it. Fans celebrated."),
                item("Star signs new deal", null, null)));
        assertEquals("- **Team wins the cup** — Daily News [1]\n  A late goal decided it.\n"
                + "- **Star signs new deal** [2]", digest);
    }

    @Test
    public void showsAtMostSixArticles() {
        List<NewsItem> many = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            many.add(item("Headline " + i, "S", null));
        }
        String digest = OfflineDigest.summarize(many);
        assertEquals(OfflineDigest.MAX_ITEMS, digest.split("\n").length);
    }

    @Test
    public void stripsMarkdownMarkersFromArticleText() {
        String digest = OfflineDigest.summarize(Arrays.asList(
                item("Big **news** today", "S", "It *really* is big")));
        assertFalse(digest.contains("**news**"));
        assertEquals("- **Big news today** — S [1]\n  It really is big", digest);
    }

    @Test
    public void firstSentenceFallsBackToAShortenedText() {
        assertEquals("", OfflineDigest.firstSentence(""));
        assertEquals("No full stop here", OfflineDigest.firstSentence("No full stop here"));
        String longText = new String(new char[400]).replace('\0', 'x');
        assertEquals(160, OfflineDigest.firstSentence(longText).length());
    }
}
