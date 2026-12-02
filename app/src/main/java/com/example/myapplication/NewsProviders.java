package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The free news services the app can use besides NewsAPI. Each reads one service's JSON and
 * returns {@link NewsItem}s. The free plans are small (see each class), which is why the app can
 * switch between them.
 */
final class NewsProviders {
    private NewsProviders() {}

    /** NewsAPI first, then the others in the order they are tried when the choice is Auto. */
    static List<NewsProvider> fromBuildConfig() {
        return Collections.unmodifiableList(Arrays.<NewsProvider>asList(
                new NewsApiService(NewsApiService.DEFAULT_BASE_URL, BuildConfig.NEWS_API_KEY),
                new GNews("https://gnews.io/api/v4", BuildConfig.GNEWS_API_KEY),
                new Guardian("https://content.guardianapis.com", BuildConfig.GUARDIAN_API_KEY),
                new NewsData("https://newsdata.io/api/1", BuildConfig.NEWSDATA_API_KEY),
                new Currents("https://api.currentsapi.services/v1", BuildConfig.CURRENTS_API_KEY),
                new TheNewsApi("https://api.thenewsapi.com/v1", BuildConfig.THENEWSAPI_API_KEY)));
    }

    /** Parse step shared by the services whose articles sit in one array. */
    private interface ItemReader {
        NewsItem read(JSONObject article);
    }

    private static List<NewsItem> readArray(JSONArray array, ItemReader reader) {
        List<NewsItem> items = new ArrayList<>();
        if (array == null) {
            return items;
        }
        for (int i = 0; i < array.length(); i++) {
            JSONObject article = array.optJSONObject(i);
            if (article != null) {
                items.add(reader.read(article));
            }
        }
        return items;
    }

    private static IOException unexpected(String name, JSONException cause) {
        return new IOException("Unexpected " + name + " response", cause);
    }

    /** "a OR b" in the other services' own syntax is the caller's job; this only trims it. */
    private static String boolQuery(String query, String or, String and) {
        return query.replace(" OR ", or).replace(" AND ", and);
    }

    /** GNews, free plan: about 100 requests a day, 10 articles per request. */
    static final class GNews extends HttpProvider {
        private static final Set<String> CATEGORIES = new HashSet<>(Arrays.asList(
                "general", "world", "nation", "business", "technology", "entertainment",
                "sports", "science", "health"));

        GNews(String baseUrl, String apiKey) {
            super(baseUrl, apiKey);
        }

        @Override public String id() { return "gnews"; }
        @Override public String displayName() { return "GNews"; }
        @Override int maxPageSize() { return 10; }

        @Override
        String topHeadlinesUrl(String category, int count) throws IOException {
            String valid = CATEGORIES.contains(category) ? category : "general";
            return baseUrl + "/top-headlines?category=" + encode(valid) + "&lang=en&max=" + count
                    + "&apikey=" + encode(apiKey);
        }

        @Override
        String searchUrl(String query, int count) throws IOException {
            return baseUrl + "/search?q=" + encode(query) + "&lang=en&max=" + count
                    + "&apikey=" + encode(apiKey);
        }

        @Override
        List<NewsItem> parse(String body) throws IOException {
            try {
                JSONObject root = new JSONObject(body);
                JSONArray errors = root.optJSONArray("errors");
                if (errors != null && errors.length() > 0) {
                    throw new IOException("GNews: " + errors.optString(0));
                }
                return readArray(root.optJSONArray("articles"), article -> new NewsItem(
                        text(article, "title"), text(article.optJSONObject("source"), "name"),
                        text(article, "description"), text(article, "url"), null,
                        isoUtc(text(article, "publishedAt"))));
            } catch (JSONException e) {
                throw unexpected("GNews", e);
            }
        }
    }

    /** The Guardian Open Platform, free key: about 5,000 requests a day. Guardian articles only. */
    static final class Guardian extends HttpProvider {
        Guardian(String baseUrl, String apiKey) {
            super(baseUrl, apiKey);
        }

        @Override public String id() { return "guardian"; }
        @Override public String displayName() { return "The Guardian"; }
        @Override int maxPageSize() { return 50; }

        /** The Guardian groups articles into sections; "|" means "any of". */
        private static String section(String category) {
            switch (category) {
                case "sports": return "sport";
                case "technology": return "technology";
                case "business": return "business";
                case "science": return "science";
                case "health": return "society|lifeandstyle";
                case "entertainment": return "culture|film|music|tv-and-radio";
                default: return null;
            }
        }

        @Override
        String topHeadlinesUrl(String category, int count) throws IOException {
            String section = section(category);
            return baseUrl + "/search?order-by=newest&show-fields=trailText,byline&page-size=" + count
                    + (section == null ? "" : "&section=" + encode(section))
                    + "&api-key=" + encode(apiKey);
        }

        @Override
        String searchUrl(String query, int count) throws IOException {
            return baseUrl + "/search?q=" + encode(query)
                    + "&order-by=newest&show-fields=trailText,byline&page-size=" + count
                    + "&api-key=" + encode(apiKey);
        }

        @Override
        List<NewsItem> parse(String body) throws IOException {
            try {
                JSONObject response = new JSONObject(body).optJSONObject("response");
                if (response == null) {
                    throw new IOException("Unexpected The Guardian response");
                }
                if (!"ok".equals(response.optString("status"))) {
                    throw new IOException("The Guardian: " + response.optString("message", "error"));
                }
                return readArray(response.optJSONArray("results"), article -> {
                    JSONObject fields = article.optJSONObject("fields");
                    return new NewsItem(text(article, "webTitle"), "The Guardian",
                            stripHtml(text(fields, "trailText")), text(article, "webUrl"),
                            text(fields, "byline"), isoUtc(text(article, "webPublicationDate")));
                });
            } catch (JSONException e) {
                throw unexpected("The Guardian", e);
            }
        }
    }

