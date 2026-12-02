package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Picks which news service answers. With the choice {@link #AUTO} it tries the configured ones in
 * order and moves on when one fails or returns nothing (a used-up daily quota, a bad key, a
 * timeout). With a specific service chosen it asks only that one, so the user sees its error.
 * Blocking: call from a background thread.
 */
final class NewsHub {
    static final String AUTO = "auto";
    private static final String PREFS = "news_source";
    private static final String KEY_CHOICE = "choice";

    /** Where the choice is remembered. */
    interface Store {
        String load();

        void save(String choice);
    }

    private interface Fetch {
        List<NewsItem> run(NewsProvider provider) throws IOException;
    }

    private static volatile NewsHub shared;

    private final List<NewsProvider> providers;
    private final Store store;
    private volatile String choice;
    private volatile String lastProviderName;

    NewsHub(List<NewsProvider> providers, Store store) {
        this.providers = Collections.unmodifiableList(new ArrayList<>(providers));
        this.store = store;
        String saved = store.load();
        this.choice = saved == null || find(saved) == null ? AUTO : saved;
    }

    /** Call once from {@link DiscussApplication#onCreate()}. */
    static void init(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        shared = new NewsHub(NewsProviders.fromBuildConfig(), new Store() {
            @Override
            public String load() {
                return prefs.getString(KEY_CHOICE, AUTO);
            }

            @Override
            public void save(String choice) {
                prefs.edit().putString(KEY_CHOICE, choice).apply();
            }
        });
    }

    /** The app-wide hub. Falls back to an unsaved one if init was skipped, for example in tests. */
    static NewsHub shared() {
        NewsHub hub = shared;
        if (hub == null) {
            synchronized (NewsHub.class) {
                if (shared == null) {
                    shared = new NewsHub(NewsProviders.fromBuildConfig(), new Store() {
                        @Override public String load() { return AUTO; }
                        @Override public void save(String choice) { }
                    });
                }
                hub = shared;
            }
        }
        return hub;
    }

    /** Every provider the app knows, configured or not. */
    List<NewsProvider> providers() {
        return providers;
    }

    /** Only the providers that have a key. These are the ones the user can pick. */
    List<NewsProvider> configuredProviders() {
        List<NewsProvider> result = new ArrayList<>();
        for (NewsProvider provider : providers) {
            if (provider.isConfigured()) {
                result.add(provider);
            }
        }
        return result;
    }

    /** {@link #AUTO} or a provider id. */
    String choice() {
        return choice;
    }

    void setChoice(String newChoice) {
        choice = AUTO.equals(newChoice) || find(newChoice) != null ? newChoice : AUTO;
        store.save(choice);
    }

    /** The service that supplied the latest successful fetch, or null before the first. */
    String lastProviderName() {
        return lastProviderName;
    }

    List<NewsItem> topHeadlines(String category, int count) throws IOException {
        return attempt(provider -> provider.topHeadlines(category, count));
    }

    List<NewsItem> search(String query, int count) throws IOException {
        return attempt(provider -> provider.search(query, count));
    }

    private NewsProvider find(String id) {
        for (NewsProvider provider : providers) {
            if (provider.id().equals(id)) {
                return provider;
            }
        }
        return null;
    }

    private List<NewsItem> attempt(Fetch fetch) throws IOException {
        String current = choice;
        List<NewsProvider> candidates = new ArrayList<>();
        if (AUTO.equals(current)) {
            candidates.addAll(configuredProviders());
        } else {
            NewsProvider chosen = find(current);
            if (chosen != null && chosen.isConfigured()) {
                candidates.add(chosen);
            }
        }
        if (candidates.isEmpty()) {
            throw new NewsApiService.MissingKeyException();
        }
        IOException lastError = null;
        List<NewsItem> emptyResult = null;
        for (NewsProvider provider : candidates) {
            try {
                List<NewsItem> items = fetch.run(provider);
                if (!items.isEmpty()) {
                    lastProviderName = provider.displayName();
                    return items;
                }
                if (emptyResult == null) {
                    lastProviderName = provider.displayName();
                    emptyResult = items;
                }
            } catch (IOException e) {
                lastError = e;
            }
        }
        if (emptyResult != null) {
            return emptyResult;
        }
        throw lastError;
    }
}
