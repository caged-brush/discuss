package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class NewsDigestViewModelTest {
    @Rule
    public InstantLiveDataRule instantTasks = new InstantLiveDataRule();

    private FakeNews news;
    private FakeAi ai;
    private NewsDigestViewModel model;

    private static NewsItem item(String title) {
        return new NewsItem(title, "Daily News", "About " + title + ". More detail.",
                "https://example.com/" + title.hashCode(), null, "2026-11-18T09:30:00Z");
    }

    private static NewsTopic topic(String category) {
        for (NewsTopic topic : NewsTopic.ALL) {
            if (topic.category.equals(category)) return topic;
        }
        throw new AssertionError(category);
    }

    @Before
    public void setUp() {
        news = new FakeNews();
        news.articles = Arrays.asList(item("Team wins the cup"), item("Star signs new deal"));
        ai = new FakeAi();
        model = new NewsDigestViewModel(news, ai, "English");
    }

    private List<DigestEntry.Type> types() {
        List<DigestEntry.Type> result = new ArrayList<>();
        for (DigestEntry entry : model.getEntries().getValue()) result.add(entry.type);
        return result;
    }

    private DigestEntry last() {
        List<DigestEntry> entries = model.getEntries().getValue();
        return entries.get(entries.size() - 1);
    }

    @Test
    public void startsWithAGreeting() {
        assertEquals(Arrays.asList(DigestEntry.Type.GREETING), types());
        assertFalse(model.getBusy().getValue());
    }

    @Test
    public void pickingATopicFetchesItsHeadlinesAndShowsTheAiDigest() {
        model.selectTopic(topic("sports"));

        assertEquals("sports", news.lastCategory);
        assertEquals(Arrays.asList(DigestEntry.Type.GREETING, DigestEntry.Type.USER_TOPIC,
                DigestEntry.Type.ASSISTANT, DigestEntry.Type.SOURCES), types());
        List<DigestEntry> entries = model.getEntries().getValue();
        assertEquals("sports", entries.get(1).topic.category);
        assertEquals(ai.reply, entries.get(2).text);
        assertEquals(2, entries.get(3).items.size());
        assertFalse(model.getBusy().getValue());

        List<AiMessage> sent = ai.requests.get(0);
        assertEquals(2, sent.size());
        assertEquals(AiMessage.SYSTEM, sent.get(0).role);
        assertTrue(sent.get(0).content.contains("today's sports articles"));
        assertTrue(sent.get(0).content.contains("[1] Team wins the cup"));
        assertEquals("Give me today's digest of the sports news.", sent.get(1).content);
    }

    @Test
    public void withoutAnAiKeyTheHeadlinesAreShownInstead() {
        ai.configured = false;

        model.selectTopic(topic("technology"));

        assertEquals(Arrays.asList(DigestEntry.Type.GREETING, DigestEntry.Type.USER_TOPIC,
                DigestEntry.Type.NOTICE_NO_AI, DigestEntry.Type.ASSISTANT,
                DigestEntry.Type.SOURCES), types());
        assertTrue(model.getEntries().getValue().get(3).text.contains("**Team wins the cup**"));
        assertTrue(ai.requests.isEmpty());
        assertFalse(model.getBusy().getValue());
    }

    @Test
    public void anAiFailureExplainsItAndStillShowsTheHeadlines() {
        ai.error = new AiException(AiException.Kind.AUTH, "bad key");

        model.selectTopic(topic("sports"));

        assertEquals(Arrays.asList(DigestEntry.Type.GREETING, DigestEntry.Type.USER_TOPIC,
                DigestEntry.Type.ERROR_AI, DigestEntry.Type.ASSISTANT,
                DigestEntry.Type.SOURCES), types());
        assertEquals(AiException.Kind.AUTH, model.getEntries().getValue().get(2).errorKind);
        assertFalse(model.getBusy().getValue());
    }

    @Test
    public void aNewsFailureCanBeRetried() {
        news.error = new IOException("offline");
        model.selectTopic(topic("sports"));
        assertEquals(DigestEntry.Type.ERROR_NEWS, last().type);
        assertFalse(model.getBusy().getValue());

        news.error = null;
        model.selectTopic(topic("sports"));
        assertEquals(DigestEntry.Type.SOURCES, last().type);
    }

    @Test
    public void aMissingNewsKeyGetsItsOwnMessageAndCanBeRetried() {
        news.error = new NewsApiService.MissingKeyException();
        model.selectTopic(topic("sports"));
        assertEquals(DigestEntry.Type.ERROR_NEWS_KEY, last().type);
        assertFalse(model.getBusy().getValue());
        assertTrue(ai.requests.isEmpty());

        news.error = null;
        model.selectTopic(topic("sports"));
        assertEquals(DigestEntry.Type.SOURCES, last().type);
    }

    @Test
    public void aTopicWithoutUsableArticlesSaysSo() {
        news.articles = Arrays.asList(item("[Removed]"), null);

        model.selectTopic(topic("health"));

        assertEquals(DigestEntry.Type.EMPTY_TOPIC, last().type);
        assertEquals("health", last().topic.category);
        assertTrue(ai.requests.isEmpty());
        assertFalse(model.getBusy().getValue());
    }

    @Test
    public void followUpQuestionsCarryTheConversationAndTheArticles() {
        model.selectTopic(topic("sports"));
        ai.reply = "The cup went to the home side [1].";

        model.ask("  Who won the cup?  ");

        List<DigestEntry> entries = model.getEntries().getValue();
        assertEquals(DigestEntry.Type.USER_TEXT, entries.get(entries.size() - 2).type);
        assertEquals("Who won the cup?", entries.get(entries.size() - 2).text);
        assertEquals(DigestEntry.Type.ASSISTANT, last().type);
        assertEquals("The cup went to the home side [1].", last().text);

        List<AiMessage> sent = ai.requests.get(1);
        assertEquals(4, sent.size());
        assertTrue(sent.get(0).content.contains("[2] Star signs new deal"));
        assertEquals(AiMessage.USER, sent.get(1).role);
        assertEquals(AiMessage.ASSISTANT, sent.get(2).role);
        assertEquals("Who won the cup?", sent.get(3).content);
    }

    @Test
    public void askingBeforePickingATopicPointsToTheTopics() {
        model.ask("What happened today?");

        assertEquals(Arrays.asList(DigestEntry.Type.GREETING, DigestEntry.Type.USER_TEXT,
                DigestEntry.Type.NOTICE_PICK_TOPIC), types());
        assertTrue(ai.requests.isEmpty());
        assertFalse(model.getBusy().getValue());
    }

    @Test
    public void questionsNeedTheAi() {
        model.selectTopic(topic("sports"));
        ai.configured = false;

        model.ask("Anything else?");

        assertEquals(DigestEntry.Type.NOTICE_NO_AI_QUESTION, last().type);
        assertEquals(1, ai.requests.size());
    }

    @Test
    public void blankQuestionsAreIgnored() {
        model.selectTopic(topic("sports"));
        int before = model.getEntries().getValue().size();
        model.ask("   ");
        model.ask(null);
        assertEquals(before, model.getEntries().getValue().size());
    }

    @Test
    public void requestsAreIgnoredWhileOneIsRunning() {
        news.deferred = true;
        model.selectTopic(topic("sports"));
        assertTrue(model.getBusy().getValue());
        int running = model.getEntries().getValue().size();

        model.selectTopic(topic("science"));
        model.ask("Hello?");
        assertEquals(running, model.getEntries().getValue().size());

        news.complete();
        assertEquals(DigestEntry.Type.SOURCES, last().type);
        assertFalse(model.getBusy().getValue());
        assertEquals("sports", news.lastCategory);
    }

    @Test
    public void onlyTheLatestMessagesAreSentBack() {
        model.selectTopic(topic("sports"));
        for (int i = 0; i < 10; i++) {
            model.ask("Question " + i);
        }
        List<AiMessage> sent = ai.requests.get(ai.requests.size() - 1);
        // system prompt, up to the history limit, and the new question
        assertEquals(1 + NewsDigestViewModel.MAX_HISTORY_MESSAGES + 1, sent.size());
        assertEquals("Question 9", sent.get(sent.size() - 1).content);
        assertEquals("Question 3", sent.get(1).content);
    }

    @Test
    public void pickingANewTopicStartsAFreshConversation() {
        model.selectTopic(topic("sports"));
        model.ask("Who won?");

        model.selectTopic(topic("science"));

        List<AiMessage> sent = ai.requests.get(ai.requests.size() - 1);
        assertEquals(2, sent.size());
        assertTrue(sent.get(0).content.contains("today's science articles"));
    }

    // ------------------------------------------------------------------ fakes

    private static final class FakeNews implements NewsSource {
        List<NewsItem> articles = new ArrayList<>();
        Throwable error;
        boolean deferred;
        String lastCategory;
        private Callback pending;

        @Override
        public void fetchTopHeadlines(String category, int pageSize, Callback callback) {
            lastCategory = category;
            if (deferred) {
                pending = callback;
            } else {
                deliver(callback);
            }
        }

        void complete() {
            deferred = false;
            deliver(pending);
        }

        private void deliver(Callback callback) {
            if (error != null) {
                callback.onError(error);
            } else {
                callback.onArticles(articles);
            }
        }
    }

    private static final class FakeAi implements AiClient {
        boolean configured = true;
        String reply = "- Team wins the cup [1]";
        AiException error;
        final List<List<AiMessage>> requests = new ArrayList<>();

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public void chat(List<AiMessage> messages, Callback callback) {
            requests.add(new ArrayList<>(messages));
            if (error != null) {
                callback.onError(error);
            } else {
                callback.onReply(reply);
            }
        }
    }
}
