package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Set;

public class ArticleBrowse extends SignedInActivity {
    private NewsRecommendations recommendations;
    private ArticleBrowseRecyclerAdapter adapter;
    private News_Fetcher news;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        ScreenLayout.showTab(this, R.layout.activity_article_browse, R.id.navNews);

        RecyclerView recycler = findViewById(R.id.article_browse_recycler);
        adapter = new ArticleBrowseRecyclerAdapter();
        recycler.setAdapter(adapter);
        recommendations = new NewsRecommendations(this, currentUid);

        TextView status = findViewById(R.id.articleStatus);
        news = new ViewModelProvider(this).get(News_Fetcher.class);
        TextView refresh = findViewById(R.id.article_browse_refresh_button);
        View progress = findViewById(R.id.newsProgress);
        news.getFeed().observe(this, feed -> {
            updateRanking();
            progress.setVisibility(feed.loading ? View.VISIBLE : View.GONE);
            refresh.setEnabled(!feed.loading);
            refresh.setText(feed.failed ? R.string.action_retry : R.string.refresh_articles);
            status.setText(feed.failed ? R.string.article_load_error : R.string.no_articles);
            status.setVisibility(feed.failed || (!feed.loading && feed.articles.isEmpty())
                    ? View.VISIBLE : View.GONE);
        });

        refresh.setOnClickListener(view -> news.fetchArticles(NewsRecommendations.QUERY));
        findViewById(R.id.newsInterests).setOnClickListener(view -> chooseInterests());
        findViewById(R.id.scanPrintedArticle).setOnClickListener(view ->
                startActivity(new Intent(this, ScanArticleActivity.class)));
        if (news.getFeed().getValue() == null) news.fetchArticles(NewsRecommendations.QUERY);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing()) updateRanking();
    }

    private void chooseInterests() {
        String[] topics = NewsRecommendations.TOPICS;
        Set<String> interests = recommendations.interests();
        boolean[] selected = new boolean[topics.length];
        for (int index = 0; index < topics.length; index++) selected[index] = interests.contains(topics[index]);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.news_interests)
                .setMultiChoiceItems(topics, selected, (dialog, index, enabled) -> {
                    if (enabled) interests.add(topics[index]);
                    else interests.remove(topics[index]);
                })
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_done, (dialog, choice) -> {
                    recommendations.setInterests(interests);
                    updateRanking();
                }).show();
    }

    private void updateRanking() {
        News_Fetcher.Feed feed = news.getFeed().getValue();
        if (feed != null) adapter.submitList(recommendations.rank(feed.articles));
    }
}
