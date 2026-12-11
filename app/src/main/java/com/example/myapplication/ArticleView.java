package com.example.myapplication;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.database.sqlite.SQLiteException;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.appcompat.widget.TooltipCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

public class ArticleView extends SignedInActivity {
    private static final float IDLE_ALPHA = 0.55f;
    private NewsRecommendations recommendations;
    private View header;
    private View actions;
    private ViewGroup column;
    private boolean chromeShown = true;
    private boolean keepChromeVisible;
    private int scrollAccumulator;
    private long settleUntil;
    private final Runnable dimActions = () -> {
        if (chromeShown) actions.animate().alpha(IDLE_ALPHA).setDuration(400).start();
    };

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
        String author = getIntent().getStringExtra("author");
        String description = getIntent().getStringExtra("desc");
        recommendations = new NewsRecommendations(this, currentUid);
        if (savedInstanceState == null) recommendations.opened(url, articleTitle, description);
        TextView heading = findViewById(R.id.article_view_title);
        heading.setText(articleTitle);
        TextView byline = findViewById(R.id.articleByline);
        String host = Uri.parse(url).getHost();
        if (author != null && !author.trim().isEmpty()) {
            byline.setText(getString(R.string.article_byline, author.trim()));
            byline.setVisibility(View.VISIBLE);
        } else if (host != null) {
            byline.setText(host.startsWith("www.") ? host.substring(4) : host);
            byline.setVisibility(View.VISIBLE);
        }

        header = findViewById(R.id.articleHeader);
        actions = findViewById(R.id.articleActions);
        column = findViewById(R.id.articleColumn);
        AccessibilityManager accessibility = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        // Screen-reader users get a steady, fully opaque toolbar that never slides away.
        keepChromeVisible = accessibility != null && accessibility.isTouchExplorationEnabled();
        if (keepChromeVisible) actions.setAlpha(1f);

