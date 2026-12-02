package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class NewsHubTest {
    private static final class Fake implements NewsProvider {
        final String id;
        final boolean configured;
        IOException error;
        List<NewsItem> items = Collections.singletonList(
                new NewsItem("t", "s", "d", "https://e.com/x", null, null));
        int calls;

        Fake(String id, boolean configured) {
            this.id = id;
            this.configured = configured;
        }

        @Override public String id() { return id; }
        @Override public String displayName() { return id.toUpperCase(); }
        @Override public boolean isConfigured() { return configured; }

        @Override
        public List<NewsItem> topHeadlines(String category, int count) throws IOException {
            calls++;
            if (error != null) throw error;
            return items;
        }

        @Override
        public List<NewsItem> search(String query, int count) throws IOException {
            return topHeadlines(query, count);
        }
    }

    private static final class MemoryStore implements NewsHub.Store {
        String saved;
        @Override public String load() { return saved; }
        @Override public void save(String choice) { saved = choice; }
    }

    @Test
    public void autoFallsThroughAFailingProvider() throws IOException {
        Fake a = new Fake("a", true);
        a.error = new IOException("quota");
        Fake b = new Fake("b", true);
        NewsHub hub = new NewsHub(Arrays.<NewsProvider>asList(a, b), new MemoryStore());
        assertEquals(1, hub.topHeadlines("sports", 5).size());
        assertEquals(1, a.calls);
        assertEquals(1, b.calls);
        assertEquals("B", hub.lastProviderName());
    }

    @Test
    public void autoSkipsProvidersWithoutAKey() throws IOException {
        Fake a = new Fake("a", false);
        Fake b = new Fake("b", true);
        NewsHub hub = new NewsHub(Arrays.<NewsProvider>asList(a, b), new MemoryStore());
        hub.search("x", 5);
        assertEquals(0, a.calls);
        assertEquals(1, b.calls);
    }

    @Test
    public void autoMovesOnWhenAProviderReturnsNothing() throws IOException {
        Fake a = new Fake("a", true);
        a.items = Collections.emptyList();
        Fake b = new Fake("b", true);
        NewsHub hub = new NewsHub(Arrays.<NewsProvider>asList(a, b), new MemoryStore());
        assertEquals(1, hub.topHeadlines("x", 5).size());
    }

    @Test
    public void emptyEverywhereIsEmptyNotAnError() throws IOException {
        Fake a = new Fake("a", true);
        a.items = Collections.emptyList();
        NewsHub hub = new NewsHub(Collections.<NewsProvider>singletonList(a), new MemoryStore());
        assertTrue(hub.topHeadlines("x", 5).isEmpty());
    }

    @Test
    public void aChosenProviderIsNotFallenBackFrom() {
        Fake a = new Fake("a", true);
        a.error = new IOException("quota");
        Fake b = new Fake("b", true);
        MemoryStore store = new MemoryStore();
        NewsHub hub = new NewsHub(Arrays.<NewsProvider>asList(a, b), store);
        hub.setChoice("a");
        assertEquals("a", store.saved);
        try {
            hub.topHeadlines("x", 5);
            fail();
        } catch (IOException e) {
            assertEquals("quota", e.getMessage());
        }
        assertEquals(0, b.calls);
    }

    @Test
    public void allFailingThrowsTheLastError() {
        Fake a = new Fake("a", true);
        a.error = new IOException("first");
        Fake b = new Fake("b", true);
        b.error = new IOException("second");
        NewsHub hub = new NewsHub(Arrays.<NewsProvider>asList(a, b), new MemoryStore());
        try {
            hub.topHeadlines("x", 5);
            fail();
        } catch (IOException e) {
            assertEquals("second", e.getMessage());
        }
    }

    @Test
    public void noKeysAtAllIsAMissingKeyError() throws IOException {
        NewsHub hub = new NewsHub(Collections.<NewsProvider>singletonList(new Fake("a", false)),
                new MemoryStore());
        try {
            hub.topHeadlines("x", 5);
            fail();
        } catch (NewsApiService.MissingKeyException expected) {
            // as intended
        }
    }

    @Test
    public void aSavedChoiceThatNoLongerExistsFallsBackToAuto() {
        MemoryStore store = new MemoryStore();
        store.saved = "gone";
        NewsHub hub = new NewsHub(new ArrayList<NewsProvider>(), store);
        assertEquals(NewsHub.AUTO, hub.choice());
    }
}
