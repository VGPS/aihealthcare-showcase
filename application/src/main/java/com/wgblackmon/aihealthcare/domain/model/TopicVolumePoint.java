package com.wgblackmon.aihealthcare.domain.model;

/**
 * Immutable domain record for one (topic, month) article-count data point.
 *
 * <p>Used to render a topic-volume-over-time view — e.g. "General AI Healthcare
 * News: 2026-06, 412 articles" — without any LLM involvement; purely a SQL
 * {@code GROUP BY topic, month} aggregate over {@code news_articles.published_at}.
 *
 * @param topic the topic name as stored on {@code NewsArticleEntity.topic}
 * @param month the calendar month label, formatted {@code yyyy-MM}
 * @param count the number of articles published in that topic during that month
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
public record TopicVolumePoint(String topic, String month, long count) {

    public TopicVolumePoint {
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("topic must not be null or blank");
        }
        if (month == null || month.isBlank()) {
            throw new IllegalArgumentException("month must not be null or blank");
        }
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative");
        }
    }
}
