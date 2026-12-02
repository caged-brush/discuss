package com.example.myapplication;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.kwabenaberko.newsapilib.NewsApiClient;
import com.kwabenaberko.newsapilib.models.Article;
import com.kwabenaberko.newsapilib.models.request.EverythingRequest;
import com.kwabenaberko.newsapilib.models.response.ArticleResponse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class News_Fetcher extends ViewModel {
    private final String TAG = "NEWS_FETCHER";
    private final NewsApiClient newsApiClient = BuildConfig.NEWS_API_KEY.isEmpty()
            ? null : new NewsApiClient(BuildConfig.NEWS_API_KEY);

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
        if (newsApiClient == null) {
            feed.setValue(new Feed(cached, false, true, updatedAt));
            return;
        }
        feed.setValue(new Feed(cached, true, false, updatedAt));
        newsApiClient.getEverything(
                new EverythingRequest.Builder()
                        .q(query)
                        .language("en")
                        .pageSize(100)
                        .build(),
                new NewsApiClient.ArticlesResponseCallback() {
                    @Override
                    public void onSuccess(ArticleResponse response) {
                        if (response == null || response.getArticles() == null) {
                            feed.postValue(new Feed(cached, false, true, updatedAt));
                            return;
                        }
                        ArrayList<Article> validArticles = new ArrayList<>();
                        Set<String> urls = new HashSet<>();
                        for (Article article : response.getArticles()) {
                            if (article != null && ArticleView.isArticleUrl(article.getUrl())
                                    && urls.add(article.getUrl())) {
                                validArticles.add(article);
                            }
                        }
                        feed.postValue(new Feed(validArticles, false, false, System.currentTimeMillis()));
                    }

                    @Override
                    public void onFailure(Throwable e) {
                        Log.d(TAG, "news api failure", e);
                        feed.postValue(new Feed(cached, false, true, updatedAt));
                    }
                });
    }
}
