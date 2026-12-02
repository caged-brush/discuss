package com.example.myapplication;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteException;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

public class ArticleView extends SignedInActivity {
    static Intent intent(Context context, String title, String url, String author, String description) {
        return new Intent(context, ArticleView.class)
                .putExtra("title", title)
                .putExtra("url", url)
                .putExtra("author", author)
                .putExtra("desc", description);
    }

    static boolean isArticleUrl(String url) {
        if (url == null) return false;
        Uri uri = Uri.parse(url);
        return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                && uri.getHost() != null && !uri.getHost().isEmpty();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        String url = getIntent().getStringExtra("url");
        if (!isArticleUrl(url)) {
            showMessage(getString(R.string.article_unavailable));
            finish();
            return;
        }
        ScreenLayout.showPage(this, R.layout.activity_article_view, getString(R.string.article_title));

        String title = getIntent().getStringExtra("title");
        String articleTitle = title == null || title.trim().isEmpty() ? url : title.trim();
        String description = getIntent().getStringExtra("desc");
        NewsRecommendations recommendations = new NewsRecommendations(this, currentUid);
        if (savedInstanceState == null) recommendations.opened(url, articleTitle, description);
        TextView heading = findViewById(R.id.article_view_title);
        heading.setText(articleTitle);

        WebView webView = findViewById(R.id.articleBody);
        View browserFallback = findViewById(R.id.articleBrowserFallback);
        findViewById(R.id.openInBrowser).setOnClickListener(view -> openInBrowser(Uri.parse(url)));
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) browserFallback.setVisibility(View.VISIBLE);
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse error) {
                if (request.isForMainFrame()) browserFallback.setVisibility(View.VISIBLE);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!isArticleUrl(request.getUrl().toString())) return true;
                if (!request.isForMainFrame() || !request.hasGesture()) return false;
                openInBrowser(request.getUrl());
                return true;
            }
        });
        webView.loadUrl(url);

        Button save = findViewById(R.id.saveToLib);
        save.setOnClickListener(view -> {
            db.saveArticle(articleTitle, getIntent().getStringExtra("author"),
                    getIntent().getStringExtra("desc"), url, currentUid);
            showMessage(getString(R.string.article_saved));
        });

        findViewById(R.id.shareArticle).setOnClickListener(view -> {
            Intent share = new Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, url);
            startActivity(Intent.createChooser(share, null));
        });
        findViewById(R.id.shareToGroup).setOnClickListener(view -> chooseGroup(articleTitle, url));
        findViewById(R.id.articleFeedback).setOnClickListener(view ->
                new MaterialAlertDialogBuilder(this).setTitle(R.string.news_feedback)
                        .setItems(new String[]{getString(R.string.news_more_like_this),
                                getString(R.string.news_less_like_this), getString(R.string.news_clear_feedback)},
                                (dialog, choice) -> {
                                    recommendations.feedback(url, articleTitle, description, choice == 0 ? 1 : choice == 1 ? -1 : 0);
                                    showMessage(getString(R.string.news_feedback_saved));
                                }).setNegativeButton(R.string.action_cancel, null).show());
    }

    private void openInBrowser(Uri url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, url));
        } catch (ActivityNotFoundException exception) {
            showMessage(getString(R.string.article_unavailable));
        }
    }

    @Override
    protected void onDestroy() {
        WebView webView = findViewById(R.id.articleBody);
        if (webView != null) {
            android.view.ViewGroup parent = (android.view.ViewGroup) webView.getParent();
            if (parent != null) parent.removeView(webView);
            webView.destroy();
        }
        super.onDestroy();
    }

    private void chooseGroup(String title, String url) {
        List<String> groupIds = new ArrayList<>();
        List<String> groupNames = new ArrayList<>();
        try (Cursor groups = db.getGroups(currentUid)) {
            while (groups.moveToNext()) {
                groupIds.add(groups.getString(0));
                groupNames.add(groups.getString(1));
            }
        }

        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.share_to_group)
                .setNegativeButton(R.string.action_cancel, null);
        if (groupIds.isEmpty()) {
            dialog.setMessage(R.string.share_no_groups)
                    .setPositiveButton(R.string.new_group, (prompt, choice) ->
                            startActivity(new Intent(this, CreateGroupChat.class)));
        } else {
            dialog.setItems(groupNames.toArray(new String[0]), (prompt, choice) ->
                    shareWithGroup(groupIds.get(choice), title, url));
        }
        dialog.show();
    }

    private void shareWithGroup(String groupId, String title, String url) {
        try {
            db.shareArticle(groupId, currentUid, title, url);
            startActivity(new Intent(this, GroupChatActivity.class)
                    .putExtra(GroupChatActivity.EXTRA_GROUP_ID, groupId));
        } catch (IllegalArgumentException | SQLiteException exception) {
            showMessage(getString(R.string.share_article_failed));
        }
    }
}
