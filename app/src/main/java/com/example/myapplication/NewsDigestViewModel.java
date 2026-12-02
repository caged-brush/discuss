package com.example.myapplication;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The conversation behind the AI digest screen. Picking a topic fetches today's headlines and
 * asks the AI for a digest; after that the user can ask follow-up questions about the same
 * articles. It survives screen rotation, and it never touches Android views.
 */
final class NewsDigestViewModel extends ViewModel {
    static final int FETCH_COUNT = 20;
    /** Only the latest messages are sent back to the AI, which keeps requests small. */
    static final int MAX_HISTORY_MESSAGES = 12;

    private final NewsSource news;
    private final AiClient ai;
    private final String language;

    private final Object lock = new Object();
    private final List<DigestEntry> list = new ArrayList<>();
    private final MutableLiveData<List<DigestEntry>> entries = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);

    // Everything below is guarded by lock
    private boolean working;
    private NewsTopic topic;
    private List<NewsItem> items = Collections.emptyList();
    private final List<AiMessage> history = new ArrayList<>();

    /** @param language English name of the language the AI should answer in */
    NewsDigestViewModel(NewsSource news, AiClient ai, String language) {
        this.news = news;
        this.ai = ai;
        this.language = language;
        add(DigestEntry.greeting());
    }

    LiveData<List<DigestEntry>> getEntries() {
        return entries;
    }

    LiveData<Boolean> getBusy() {
        return busy;
    }

    /** Starts a digest for the chosen topic. Ignored while another request is running. */
    void selectTopic(NewsTopic selected) {
        synchronized (lock) {
            if (working) {
                return;
            }
            working = true;
            topic = selected;
            items = Collections.emptyList();
            history.clear();
        }
        busy.postValue(true);
        add(DigestEntry.userTopic(selected));
        DigestEntry status = add(DigestEntry.fetching(selected));

        news.fetchTopHeadlines(selected.category, FETCH_COUNT, new NewsSource.Callback() {
            @Override
            public void onArticles(List<NewsItem> articles) {
                List<NewsItem> cleaned = DigestPrompt.clean(articles);
                if (cleaned.isEmpty()) {
                    replace(status, DigestEntry.emptyTopic(selected));
                    finish();
                    return;
                }
                synchronized (lock) {
                    items = cleaned;
                }
                summarize(selected, cleaned, status);
            }

            @Override
            public void onError(Throwable error) {
                replace(status, error instanceof NewsApiService.MissingKeyException
                        ? DigestEntry.newsKeyMissing() : DigestEntry.newsError());
                finish();
            }
        });
    }

    private void summarize(NewsTopic selected, List<NewsItem> cleaned, DigestEntry status) {
        if (!ai.isConfigured()) {
            replace(status, DigestEntry.noAi());
            showOfflineDigest(cleaned);
            finish();
            return;
        }
        DigestEntry waiting = replace(status, DigestEntry.summarizing(cleaned.size()));
        String request = DigestPrompt.initialRequest(selected.promptName);
        List<AiMessage> messages = new ArrayList<>();
        messages.add(AiMessage.system(DigestPrompt.systemPrompt(selected.promptName, language, cleaned)));
        messages.add(AiMessage.user(request));

        ai.chat(messages, new AiClient.Callback() {
            @Override
            public void onReply(String text) {
                synchronized (lock) {
                    history.add(AiMessage.user(request));
                    history.add(AiMessage.assistant(text));
                }
                replace(waiting, DigestEntry.assistant(text));
                add(DigestEntry.sources(cleaned));
                finish();
            }

            @Override
            public void onError(AiException error) {
                // Still give the user the headlines when the AI fails
                replace(waiting, DigestEntry.aiError(error));
                showOfflineDigest(cleaned);
                finish();
            }
        });
    }

    private void showOfflineDigest(List<NewsItem> cleaned) {
        add(DigestEntry.assistant(OfflineDigest.summarize(cleaned)));
        add(DigestEntry.sources(cleaned));
    }

    /** Asks a follow-up question about the articles of the current topic. */
    void ask(String question) {
        String text = question == null ? "" : question.trim();
        if (text.isEmpty()) {
            return;
        }
        NewsTopic currentTopic;
        List<NewsItem> context;
        synchronized (lock) {
            if (working) {
                return;
            }
            currentTopic = topic;
            context = items;
            if (!context.isEmpty()) {
                working = true;
            }
        }
        add(DigestEntry.userText(text));
        if (context.isEmpty()) {
            add(DigestEntry.pickTopic());
            return;
        }
        busy.postValue(true);
        if (!ai.isConfigured()) {
            add(DigestEntry.noAiQuestion());
            finish();
            return;
        }
        DigestEntry waiting = add(DigestEntry.thinking());
        List<AiMessage> messages = new ArrayList<>();
        messages.add(AiMessage.system(DigestPrompt.systemPrompt(currentTopic.promptName, language, context)));
        synchronized (lock) {
            messages.addAll(history);
        }
        messages.add(AiMessage.user(text));

        ai.chat(messages, new AiClient.Callback() {
            @Override
            public void onReply(String reply) {
                synchronized (lock) {
                    history.add(AiMessage.user(text));
                    history.add(AiMessage.assistant(reply));
                    while (history.size() > MAX_HISTORY_MESSAGES) {
                        // Drop the oldest question and answer together
                        history.remove(0);
                        history.remove(0);
                    }
                }
                replace(waiting, DigestEntry.assistant(reply));
                finish();
            }

            @Override
            public void onError(AiException error) {
                replace(waiting, DigestEntry.aiError(error));
                finish();
            }
        });
    }

    private DigestEntry add(DigestEntry entry) {
        synchronized (lock) {
            list.add(entry);
            entries.postValue(new ArrayList<>(list));
        }
        return entry;
    }

    private DigestEntry replace(DigestEntry old, DigestEntry entry) {
        synchronized (lock) {
            int index = list.indexOf(old);
            if (index < 0) {
                list.add(entry);
            } else {
                list.set(index, entry);
            }
            entries.postValue(new ArrayList<>(list));
        }
        return entry;
    }

    private void finish() {
        synchronized (lock) {
            working = false;
        }
        busy.postValue(false);
    }
}
