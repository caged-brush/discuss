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

public class NewsApiServiceTest {
    private TinyHttpServer server;

    private static final String OK_BODY = "{\"status\":\"ok\",\"totalResults\":2,\"articles\":["
            + "{\"source\":{\"id\":\"espn\",\"name\":\"ESPN\"},\"author\":\"A. Writer\","
            + "\"title\":\"Team wins the cup\",\"description\":\"A late goal decided it.\","
            + "\"url\":\"https://example.com/cup\",\"publishedAt\":\"2026-11-18T09:30:00Z\"},"
            + "{\"source\":{\"id\":null,\"name\":null},\"author\":null,"
            + "\"title\":\"Star signs new deal\",\"description\":null,"
            + "\"url\":\"https://example.com/deal\",\"publishedAt\":null}]}";

    @Before
    public void startServer() throws IOException {
        server = new TinyHttpServer();
    }

    @After
    public void stopServer() {
        server.close();
    }

    private NewsApiService service() {
        return new NewsApiService("http://127.0.0.1:" + server.port() + "/v2/", "secret-key");
    }

    @Test
    public void requestsTheCategoryAndCountryWithKeyAndUserAgent() throws Exception {
        server.responseBody = OK_BODY;

        service().topHeadlines("sports", "us", 20);

        assertEquals("/v2/top-headlines?category=sports&country=us&pageSize=20", server.lastPath);
        assertEquals("secret-key", server.lastApiKey);
        assertEquals(NewsApiService.USER_AGENT, server.lastUserAgent);
    }

    @Test
    public void searchesEverythingWithTheQueryEncodedAndTheSameHeaders() throws Exception {
        server.responseBody = OK_BODY;

        List<NewsItem> items = service().everything("economics + europe", "en", 100);

        assertEquals(2, items.size());
        assertEquals("/v2/everything?q=economics+%2B+europe&language=en&pageSize=100", server.lastPath);
        assertEquals("secret-key", server.lastApiKey);
        assertEquals(NewsApiService.USER_AGENT, server.lastUserAgent);
    }

    @Test
    public void withoutAKeyNothingIsSentAndTheErrorSaysWhy() {
        for (String key : new String[]{"", "   ", null}) {
            NewsApiService noKey = new NewsApiService("http://127.0.0.1:" + server.port() + "/v2", key);
            try {
                noKey.topHeadlines("sports", "us", 20);
                fail();
            } catch (NewsApiService.MissingKeyException e) {
                assertTrue(e.getMessage().contains("DISCUSS_NEWS_API_KEY"));
            } catch (IOException e) {
                fail("Expected MissingKeyException, got " + e);
            }
            try {
                noKey.everything("x", "en", 10);
                fail();
            } catch (NewsApiService.MissingKeyException expected) {
                // Same for the search endpoint
            } catch (IOException e) {
                fail("Expected MissingKeyException, got " + e);
            }
        }
        assertNull(server.lastPath);
    }

    @Test
    public void readsArticlesAndTreatsJsonNullAsMissing() throws Exception {
        server.responseBody = OK_BODY;

        List<NewsItem> items = service().topHeadlines("sports", "us", 20);

        assertEquals(2, items.size());
        assertEquals("Team wins the cup", items.get(0).title);
        assertEquals("ESPN", items.get(0).source);
        assertEquals("A late goal decided it.", items.get(0).description);
        assertEquals("https://example.com/cup", items.get(0).url);
        assertEquals("2026-11-18T09:30:00Z", items.get(0).publishedAt);
        assertNull(items.get(1).source);
        assertNull(items.get(1).description);
        assertNull(items.get(1).author);
        assertNull(items.get(1).publishedAt);
    }

    @Test
    public void newsApiErrorsCarryTheirCodeAndMessage() {
        server.status = 401;
        server.responseBody = "{\"status\":\"error\",\"code\":\"apiKeyInvalid\","
                + "\"message\":\"Your API key is invalid or incorrect.\"}";
        try {
            service().topHeadlines("sports", "us", 20);
            fail();
        } catch (IOException e) {
            assertEquals("NewsAPI HTTP 401 apiKeyInvalid: Your API key is invalid or incorrect.",
                    e.getMessage());
        }
    }

    @Test
    public void anErrorStatusInsideAnOkResponseIsStillAnError() {
        server.responseBody = "{\"status\":\"error\",\"code\":\"rateLimited\",\"message\":\"Slow down.\"}";
        try {
            service().topHeadlines("sports", "us", 20);
            fail();
        } catch (IOException e) {
            assertEquals("NewsAPI rateLimited: Slow down.", e.getMessage());
        }
    }

    @Test
    public void theBotFilterPageIsRecognised() {
        server.status = 403;
        server.responseBody = "<!DOCTYPE html><html><head><title>Just a moment...</title></head></html>";
        try {
            service().topHeadlines("sports", "us", 20);
            fail();
        } catch (IOException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("NewsAPI HTTP 403"));
            assertTrue(e.getMessage(), e.getMessage().contains("bot filter"));
        }
    }

    @Test
    public void garbageIsAnIoError() {
        server.responseBody = "not json";
        try {
            service().topHeadlines("sports", "us", 20);
            fail();
        } catch (IOException e) {
            assertTrue(e.getMessage().contains("Unexpected"));
        }
    }

    @Test
    public void aResponseWithoutArticlesIsEmpty() throws Exception {
        server.responseBody = "{\"status\":\"ok\",\"totalResults\":0}";
        assertTrue(service().topHeadlines("sports", "us", 20).isEmpty());
    }
}
