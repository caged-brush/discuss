package com.example.myapplication;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** One line of the digest conversation. The screen turns each type into text. */
final class DigestEntry {
    enum Type {
        /** The assistant's opening message. */
        GREETING,
        /** The user tapped a topic. */
        USER_TOPIC,
        /** The user typed a question. */
        USER_TEXT,
        /** A reply: the digest or an answer. */
        ASSISTANT,
        /** The articles behind a digest, tappable. */
        SOURCES,
        STATUS_FETCHING,
        STATUS_SUMMARIZING,
        STATUS_THINKING,
        /** The AI is not connected, so a plain digest is shown. */
        NOTICE_NO_AI,
        /** The AI is not connected, so questions cannot be answered. */
        NOTICE_NO_AI_QUESTION,
        /** A question arrived before any topic was chosen. */
        NOTICE_PICK_TOPIC,
        /** The topic had no articles today. */
        EMPTY_TOPIC,
        ERROR_NEWS,
        /** No NewsAPI key was configured. */
        ERROR_NEWS_KEY,
        ERROR_AI
    }

    private static final AtomicLong NEXT_ID = new AtomicLong();

    final long id = NEXT_ID.incrementAndGet();
    final Type type;
    final NewsTopic topic;
    final String text;
    final List<NewsItem> items;
    final AiException.Kind errorKind;
    final String errorDetail;
    final int count;

    private DigestEntry(Type type, NewsTopic topic, String text, List<NewsItem> items,
                        AiException.Kind errorKind, String errorDetail, int count) {
        this.type = type;
        this.topic = topic;
        this.text = text;
        this.items = items;
        this.errorKind = errorKind;
        this.errorDetail = errorDetail;
        this.count = count;
    }

    boolean isFromUser() {
        return type == Type.USER_TOPIC || type == Type.USER_TEXT;
    }

    static DigestEntry greeting() {
        return new DigestEntry(Type.GREETING, null, null, null, null, null, 0);
    }

    static DigestEntry userTopic(NewsTopic topic) {
        return new DigestEntry(Type.USER_TOPIC, topic, null, null, null, null, 0);
    }

    static DigestEntry userText(String text) {
        return new DigestEntry(Type.USER_TEXT, null, text, null, null, null, 0);
    }

    static DigestEntry assistant(String text) {
        return new DigestEntry(Type.ASSISTANT, null, text, null, null, null, 0);
    }

    static DigestEntry sources(List<NewsItem> items) {
        return new DigestEntry(Type.SOURCES, null, null, items, null, null, 0);
    }

    static DigestEntry fetching(NewsTopic topic) {
        return new DigestEntry(Type.STATUS_FETCHING, topic, null, null, null, null, 0);
    }

    static DigestEntry summarizing(int articleCount) {
        return new DigestEntry(Type.STATUS_SUMMARIZING, null, null, null, null, null, articleCount);
    }

    static DigestEntry thinking() {
        return new DigestEntry(Type.STATUS_THINKING, null, null, null, null, null, 0);
    }

    static DigestEntry noAi() {
        return new DigestEntry(Type.NOTICE_NO_AI, null, null, null, null, null, 0);
    }

    static DigestEntry noAiQuestion() {
        return new DigestEntry(Type.NOTICE_NO_AI_QUESTION, null, null, null, null, null, 0);
    }

    static DigestEntry pickTopic() {
        return new DigestEntry(Type.NOTICE_PICK_TOPIC, null, null, null, null, null, 0);
    }

    static DigestEntry emptyTopic(NewsTopic topic) {
        return new DigestEntry(Type.EMPTY_TOPIC, topic, null, null, null, null, 0);
    }

    static DigestEntry newsError() {
        return new DigestEntry(Type.ERROR_NEWS, null, null, null, null, null, 0);
    }

    static DigestEntry newsKeyMissing() {
        return new DigestEntry(Type.ERROR_NEWS_KEY, null, null, null, null, null, 0);
    }

    static DigestEntry aiError(AiException error) {
        return new DigestEntry(Type.ERROR_AI, null, null, null, error.kind, error.getMessage(), 0);
    }
}
