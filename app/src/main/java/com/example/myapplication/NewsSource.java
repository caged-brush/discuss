package com.example.myapplication;

import java.util.List;

/** Where the digest gets its articles from. */
interface NewsSource {
    interface Callback {
        /** Called on any thread. */
        void onArticles(List<NewsItem> articles);

        /** Called on any thread. */
        void onError(Throwable error);
    }

    /** Asynchronously fetches today's top headlines for a NewsAPI category such as "sports". */
    void fetchTopHeadlines(String category, int pageSize, Callback callback);
}
