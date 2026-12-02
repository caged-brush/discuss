package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.List;

/**
 * Checks each provider against a local server. The response bodies follow each service's
 * documented shape; they were written from the docs, not recorded from the live services.
 */
public class NewsProvidersTest {
    private TinyHttpServer server;

    @Before
    public void startServer() throws IOException {
        server = new TinyHttpServer();
    }

    @After
    public void stopServer() {
        server.close();
    }

    private String url() {
        return "http://127.0.0.1:" + server.port();
    }

    @Test
    public void gnewsParsesArticlesAndClampsToTen() throws IOException {
        server.responseBody = "{\"totalArticles\":1,\"articles\":[{\"title\":\"Cup final\","
                + "\"description\":\"A late goal.\",\"url\":\"https://e.com/a\","
                + "\"publishedAt\":\"2026-11-18T09:30:00Z\","
                + "\"source\":{\"name\":\"ESPN\",\"url\":\"https://espn.com\"}}]}";
        List<NewsItem> items = new NewsProviders.GNews(url(), "k1").topHeadlines("sports", 100);
        assertEquals(1, items.size());
        assertEquals("Cup final", items.get(0).title);
        assertEquals("ESPN", items.get(0).source);
        assertEquals("2026-11-18T09:30:00Z", items.get(0).publishedAt);
        assertTrue(server.lastPath, server.lastPath.contains("category=sports"));
        assertTrue(server.lastPath, server.lastPath.contains("max=10"));
        assertTrue(server.lastPath, server.lastPath.contains("apikey=k1"));
        assertEquals(NewsApiService.USER_AGENT, server.lastUserAgent);
    }

    @Test
    public void gnewsErrorsListTheirMessage() {
        server.status = 403;
        server.responseBody = "{\"errors\":[\"You have reached your request limit for today.\"]}";
        try {
            new NewsProviders.GNews(url(), "k1").search("a OR b", 10);
            fail();
        } catch (IOException e) {
            assertEquals("GNews HTTP 403: You have reached your request limit for today.", e.getMessage());
        }
    }

    @Test
    public void guardianMapsFieldsAndStripsHtml() throws IOException {
        server.responseBody = "{\"response\":{\"status\":\"ok\",\"results\":[{"
                + "\"webTitle\":\"Budget day\",\"webUrl\":\"https://theguardian.com/b\","
                + "\"webPublicationDate\":\"2026-11-18T07:00:00Z\","
                + "\"fields\":{\"trailText\":\"The <b>chancellor</b> &amp; her plan\",\"byline\":\"Jo Smith\"}}]}}";
        List<NewsItem> items = new NewsProviders.Guardian(url(), "g1").topHeadlines("sports", 20);
        assertEquals("The Guardian", items.get(0).source);
        assertEquals("The chancellor & her plan", items.get(0).description);
        assertEquals("Jo Smith", items.get(0).author);
        assertTrue(server.lastPath, server.lastPath.contains("section=sport"));
        assertTrue(server.lastPath, server.lastPath.contains("api-key=g1"));
    }

    @Test
    public void guardianErrorStatusInsideOkResponseIsAnError() {
        server.responseBody = "{\"response\":{\"status\":\"error\",\"message\":\"Invalid key\"}}";
        try {
            new NewsProviders.Guardian(url(), "g1").search("x", 5);
            fail();
        } catch (IOException e) {
            assertEquals("The Guardian: Invalid key", e.getMessage());
        }
    }

    @Test
    public void newsDataConvertsDatesAndMapsGeneralToTop() throws IOException {
        server.responseBody = "{\"status\":\"success\",\"results\":[{\"title\":\"Chip sale\","
                + "\"link\":\"https://e.com/c\",\"description\":null,\"creator\":[\"Ann\"],"
                + "\"pubDate\":\"2026-11-18 09:30:00\",\"source_name\":\"Wire\"}]}";
        List<NewsItem> items = new NewsProviders.NewsData(url(), "n1").topHeadlines("general", 50);
        assertEquals("2026-11-18T09:30:00Z", items.get(0).publishedAt);
        assertEquals("Ann", items.get(0).author);
        assertNull(items.get(0).description);
        assertTrue(server.lastPath, server.lastPath.contains("category=top"));
        assertTrue(server.lastPath, server.lastPath.contains("size=10"));
        assertTrue(server.lastPath, server.lastPath.contains("apikey=n1"));
    }

