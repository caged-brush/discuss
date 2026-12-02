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
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** Shared plumbing for the JSON-over-HTTP news services: request, error text, date and text cleanup. */
abstract class HttpProvider implements NewsProvider {
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 20_000;
    private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;
    private static final int MAX_ERROR_CHARS = 200;

    final String baseUrl;
    final String apiKey;

    HttpProvider(String baseUrl, String apiKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    /** The most articles one request may ask for on the free plan. */
    abstract int maxPageSize();

    abstract String topHeadlinesUrl(String category, int count) throws IOException;

    abstract String searchUrl(String query, int count) throws IOException;

    /** The articles of a successful body. Throws with the service's message for an error body. */
    abstract List<NewsItem> parse(String body) throws IOException;

    /** Extra request headers, such as an Authorization header for services that take the key there. */
    Map<String, String> headers() {
        return Collections.emptyMap();
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public List<NewsItem> topHeadlines(String category, int count) throws IOException {
        requireKey();
        return request(topHeadlinesUrl(category, clamp(count)));
    }

    @Override
    public List<NewsItem> search(String query, int count) throws IOException {
        requireKey();
        return request(searchUrl(query, clamp(count)));
    }

    private void requireKey() throws IOException {
        if (!isConfigured()) {
            throw new NewsApiService.MissingKeyException();
        }
    }

    private int clamp(int count) {
        return Math.max(1, Math.min(count, maxPageSize()));
    }

    private List<NewsItem> request(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("User-Agent", NewsApiService.USER_AGENT);
            connection.setRequestProperty("Accept", "application/json");
            for (Map.Entry<String, String> header : headers().entrySet()) {
                connection.setRequestProperty(header.getKey(), header.getValue());
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String body = stream == null ? "" : readAll(stream);
            if (status >= 400) {
                throw new IOException(displayName() + " HTTP " + status + describe(body));
            }
            return parse(body);
        } finally {
            connection.disconnect();
        }
    }

    /** ": message" taken from a JSON error body, or a short slice of it. Never includes the URL or key. */
    private String describe(String body) {
        String text = body == null ? "" : body.trim();
        if (text.isEmpty()) {
            return "";
        }
        try {
            String message = findMessage(new JSONObject(text));
            if (message != null) {
                return ": " + message;
            }
        } catch (JSONException ignored) {
            // Not JSON: fall through to the raw slice
        }
        return ": " + (text.length() > MAX_ERROR_CHARS ? text.substring(0, MAX_ERROR_CHARS) : text);
    }

    /** Looks for the error text where the supported services put it. */
    private static String findMessage(JSONObject root) {
        String direct = root.optString("message", "");
        if (!direct.isEmpty()) {
            return direct;
        }
        JSONArray errors = root.optJSONArray("errors");
        if (errors != null && errors.length() > 0) {
            return errors.optString(0);
        }
        JSONObject nested = root.optJSONObject("error");
        if (nested == null) {
            nested = root.optJSONObject("results");
        }
        if (nested == null) {
            nested = root.optJSONObject("response");
        }
        if (nested != null) {
            String message = nested.optString("message", "");
            if (!message.isEmpty()) {
                return message;
            }
        }
        String error = root.optString("error", "");
        return error.isEmpty() ? null : error;
    }

    // ---- helpers shared by the subclasses ----

    static String encode(String value) throws IOException {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
    }

    /** A string field, or null when missing or JSON null (org.json would give "null"). */
    static String text(JSONObject object, String name) {
        return object == null || object.isNull(name) ? null : object.optString(name, null);
    }

    /** Hostname of a URL without "www.", used as the source name when a service gives none. */
    static String hostOf(String url) {
        if (url == null) {
            return null;
        }
        try {
            String host = new java.net.URI(url).getHost();
            if (host == null) {
                return null;
            }
            return host.startsWith("www.") ? host.substring(4) : host;
        } catch (java.net.URISyntaxException e) {
            return null;
        }
    }

    /** Removes HTML tags and the common entities from a snippet, which some services send as HTML. */
    static String stripHtml(String html) {
        if (html == null) {
            return null;
        }
        String plain = html.replaceAll("<[^>]*>", "")
                .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
                .trim();
        return plain.isEmpty() ? null : plain;
    }

    /**
     * Rewrites the date styles the services use ("2026-11-18 09:30:00", "... +0000", fractional
     * seconds, offsets) as ISO-8601 UTC like 2026-11-18T09:30:00Z, which the article list parses.
     * Returns the input unchanged when it matches none of them.
     */
    static String isoUtc(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String cleaned = raw.trim().replaceAll("(\\.\\d+)(?=Z|[+-]\\d\\d:?\\d\\d|\\s|$)", "");
        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd HH:mm:ss Z", "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm:ss"};
        for (String pattern : patterns) {
            SimpleDateFormat parser = new SimpleDateFormat(pattern, Locale.US);
            parser.setTimeZone(TimeZone.getTimeZone("UTC"));
            parser.setLenient(false);
            try {
                Date date = parser.parse(cleaned);
                SimpleDateFormat out = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                out.setTimeZone(TimeZone.getTimeZone("UTC"));
                return out.format(date);
            } catch (ParseException ignored) {
                // try the next style
            }
        }
        return raw.trim();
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
