package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

public class ArticleBrowse extends SignedInActivity {
    private NewsRecommendations recommendations;
    private ArticleBrowseRecyclerAdapter adapter;
    private News_Fetcher news;
    private RecyclerView recycler;
    private TextView updated;
    private TextView interestsHint;
    private ExtendedFloatingActionButton scan;
    private MaterialButton sourceButton;
    /** True from a tap on Refresh until that fetch finishes, so only user refreshes are announced. */
    private boolean userRefresh;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        ScreenLayout.showTab(this, R.layout.activity_article_browse, R.id.navNews);

        recycler = findViewById(R.id.article_browse_recycler);
        adapter = new ArticleBrowseRecyclerAdapter();
        recycler.setAdapter(adapter);
        recommendations = new NewsRecommendations(this, currentUid);
        updated = findViewById(R.id.newsUpdated);
        interestsHint = findViewById(R.id.newsInterestsHint);
        scan = findViewById(R.id.scanPrintedArticle);
        scan.setOnClickListener(view -> startActivity(new Intent(this, ScanArticleActivity.class)));
        recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView view, int dx, int dy) {
                if (dy > 8 && scan.isExtended()) scan.shrink();
                else if (dy < -8 && !scan.isExtended()) scan.extend();
            }
        });
        if (savedInstanceState != null) userRefresh = savedInstanceState.getBoolean("userRefresh");
        setUpRealm();
        showDisclosureOnce();
        buildInterestChips();

        sourceButton = findViewById(R.id.newsSourceButton);
        sourceButton.setOnClickListener(view -> showSourceDialog());
        updateSourceButton();

        TextView status = findViewById(R.id.articleStatus);
        news = new ViewModelProvider(this).get(News_Fetcher.class);
        MaterialButton refresh = findViewById(R.id.article_browse_refresh_button);
        View progress = findViewById(R.id.newsProgress);
        news.getFeed().observe(this, feed -> {
            updateRanking();
            updateSourceButton();
            progress.setVisibility(feed.loading ? View.VISIBLE : View.GONE);
            refresh.setEnabled(!feed.loading);
            refresh.setText(feed.failed ? R.string.action_retry : R.string.refresh_articles);
            status.setText(feed.failed ? R.string.article_load_error : R.string.no_articles);
            status.setVisibility(feed.failed && feed.articles.isEmpty()
                    || (!feed.loading && !feed.failed && feed.articles.isEmpty()) ? View.VISIBLE : View.GONE);
            showFreshness(feed);
            if (userRefresh && !feed.loading) {
                userRefresh = false;
                announceRefresh(feed);
            }
        });

        refresh.setOnClickListener(view -> {
            userRefresh = true;
            news.fetchArticles(NewsRecommendations.QUERY);
        });
        if (news.getFeed().getValue() == null) news.fetchArticles(NewsRecommendations.QUERY);
    }

    /** People who signed up before the notice existed see it once, so nobody misses it. */
    private void showDisclosureOnce() {
        android.content.SharedPreferences prefs = getSharedPreferences("disclosure", MODE_PRIVATE);
        if (prefs.getBoolean("accepted", false)) return;
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.disclosure_title)
                .setMessage(R.string.disclosure_body)
                .setCancelable(false)
                .setPositiveButton(R.string.disclosure_accept, (dialog, item) ->
                        prefs.edit().putBoolean("accepted", true).apply())
                .show();
    }

    /** Surface / Beneath switch. Beneath recolors the whole app, so choosing it recreates the screen. */
    private void setUpRealm() {
        boolean beneath = Realm.beneath(this);
        MaterialButtonToggleGroup toggle = findViewById(R.id.realmToggle);
        toggle.check(beneath ? R.id.realmBeneath : R.id.realmSurface);
        toggle.addOnButtonCheckedListener((group, id, checked) -> {
            boolean wantsBeneath = id == R.id.realmBeneath;
            if (!checked || wantsBeneath == Realm.beneath(this)) return;
            Realm.set(this, wantsBeneath);
            recreate();
        });
        findViewById(R.id.newsControls).setVisibility(beneath ? View.GONE : View.VISIBLE);
        recycler.setVisibility(beneath ? View.GONE : View.VISIBLE);
        findViewById(R.id.beneathScroll).setVisibility(beneath ? View.VISIBLE : View.GONE);
        if (beneath) findViewById(R.id.articleStatus).setVisibility(View.GONE);
    }

    private void loadBeneath() {
        TextView status = findViewById(R.id.beneathStatus);
        LinearLayout list = findViewById(R.id.beneathList);
        status.setText(R.string.beneath_loading);
        status.setVisibility(View.VISIBLE);
        BeneathLoader.load(currentUid, posts -> {
            if (isFinishing() || !Realm.beneath(this)) return;
            list.removeAllViews();
            if (posts == null) {
                status.setText(R.string.beneath_failed);
                return;
            }
            status.setVisibility(posts.isEmpty() ? View.VISIBLE : View.GONE);
            status.setText(R.string.beneath_empty);
            for (BeneathLoader.Post post : posts) {
                View card = getLayoutInflater().inflate(R.layout.item_beneath_post, list, false);
                ((TextView) card.findViewById(R.id.beneathTag)).setText(post.tag.display(this));
                ((TextView) card.findViewById(R.id.beneathTitle)).setText(post.title);
                String text = post.text == null ? "" : post.text.trim();
                ((TextView) card.findViewById(R.id.beneathExcerpt))
                        .setText(text.length() > 220 ? text.substring(0, 220) + "…" : text);
                ((TextView) card.findViewById(R.id.beneathMeta))
                        .setText(getString(R.string.beneath_post_meta, post.roomName));
                card.setOnClickListener(view -> startActivity(CloudGroups.address(
                        new Intent(this, ScannedArticleActivity.class),
                        CloudGroups.root().child("syncedGroups").child(post.owner).child(post.room))
                        .putExtra(CloudGroups.ARTICLE, post.id)));
                list.addView(card);
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("userRefresh", userRefresh);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        if (Realm.beneath(this)) loadBeneath();
        updateRanking();
        // Keep "Updated 5 min ago" honest when the reader comes back to the tab.
        News_Fetcher.Feed feed = news.getFeed().getValue();
        if (feed != null) showFreshness(feed);
    }

    /** Topic chips sit on the page itself, so tuning the feed is one tap rather than a hidden dialog. */
    private void buildInterestChips() {
        ChipGroup chips = findViewById(R.id.newsInterestChips);
        Set<String> interests = recommendations.interests();
        for (String topic : NewsRecommendations.TOPICS) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_interest_chip, chips, false);
            chip.setText(topic);
            chip.setChecked(interests.contains(topic));
            chip.setOnCheckedChangeListener((button, checked) -> {
                Set<String> selected = recommendations.interests();
                if (checked) selected.add(topic);
                else selected.remove(topic);
                recommendations.setInterests(selected);
                showInterestHint(selected.size());
                updateRanking();
                showTop();
            });
            chips.addView(chip);
        }
        showInterestHint(interests.size());
    }

    private void showInterestHint(int count) {
        interestsHint.setText(count == 0 ? getString(R.string.news_interests_hint)
                : getResources().getQuantityString(R.plurals.news_interests_active, count, count));
    }

    private void showFreshness(News_Fetcher.Feed feed) {
        if (feed.loading) {
            updated.setText(R.string.news_updating);
            return;
        }
        if (feed.updatedAt == 0) {
            updated.setText(feed.failed ? R.string.article_load_error : R.string.news_updated_never);
            return;
        }
        String clock = DateFormat.getTimeFormat(this).format(new Date(feed.updatedAt));
        long now = System.currentTimeMillis();
        if (feed.failed) {
            updated.setText(getString(R.string.news_updated_stale, clock));
        } else if (now - feed.updatedAt < DateUtils.MINUTE_IN_MILLIS) {
            updated.setText(getString(R.string.news_updated_just_now, clock));
        } else {
            CharSequence ago = DateUtils.getRelativeTimeSpanString(feed.updatedAt, now,
                    DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE);
            updated.setText(getString(R.string.news_updated_at, ago, clock));
        }
    }

    private void announceRefresh(News_Fetcher.Feed feed) {
        View root = findViewById(R.id.main);
        Snackbar bar;
        if (feed.failed) {
            bar = Snackbar.make(root, R.string.news_refresh_failed, Snackbar.LENGTH_LONG)
                    .setAction(R.string.action_retry, view -> {
                        userRefresh = true;
                        news.fetchArticles(NewsRecommendations.QUERY);
                    });
        } else {
            String clock = DateFormat.getTimeFormat(this).format(new Date(feed.updatedAt));
            int count = feed.articles.size();
            bar = Snackbar.make(root, getResources().getQuantityString(R.plurals.news_refreshed,
                    count, clock, count), Snackbar.LENGTH_LONG);
            showTop();
        }
        bar.setAnchorView(scan).show();
    }

    /** "Source: Auto (GNews)" or "Source: The Guardian", so it is clear where the articles came from. */
    private void updateSourceButton() {
        NewsHub hub = NewsHub.shared();
        String label;
        if (NewsHub.AUTO.equals(hub.choice())) {
            String last = hub.lastProviderName();
            label = last == null ? getString(R.string.news_source_auto)
                    : getString(R.string.news_source_auto_via, last);
        } else {
            label = displayName(hub, hub.choice());
        }
        sourceButton.setText(getString(R.string.news_source_button, label));
    }

    private static String displayName(NewsHub hub, String id) {
        for (NewsProvider provider : hub.providers()) {
            if (provider.id().equals(id)) return provider.displayName();
        }
        return id;
    }

    /** Lets the reader pin one news service, or leave it on Auto so a used-up quota falls through. */
    private void showSourceDialog() {
        NewsHub hub = NewsHub.shared();
        List<NewsProvider> available = hub.configuredProviders();
        if (available.isEmpty()) {
            Snackbar.make(findViewById(R.id.main), R.string.news_source_none, Snackbar.LENGTH_LONG)
                    .setAnchorView(scan).show();
            return;
        }
        List<String> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        ids.add(NewsHub.AUTO);
        names.add(getString(R.string.news_source_auto_option));
        for (NewsProvider provider : available) {
            ids.add(provider.id());
            names.add(provider.displayName());
        }
        int checked = Math.max(0, ids.indexOf(hub.choice()));
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.news_source_title)
                .setSingleChoiceItems(names.toArray(new String[0]), checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (ids.get(which).equals(hub.choice())) return;
                    hub.setChoice(ids.get(which));
                    updateSourceButton();
                    userRefresh = true;
                    news.fetchArticles(NewsRecommendations.QUERY);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showTop() {
        recycler.scrollToPosition(0);
        AppBarLayout header = findViewById(R.id.newsHeader);
        header.setExpanded(true, true);
    }

    private void updateRanking() {
        News_Fetcher.Feed feed = news.getFeed().getValue();
        if (feed != null) adapter.submitList(recommendations.rank(feed.articles));
    }
}