    /** NewsData.io, free plan: about 200 credits a day, 10 articles per request. */
    static final class NewsData extends HttpProvider {
        NewsData(String baseUrl, String apiKey) {
            super(baseUrl, apiKey);
        }

        @Override public String id() { return "newsdata"; }
        @Override public String displayName() { return "NewsData.io"; }
        @Override int maxPageSize() { return 10; }

        @Override
        String topHeadlinesUrl(String category, int count) throws IOException {
            String mapped = "general".equals(category) ? "top" : category;
            return baseUrl + "/latest?language=en&category=" + encode(mapped) + "&size=" + count
                    + "&apikey=" + encode(apiKey);
        }

        @Override
        String searchUrl(String query, int count) throws IOException {
            return baseUrl + "/latest?language=en&q=" + encode(query) + "&size=" + count
                    + "&apikey=" + encode(apiKey);
        }

        @Override
        List<NewsItem> parse(String body) throws IOException {
            try {
                JSONObject root = new JSONObject(body);
                if (!"success".equals(root.optString("status"))) {
                    JSONObject results = root.optJSONObject("results");
                    String message = results == null ? "error" : results.optString("message", "error");
                    throw new IOException("NewsData.io: " + message);
                }
                return readArray(root.optJSONArray("results"), article -> {
                    JSONArray creators = article.optJSONArray("creator");
                    String author = creators == null || creators.length() == 0
                            ? null : creators.optString(0, null);
                    String source = text(article, "source_name");
                    if (source == null) {
                        source = text(article, "source_id");
                    }
                    return new NewsItem(text(article, "title"), source, text(article, "description"),
                            text(article, "link"), author, isoUtc(text(article, "pubDate")));
                });
            } catch (JSONException e) {
                throw unexpected("NewsData.io", e);
            }
        }
    }

    /** Currents API, free plan: about 600 requests a day. It takes the key as a header. */
    static final class Currents extends HttpProvider {
        Currents(String baseUrl, String apiKey) {
            super(baseUrl, apiKey);
        }

        @Override public String id() { return "currents"; }
        @Override public String displayName() { return "Currents"; }
        @Override int maxPageSize() { return 200; }

        @Override
        Map<String, String> headers() {
            return Collections.singletonMap("Authorization", apiKey);
        }

        @Override
        String topHeadlinesUrl(String category, int count) throws IOException {
            return baseUrl + "/latest-news?language=en"
                    + ("general".equals(category) ? "" : "&category=" + encode(category));
        }

        /** Its search takes plain keywords, so a boolean "a OR b" feed query becomes the latest news. */
        @Override
        String searchUrl(String query, int count) throws IOException {
            if (query.contains(" OR ")) {
                return baseUrl + "/latest-news?language=en";
            }
            return baseUrl + "/search?language=en&keywords=" + encode(query.replace(" AND ", " "));
        }

        @Override
        List<NewsItem> parse(String body) throws IOException {
            try {
                JSONObject root = new JSONObject(body);
                if (!"ok".equals(root.optString("status"))) {
                    throw new IOException("Currents: " + root.optString("msg", root.optString("message", "error")));
                }
                return readArray(root.optJSONArray("news"), article -> {
                    String url = text(article, "url");
                    return new NewsItem(text(article, "title"), hostOf(url),
                            text(article, "description"), url, text(article, "author"),
                            isoUtc(text(article, "published")));
                });
            } catch (JSONException e) {
                throw unexpected("Currents", e);
            }
        }
    }

    /** TheNewsAPI, free plan: about 100 requests a day, 3 articles per request. */
    static final class TheNewsApi extends HttpProvider {
        TheNewsApi(String baseUrl, String apiKey) {
            super(baseUrl, apiKey);
        }

        @Override public String id() { return "thenewsapi"; }
        @Override public String displayName() { return "TheNewsAPI"; }
        @Override int maxPageSize() { return 3; }

        @Override
        String topHeadlinesUrl(String category, int count) throws IOException {
            String mapped = "technology".equals(category) ? "tech" : category;
            return baseUrl + "/news/top?locale=us&language=en&categories=" + encode(mapped)
                    + "&limit=" + count + "&api_token=" + encode(apiKey);
        }

        /** Its search syntax uses "|" for OR and "+" for AND. */
        @Override
        String searchUrl(String query, int count) throws IOException {
            return baseUrl + "/news/all?language=en&search=" + encode(boolQuery(query, " | ", " + "))
                    + "&limit=" + count + "&api_token=" + encode(apiKey);
        }

        @Override
        List<NewsItem> parse(String body) throws IOException {
            try {
                JSONObject root = new JSONObject(body);
                JSONObject error = root.optJSONObject("error");
                if (error != null) {
                    throw new IOException("TheNewsAPI: " + error.optString("message", "error"));
                }
                return readArray(root.optJSONArray("data"), article -> new NewsItem(
                        text(article, "title"), text(article, "source"),
                        text(article, "description"), text(article, "url"), null,
                        isoUtc(text(article, "published_at"))));
            } catch (JSONException e) {
                throw unexpected("TheNewsAPI", e);
            }
        }
    }
}
