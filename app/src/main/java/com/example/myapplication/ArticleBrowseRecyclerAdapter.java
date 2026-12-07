package com.example.myapplication;

import android.net.Uri;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.kwabenaberko.newsapilib.models.Article;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

final class ArticleBrowseRecyclerAdapter extends ListAdapter<Article, ArticleBrowseRecyclerAdapter.ArticleHolder> {
    ArticleBrowseRecyclerAdapter() {
        super(new DiffUtil.ItemCallback<Article>() {
            @Override
            public boolean areItemsTheSame(@NonNull Article oldItem, @NonNull Article newItem) {
                return oldItem.getUrl().equals(newItem.getUrl());
            }

            @Override
            public boolean areContentsTheSame(@NonNull Article oldItem, @NonNull Article newItem) {
                return Objects.equals(oldItem.getTitle(), newItem.getTitle())
                        && Objects.equals(oldItem.getDescription(), newItem.getDescription())
                        && Objects.equals(oldItem.getAuthor(), newItem.getAuthor())
                        && Objects.equals(oldItem.getPublishedAt(), newItem.getPublishedAt())
                        && Objects.equals(sourceLabel(oldItem), sourceLabel(newItem));
            }
        });
    }

    private String unlockPlace;

    /** Stories opened from the map record this place, which wakes sealed legends there. */
    void setUnlockPlace(String place) {
        unlockPlace = place;
    }

    private java.util.Map<String, Integer> whisperCounts = new java.util.HashMap<>();

    /** How many whispers sit beneath each news story, keyed by {@link Whispers#key}. */
    void setWhisperCounts(java.util.Map<String, Integer> counts) {
        whisperCounts = counts;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ArticleHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ArticleHolder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.article_browse_recycler_view_model, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ArticleHolder holder, int position) {
        Article article = getItem(position);
        String title = article.getTitle();
        String description = article.getDescription();
        CharSequence published = publishedAgo(article.getPublishedAt());
        holder.source.setText(published == null ? sourceLabel(article) : holder.itemView.getContext()
                .getString(R.string.news_published_ago, sourceLabel(article), published));
        holder.title.setText(title == null || title.trim().isEmpty() ? article.getUrl() : title);
        holder.description.setText(description);
        holder.description.setVisibility(description == null || description.trim().isEmpty()
                ? View.GONE : View.VISIBLE);
        Integer whispers = article.getUrl() == null ? null : whisperCounts.get(Whispers.key(article.getUrl()));
        if (whispers == null || whispers == 0) {
            holder.whispers.setVisibility(View.GONE);
        } else {
            holder.whispers.setText(holder.itemView.getContext().getString(R.string.whisper_count, whispers));
            holder.whispers.setVisibility(View.VISIBLE);
        }
        holder.itemView.setOnClickListener(view -> view.getContext().startActivity(ArticleView.intent(
                view.getContext(), title, article.getUrl(), article.getAuthor(), description)
                .putExtra(ArticleView.EXTRA_UNLOCK, unlockPlace)));
    }

    /** NewsAPI timestamps look like 2026-12-01T14:05:00Z; returns "3 hr. ago", or null if unreadable. */
    static CharSequence publishedAgo(String publishedAt) {
        if (publishedAt == null) return null;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        Date date = format.parse(publishedAt, new ParsePosition(0));
        if (date == null) return null;
        long now = System.currentTimeMillis();
        return DateUtils.getRelativeTimeSpanString(Math.min(date.getTime(), now), now,
                DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE);
    }

    private static String sourceLabel(Article article) {
        String name = article.getSource() == null ? null : article.getSource().getName();
        return name == null || name.trim().isEmpty() ? Uri.parse(article.getUrl()).getHost() : name.trim();
    }

    static final class ArticleHolder extends RecyclerView.ViewHolder {
        final TextView source;
        final TextView title;
        final TextView description;
        final TextView whispers;

        ArticleHolder(View view) {
            super(view);
            whispers = view.findViewById(R.id.newsWhispers);
            source = view.findViewById(R.id.newsSource);
            title = view.findViewById(R.id.article_browse_recycler_article_title);
            description = view.findViewById(R.id.article_browse_recycler_thumbnail_text);
        }
    }
}
