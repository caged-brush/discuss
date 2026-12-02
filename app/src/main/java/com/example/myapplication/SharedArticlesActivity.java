package com.example.myapplication;

import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;
import java.util.List;

public class SharedArticlesActivity extends SignedInActivity {
    private String groupId;
    private ArticlesAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        groupId = getIntent().getStringExtra(GroupChatActivity.EXTRA_GROUP_ID);
        String groupName = groupId == null ? null : db.getGroupName(groupId, currentUid);
        if (groupName == null) {
            showMessage(getString(R.string.group_unavailable));
            finish();
            return;
        }

        ScreenLayout.showPage(this, R.layout.activity_shared_articles, getString(R.string.shared_articles));
        MaterialToolbar toolbar = findViewById(R.id.screenToolbar);
        toolbar.setSubtitle(groupName);
        RecyclerView list = findViewById(R.id.sharedArticlesList);
        adapter = new ArticlesAdapter();
        adapter.setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
        list.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        // Re-read counts when returning from a discussion.
        List<SharedArticle> articles = new ArrayList<>();
        try (Cursor cursor = db.getSharedArticles(groupId, currentUid)) {
            while (cursor.moveToNext()) {
                String url = cursor.getString(2);
                if (ArticleView.isArticleUrl(url)) {
                    articles.add(new SharedArticle(cursor.getLong(0), cursor.getString(1), url, cursor.getInt(3)));
                }
            }
        }
        findViewById(R.id.sharedArticlesEmpty).setVisibility(articles.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.submitList(articles);
    }

    private static final class SharedArticle {
        final long messageId;
        final String title;
        final String url;
        final int replyCount;

        SharedArticle(long messageId, String title, String url, int replyCount) {
            this.messageId = messageId;
            this.title = title;
            this.url = url;
            this.replyCount = replyCount;
        }
    }

    private final class ArticlesAdapter extends ListAdapter<SharedArticle, ArticleHolder> {
        ArticlesAdapter() {
            super(new DiffUtil.ItemCallback<SharedArticle>() {
                @Override
                public boolean areItemsTheSame(@NonNull SharedArticle oldItem, @NonNull SharedArticle newItem) {
                    return oldItem.messageId == newItem.messageId;
                }

                @Override
                public boolean areContentsTheSame(@NonNull SharedArticle oldItem, @NonNull SharedArticle newItem) {
                    return oldItem.replyCount == newItem.replyCount
                            && oldItem.title.equals(newItem.title) && oldItem.url.equals(newItem.url);
                }
            });
        }

        @NonNull
        @Override
        public ArticleHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ArticleHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_shared_article, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ArticleHolder holder, int position) {
            SharedArticle article = getItem(position);
            holder.title.setText(article.title);
            holder.itemView.setOnClickListener(view ->
                    startActivity(ArticleView.intent(SharedArticlesActivity.this, article.title, article.url, null, null)));
            String replies = getResources().getQuantityString(
                    R.plurals.shared_article_replies, article.replyCount, article.replyCount);
            holder.discussion.setText(getString(R.string.shared_article_discussion, replies));
            holder.discussion.setOnClickListener(view ->
                    startActivity(GroupChatActivity.discussionIntent(
                            SharedArticlesActivity.this, groupId, article.messageId)));
        }
    }

    private static final class ArticleHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView discussion;

        ArticleHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.sharedArticleTitle);
            discussion = itemView.findViewById(R.id.sharedArticleDiscussion);
        }
    }
}
