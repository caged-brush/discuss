package com.example.myapplication;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.kwabenaberko.newsapilib.models.Article;
import com.kwabenaberko.newsapilib.models.Source;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class News_Fetcher extends ViewModel implements NewsSource {
    private final String TAG = "NEWS_FETCHER";
    private static final ExecutorService IO = Executors.newCachedThreadPool();
    private final NewsHub hub = NewsHub.shared();

    static final class Feed {
        final List<Article> articles;
        final boolean loading;
        final boolean failed;
        /** When the articles were last fetched successfully, or 0 if they never were. */
        final long updatedAt;

        Feed(List<Article> articles, boolean loading, boolean failed, long updatedAt) {
            this.articles = articles;
            this.loading = loading;
            this.failed = failed;
            this.updatedAt = updatedAt;
        }
    }

    private final MutableLiveData<Feed> feed = new MutableLiveData<>();

    LiveData<Feed> getFeed() { return feed; }

    public void fetchArticles(String query) {
        Feed previous = feed.getValue();
        if (previous != null && previous.loading) return;
        List<Article> cached = previous == null ? Collections.emptyList() : previous.articles;
        long updatedAt = previous == null ? 0 : previous.updatedAt;
        feed.setValue(new Feed(cached, true, false, updatedAt));
        IO.execute(() -> {
            try {
                List<NewsItem> items = hub.search(query, 100);
                ArrayList<Article> valid = new ArrayList<>();
                Set<String> urls = new HashSet<>();
                for (NewsItem item : items) {
                    if (ArticleView.isArticleUrl(item.url) && urls.add(item.url)) {
                        valid.add(toArticle(item));
                    }
                }
                feed.postValue(new Feed(valid, false, false, System.currentTimeMillis()));
            } catch (IOException e) {
                Log.d(TAG, "news fetch failure: " + e.getMessage());
                feed.postValue(new Feed(cached, false, true, updatedAt));
            }
        });
    }

    @Override
    public void fetchTopHeadlines(String category, int pageSize, Callback callback) {
        IO.execute(() -> {
            List<NewsItem> items;
            try {
                items = hub.topHeadlines(category, pageSize);
            } catch (IOException e) {
                callback.onError(e);
                return;
            }
            List<NewsItem> valid = new ArrayList<>();
            for (NewsItem item : items) {
                if (ArticleView.isArticleUrl(item.url)) {
                    valid.add(item);
                }
            }
            callback.onArticles(valid);
        });
    }

    private static Article toArticle(NewsItem item) {
        Article article = new Article();
        Source source = new Source();
        source.setName(item.source);
        article.setSource(source);
        article.setTitle(item.title);
        article.setDescription(item.description);
        article.setUrl(item.url);
        article.setAuthor(item.author);
        article.setPublishedAt(item.publishedAt);
        return article;
    }
}