        LinearProgressIndicator loadProgress = findViewById(R.id.articleLoadProgress);
        WebView webView = findViewById(R.id.articleBody);
        View browserFallback = findViewById(R.id.articleBrowserFallback);
        findViewById(R.id.openInBrowser).setOnClickListener(view -> openInBrowser(Uri.parse(url)));
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                loadProgress.setProgressCompat(newProgress, true);
                loadProgress.setVisibility(newProgress >= 100 ? View.INVISIBLE : View.VISIBLE);
            }
        });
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
        webView.setOnScrollChangeListener((view, scrollX, scrollY, oldScrollX, oldScrollY) ->
                onArticleScrolled(scrollY, scrollY - oldScrollY));
        webView.loadUrl(url);

        MaterialButton save = findViewById(R.id.saveToLib);
        showSaved(save, db.isArticleSaved(currentUid, url));
        save.setOnClickListener(view -> {
            wakeActions();
            if (db.isArticleSaved(currentUid, url)) {
                db.removeSavedArticle(currentUid, url);
                showSaved(save, false);
                snackbar(getString(R.string.article_removed)).setAction(R.string.action_undo, undo -> {
                    db.saveArticle(articleTitle, author, description, url, currentUid);
                    showSaved(save, true);
                }).show();
            } else {
                db.saveArticle(articleTitle, author, description, url, currentUid);
                showSaved(save, true);
                snackbar(getString(R.string.article_saved)).show();
            }
        });

        findViewById(R.id.shareArticle).setOnClickListener(view -> {
            wakeActions();
            Intent share = new Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, articleTitle)
                    .putExtra(Intent.EXTRA_TEXT, url);
            startActivity(Intent.createChooser(share, null));
        });
        findViewById(R.id.shareToGroup).setOnClickListener(view -> {
            wakeActions();
            chooseGroup(articleTitle, url);
        });
        findViewById(R.id.openInBrowserAction).setOnClickListener(view -> {
            wakeActions();
            openInBrowser(Uri.parse(url));
        });
        for (int id : new int[]{R.id.shareToGroup, R.id.shareArticle, R.id.saveToLib, R.id.openInBrowserAction}) {
            View action = findViewById(id);
            TooltipCompat.setTooltipText(action, action.getContentDescription());
        }

        MaterialButtonToggleGroup feedback = findViewById(R.id.articleFeedbackGroup);
        int saved = recommendations.feedbackFor(url);
        if (saved > 0) feedback.check(R.id.articleInterested);
        else if (saved < 0) feedback.check(R.id.articleNotInterested);
        feedback.addOnButtonCheckedListener((group, buttonId, isChecked) -> {
            int checked = group.getCheckedButtonId();
            // Switching buttons fires an uncheck and a check; act once, on the final state.
            if (!isChecked && checked != View.NO_ID) return;
            int value = checked == R.id.articleInterested ? 1 : checked == R.id.articleNotInterested ? -1 : 0;
            recommendations.feedback(url, articleTitle, description, value);
            snackbar(getString(value > 0 ? R.string.news_feedback_more
                    : value < 0 ? R.string.news_feedback_less : R.string.news_feedback_cleared)).show();
        });

        RatingBar rating = findViewById(R.id.articleRating);
        rating.setRating(db.getArticleRating(currentUid, url));
        showRatingSummary(url);
        rating.setOnRatingBarChangeListener((bar, value, fromUser) -> {
            if (!fromUser) return;
            int stars = Math.max(1, Math.round(value));
            bar.setRating(stars);
            db.rateArticle(currentUid, url, stars);
            showRatingSummary(url);
            snackbar(getString(R.string.article_rated, stars)).show();
        });
    }

    private void showRatingSummary(String url) {
        double[] summary = db.getArticleRatingSummary(url);
        int count = (int) summary[1];
        TextView text = findViewById(R.id.articleRatingSummary);
        text.setText(count == 0 ? getString(R.string.article_rating_none)
                : getResources().getQuantityString(R.plurals.article_rating_summary, count, summary[0], count));
    }

    private void showSaved(MaterialButton save, boolean saved) {
        save.setIconResource(saved ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border);
        save.setIconTint(ColorStateList.valueOf(MaterialColors.getColor(save,
                saved ? androidx.appcompat.R.attr.colorPrimary : com.google.android.material.R.attr.colorOnSurface)));
        CharSequence label = getString(saved ? R.string.remove_saved_article : R.string.save_article);
        save.setContentDescription(label);
        TooltipCompat.setTooltipText(save, label);
    }

    private Snackbar snackbar(String message) {
        Snackbar bar = Snackbar.make(findViewById(R.id.main), message, Snackbar.LENGTH_SHORT);
        if (actions.getVisibility() == View.VISIBLE && actions.getTranslationY() == 0f) bar.setAnchorView(actions);
        return bar;
    }

    /**
     * Immersive reading: scrolling down tucks the headline and fades the toolbar away,
     * scrolling up (or returning to the top) brings both back.
     */
    private void onArticleScrolled(int scrollY, int deltaY) {
        if (keepChromeVisible) return;
        if (SystemClock.uptimeMillis() < settleUntil) return;
        if (Integer.signum(deltaY) != Integer.signum(scrollAccumulator)) scrollAccumulator = 0;
        scrollAccumulator += deltaY;
        float threshold = 24 * getResources().getDisplayMetrics().density;
        if (scrollY == 0 || scrollAccumulator < -threshold) {
            setChromeShown(true);
        } else if (scrollAccumulator > threshold) {
            setChromeShown(false);
        }
    }

    private void setChromeShown(boolean shown) {
        if (shown == chromeShown) return;
        chromeShown = shown;
        scrollAccumulator = 0;
        // Resizing the WebView can nudge its scroll position; ignore those echoes briefly.
        settleUntil = SystemClock.uptimeMillis() + 400;
        TransitionManager.beginDelayedTransition(column, new AutoTransition().setDuration(180));
        header.setVisibility(shown ? View.VISIBLE : View.GONE);
        actions.removeCallbacks(dimActions);
        actions.animate().cancel();
        float hiddenOffset = actions.getHeight() + 32 * getResources().getDisplayMetrics().density;
        actions.animate()
                .translationY(shown ? 0f : hiddenOffset)
                .alpha(shown ? IDLE_ALPHA : 0f)
                .setDuration(200)
                .withStartAction(() -> actions.setVisibility(View.VISIBLE))
                .withEndAction(() -> { if (!chromeShown) actions.setVisibility(View.INVISIBLE); })
                .start();
    }

    /** Brings the toolbar to full strength while the reader uses it, then lets it fade back. */
    private void wakeActions() {
        if (keepChromeVisible) return;
        actions.removeCallbacks(dimActions);
        actions.animate().cancel();
        actions.setVisibility(View.VISIBLE);
        actions.setTranslationY(0f);
        actions.animate().alpha(1f).setDuration(120).start();
        actions.postDelayed(dimActions, 2500);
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
        if (actions != null) actions.removeCallbacks(dimActions);
        WebView webView = findViewById(R.id.articleBody);
        if (webView != null) {
            ViewGroup parent = (ViewGroup) webView.getParent();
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
                            startActivity(new Intent(this, CloudGroupsActivity.class)));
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
