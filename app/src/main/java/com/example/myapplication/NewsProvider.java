package com.example.myapplication;

import java.io.IOException;
import java.util.List;

/** One news service the app can read headlines from. Blocking: call from a background thread. */
interface NewsProvider {
    /** Stable id stored in preferences, for example "gnews". */
    String id();

    /** Name shown to the user, for example "GNews". */
    String displayName();

    /** False when no API key was configured at build time. */
    boolean isConfigured();

    /** Today's top headlines for a category such as "sports" (NewsAPI's category names). */
    List<NewsItem> topHeadlines(String category, int count) throws IOException;

    /** Articles matching a query. "a OR b" and "a AND b" are understood by every provider. */
    List<NewsItem> search(String query, int count) throws IOException;
}
