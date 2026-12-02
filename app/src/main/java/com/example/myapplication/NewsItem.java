package com.example.myapplication;

/** One news article, reduced to what the digest needs. Independent of the NewsAPI library. */
final class NewsItem {
    final String title;
    final String source;
    final String description;
    final String url;
    final String author;
    /** ISO-8601 time as sent by NewsAPI, for example 2026-11-18T09:30:00Z. May be null. */
    final String publishedAt;

    NewsItem(String title, String source, String description, String url, String author,
             String publishedAt) {
        this.title = title;
        this.source = source;
        this.description = description;
        this.url = url;
        this.author = author;
        this.publishedAt = publishedAt;
    }

    /** The same article under a different title. */
    NewsItem withTitle(String newTitle) {
        return new NewsItem(newTitle, source, description, url, author, publishedAt);
    }
}