    @Test
    public void newsDataErrorBodyIsReported() {
        server.responseBody = "{\"status\":\"error\",\"results\":{\"message\":\"Rate limit\",\"code\":\"RateLimitExceeded\"}}";
        try {
            new NewsProviders.NewsData(url(), "n1").topHeadlines("sports", 10);
            fail();
        } catch (IOException e) {
            assertEquals("NewsData.io: Rate limit", e.getMessage());
        }
    }

    @Test
    public void currentsSendsKeyAsHeaderAndNamesSourceByHost() throws IOException {
        server.responseBody = "{\"status\":\"ok\",\"news\":[{\"title\":\"Storm\","
                + "\"description\":\"Rain.\",\"url\":\"https://www.weather.example/s\","
                + "\"author\":\"Sam\",\"published\":\"2026-11-18 09:30:00 +0000\"}]}";
        List<NewsItem> items = new NewsProviders.Currents(url(), "c1").search("a OR b", 10);
        assertEquals("c1", server.lastAuthorization);
        assertEquals("weather.example", items.get(0).source);
        assertEquals("2026-11-18T09:30:00Z", items.get(0).publishedAt);
        assertTrue(server.lastPath, server.lastPath.startsWith("/latest-news"));
        assertTrue(server.lastPath, !server.lastPath.contains("c1"));
    }

    @Test
    public void theNewsApiClampsToThreeAndTranslatesOr() throws IOException {
        server.responseBody = "{\"meta\":{\"found\":1},\"data\":[{\"title\":\"Chips\","
                + "\"description\":\"d\",\"url\":\"https://e.com/t\","
                + "\"published_at\":\"2026-11-18T09:30:00.000000Z\",\"source\":\"e.com\"}]}";
        List<NewsItem> items = new NewsProviders.TheNewsApi(url(), "t1").search("a OR b", 100);
        assertEquals("2026-11-18T09:30:00Z", items.get(0).publishedAt);
        assertEquals("e.com", items.get(0).source);
        assertTrue(server.lastPath, server.lastPath.contains("limit=3"));
        assertTrue(server.lastPath, server.lastPath.contains("search=a+%7C+b"));
        assertTrue(server.lastPath, server.lastPath.contains("api_token=t1"));
    }

    @Test
    public void theNewsApiMapsTechnologyCategory() throws IOException {
        server.responseBody = "{\"data\":[]}";
        new NewsProviders.TheNewsApi(url(), "t1").topHeadlines("technology", 3);
        assertTrue(server.lastPath, server.lastPath.contains("categories=tech"));
    }

    @Test
    public void everyProviderRefusesToRunWithoutAKey() throws IOException {
        NewsProvider[] all = {new NewsProviders.GNews(url(), " "), new NewsProviders.Guardian(url(), ""),
                new NewsProviders.NewsData(url(), null), new NewsProviders.Currents(url(), ""),
                new NewsProviders.TheNewsApi(url(), "")};
        for (NewsProvider provider : all) {
            assertTrue(provider.displayName(), !provider.isConfigured());
            try {
                provider.topHeadlines("general", 5);
                fail(provider.displayName());
            } catch (NewsApiService.MissingKeyException expected) {
                // as intended
            }
        }
        assertNull(server.lastPath);
    }

    @Test
    public void errorMessagesNeverContainTheKey() {
        server.status = 401;
        server.responseBody = "not json";
        try {
            new NewsProviders.GNews(url(), "super-secret").topHeadlines("general", 5);
            fail();
        } catch (IOException e) {
            assertTrue(e.getMessage(), !e.getMessage().contains("super-secret"));
        }
    }

    @Test
    public void isoUtcHandlesTheServiceDateStyles() {
        assertEquals("2026-11-18T09:30:00Z", HttpProvider.isoUtc("2026-11-18T10:30:00+01:00"));
        assertEquals("2026-11-18T09:30:00Z", HttpProvider.isoUtc("2026-11-18 09:30:00 +0000"));
        assertEquals("garbage", HttpProvider.isoUtc("garbage"));
        assertNull(HttpProvider.isoUtc(null));
    }
}
