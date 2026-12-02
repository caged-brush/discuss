package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads NewsAPI over plain HTTP. It replaces the NewsAPI library for two reasons: the library
 * hid NewsAPI's error messages, and it could not change its User-Agent, which NewsAPI's bot
 * filter needs (see {@link #USER_AGENT}). Blocking: call from a background thread.
 */
final class NewsApiService implements NewsProvider {
    static final String DEFAULT_BASE_URL = "https://newsapi.org/v2";

    /**
     * NewsAPI sits behind a bot filter that answers the default Android and OkHttp User-Agents
     * with a 403 "Just a moment..." page, so the app identifies itself.
     */
    static final String USER_AGENT = "DiscussApp/1.0 (Android)";

    /** The key was never set; see the README. */
    static final class MissingKeyException extends IOException {
        MissingKeyException() {
            super("No news API key: set DISCUSS_NEWS_API_KEY (or another provider's key) in local.properties");
        }
    }

    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 20_000;
    private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;

    private final String baseUrl;
    private final String apiKey;

    NewsApiService(String baseUrl, String apiKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    @Override public String id() { return "newsapi"; }

    @Override public String displayName() { return "NewsAPI"; }

    @Override public boolean isConfigured() { return !apiKey.isEmpty(); }

    @Override
    public List<NewsItem> topHeadlines(String category, int count) throws IOException {
        return topHeadlines(category, "us", count);
    }

    @Override
    public List<NewsItem> search(String query, int count) throws IOException {
        return everything(query, "en", count);
    }

    /** Today's top headlines for a category such as "sports". */
    List<NewsItem> topHeadlines(String category, String country, int pageSize) throws IOException {
        return get("/top-headlines", "category=" + encode(category) + "&country=" + encode(country)
                + "&pageSize=" + pageSize);
    }

    /** Articles matching a search query such as "economics + europe". */
    List<NewsItem> everything(String query, String language, int pageSize) throws IOException {
        return get("/everything", "q=" + encode(query) + "&language=" + encode(language)
                + "&pageSize=" + pageSize);
    }

    private List<NewsItem> get(String path, String query) throws IOException {
        if (apiKey.isEmpty()) {
            throw new MissingKeyException();
        }
        HttpURLConnection connection = (HttpURLConnection)
                new URL(baseUrl + path + "?" + query).openConnection();
        try {
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("X-Api-Key", apiKey);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String body = stream == null ? "" : readAll(stream);
            if (status >= 400) {
                throw new IOException(describeError(status, body));
            }
            return parse(body);
        } finally {
            connection.disconnect();
        }
    }

    /** The articles of a successful response. Throws with NewsAPI's message for an error one. */
    static List<NewsItem> parse(String body) throws IOException {
        try {
            JSONObject root = new JSONObject(body);
            if (!"ok".equals(root.optString("status"))) {
                throw new IOException(describeError(0, body));
            }
            JSONArray articles = root.optJSONArray("articles");
            List<NewsItem> items = new ArrayList<>();
            if (articles == null) {
                return items;
            }
            for (int i = 0; i < articles.length(); i++) {
                JSONObject article = articles.optJSONObject(i);
                if (article == null) {
                    continue;
                }
                JSONObject source = article.optJSONObject("source");
                items.add(new NewsItem(text(article, "title"),
                        source == null ? null : text(source, "name"),
                        text(article, "description"), text(article, "url"),
                        text(article, "author"), text(article, "publishedAt")));
            }
            return items;
        } catch (JSONException e) {
            throw new IOException("Unexpected NewsAPI response", e);
        }
    }

    /** NewsAPI error bodies look like {"status":"error","code":"apiKeyInvalid","message":"..."}. */
    static String describeError(int httpStatus, String body) {
        try {
            JSONObject root = new JSONObject(body);
            String code = root.optString("code", "");
            String message = root.optString("message", "");
            if (!code.isEmpty() || !message.isEmpty()) {
                return "NewsAPI " + (httpStatus > 0 ? "HTTP " + httpStatus + " " : "") + code + ": " + message;
            }
        } catch (JSONException ignored) {
            // Not JSON: fall through to the plain status
        }
        String hint = body.contains("Just a moment") ? " (blocked by NewsAPI's bot filter)" : "";
        return "NewsAPI HTTP " + httpStatus + hint;
    }

    /** A string field, or null when it is missing or JSON null (org.json would give "null"). */
    private static String text(JSONObject object, String name) {
        return object.isNull(name) ? null : object.optString(name, null);
    }

    private static String encode(String value) throws IOException {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
    }

    private static String readAll(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                if (out.size() > MAX_RESPONSE_BYTES) {
                    throw new IOException("Response too large");
                }
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
