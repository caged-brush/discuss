package com.example.myapplication;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import java.util.Locale;

/** Shows the digest conversation: chat bubbles, plus a tappable list of sources. */
final class DigestAdapter extends ListAdapter<DigestEntry, RecyclerView.ViewHolder> {
    private static final int VIEW_BUBBLE = 0;
    private static final int VIEW_SOURCES = 1;

    DigestAdapter() {
        super(new DiffUtil.ItemCallback<DigestEntry>() {
            @Override
            public boolean areItemsTheSame(@NonNull DigestEntry oldItem, @NonNull DigestEntry newItem) {
                return oldItem.id == newItem.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull DigestEntry oldItem, @NonNull DigestEntry newItem) {
                // Entries are immutable and replaced rather than edited
                return oldItem == newItem;
            }
        });
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type == DigestEntry.Type.SOURCES ? VIEW_SOURCES : VIEW_BUBBLE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_SOURCES) {
            return new SourcesHolder(inflater.inflate(R.layout.item_digest_sources, parent, false));
        }
        return new BubbleHolder(inflater.inflate(R.layout.item_chat_message, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        DigestEntry entry = getItem(position);
        if (holder instanceof SourcesHolder) {
            bindSources((SourcesHolder) holder, entry);
        } else {
            bindBubble((BubbleHolder) holder, entry);
        }
    }

    private void bindBubble(BubbleHolder holder, DigestEntry entry) {
        Context context = holder.itemView.getContext();
        boolean fromUser = entry.isFromUser();
        boolean error = entry.type == DigestEntry.Type.ERROR_NEWS
                || entry.type == DigestEntry.Type.ERROR_NEWS_KEY
                || entry.type == DigestEntry.Type.ERROR_AI;
        boolean status = entry.type == DigestEntry.Type.STATUS_FETCHING
                || entry.type == DigestEntry.Type.STATUS_SUMMARIZING
                || entry.type == DigestEntry.Type.STATUS_THINKING;

        holder.row.setGravity((fromUser ? Gravity.END : Gravity.START) | Gravity.TOP);
        holder.avatar.setVisibility(fromUser ? View.GONE : View.VISIBLE);
        holder.initial.setText(R.string.digest_ai_initial);
        holder.bubble.setCardBackgroundColor(MaterialColors.getColor(holder.bubble,
                fromUser ? com.google.android.material.R.attr.colorPrimaryContainer
                        : error ? com.google.android.material.R.attr.colorErrorContainer
                        : com.google.android.material.R.attr.colorSurfaceContainer));
        holder.body.setTextColor(MaterialColors.getColor(holder.body,
                fromUser ? com.google.android.material.R.attr.colorOnPrimaryContainer
                        : error ? com.google.android.material.R.attr.colorOnErrorContainer
                        : com.google.android.material.R.attr.colorOnSurface));
        // Digests are long, so let bubbles use most of the width (screen minus padding and avatar)
        float density = context.getResources().getDisplayMetrics().density;
        holder.body.setMaxWidth(context.getResources().getDisplayMetrics().widthPixels
                - Math.round(104 * density));
        holder.body.setTypeface(null, status ? Typeface.ITALIC : Typeface.NORMAL);
        holder.body.setText(textFor(context, entry));
        // Replies can be copied
        holder.body.setTextIsSelectable(entry.type == DigestEntry.Type.ASSISTANT);
    }

    private static CharSequence textFor(Context context, DigestEntry entry) {
        switch (entry.type) {
            case GREETING:
                return context.getString(R.string.digest_greeting);
            case USER_TOPIC:
                return context.getString(R.string.digest_topic_chip, entry.topic.emoji,
                        context.getString(entry.topic.labelRes));
            case USER_TEXT:
                return entry.text;
            case ASSISTANT:
                return render(entry.text);
            case STATUS_FETCHING:
                return context.getString(R.string.digest_fetching, topicName(context, entry));
            case STATUS_SUMMARIZING:
                return context.getResources().getQuantityString(R.plurals.digest_summarizing,
                        entry.count, entry.count);
            case STATUS_THINKING:
                return context.getString(R.string.digest_thinking);
            case NOTICE_NO_AI:
                return context.getString(R.string.digest_no_ai);
            case NOTICE_NO_AI_QUESTION:
                return context.getString(R.string.digest_no_ai_question);
            case NOTICE_PICK_TOPIC:
                return context.getString(R.string.digest_pick_topic);
            case EMPTY_TOPIC:
                return context.getString(R.string.digest_empty, topicName(context, entry));
            case ERROR_NEWS:
                return context.getString(R.string.digest_error_news);
            case ERROR_NEWS_KEY:
                return context.getString(R.string.news_key_missing);
            case ERROR_AI:
                return errorText(context, entry);
            default:
                return "";
        }
    }

    private static String topicName(Context context, DigestEntry entry) {
        return context.getString(entry.topic.labelRes).toLowerCase(Locale.getDefault());
    }

    private static String errorText(Context context, DigestEntry entry) {
        switch (entry.errorKind) {
            case AUTH:
                return context.getString(R.string.digest_error_auth);
            case BALANCE:
                return context.getString(R.string.digest_error_balance);
            case RATE_LIMIT:
                return context.getString(R.string.digest_error_rate);
            case SERVER:
                return context.getString(R.string.digest_error_server);
            case NETWORK:
                return context.getString(R.string.digest_error_network);
            case NOT_CONFIGURED:
                return context.getString(R.string.digest_no_ai);
            case BAD_REQUEST:
                return context.getString(R.string.digest_error_request, entry.errorDetail);
            case BAD_RESPONSE:
            default:
                return context.getString(R.string.digest_error_response);
        }
    }

    /** Applies the bold ranges found by {@link SimpleMarkdown}. */
    private static CharSequence render(String markdown) {
        SimpleMarkdown.Result result = SimpleMarkdown.parse(markdown);
        SpannableStringBuilder text = new SpannableStringBuilder(result.text);
        for (int[] range : result.bold) {
            text.setSpan(new StyleSpan(Typeface.BOLD), range[0], range[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    private void bindSources(SourcesHolder holder, DigestEntry entry) {
        Context context = holder.itemView.getContext();
        LayoutInflater inflater = LayoutInflater.from(context);
        holder.list.removeAllViews();
        int number = 1;
        for (NewsItem item : entry.items) {
            TextView row = (TextView) inflater.inflate(R.layout.item_digest_source_row, holder.list, false);
            String title = DigestPrompt.oneLine(item.title);
            boolean hasSource = item.source != null && !item.source.trim().isEmpty();
            row.setText(hasSource
                    ? context.getString(R.string.digest_source_row, number, title, item.source.trim())
                    : context.getString(R.string.digest_source_plain, number, title));
            row.setOnClickListener(view -> context.startActivity(ArticleView.intent(
                    context, item.title, item.url, item.author, item.description)));
            holder.list.addView(row);
            number++;
        }
    }

    static final class BubbleHolder extends RecyclerView.ViewHolder {
        final LinearLayout row;
        final View avatar;
        final TextView initial;
        final MaterialCardView bubble;
        final TextView body;

        BubbleHolder(View view) {
            super(view);
            row = (LinearLayout) view;
            avatar = view.findViewById(R.id.messageAvatar);
            initial = view.findViewById(R.id.messageInitial);
            bubble = view.findViewById(R.id.messageBubble);
            body = view.findViewById(R.id.tvMessage);
        }
    }

    static final class SourcesHolder extends RecyclerView.ViewHolder {
        final LinearLayout list;

        SourcesHolder(View view) {
            super(view);
            list = view.findViewById(R.id.digestSourceList);
        }
    }
}
