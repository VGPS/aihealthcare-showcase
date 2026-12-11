package com.wgblackmon.aihealthcare.domain.service;

import java.util.List;

/**
 * Pure-Java domain service that detects same-story duplicate articles
 * reaching storage under different URLs.
 *
 * <p>Some wire stories are harvested twice through two different feed
 * drivers for the same underlying article — most commonly a direct
 * publisher RSS feed (clean canonical URL) and a Google-News-RSS-search
 * driver (an opaque {@code news.google.com} redirect URL for the same
 * story). Since {@link com.wgblackmon.aihealthcare.infrastructure.persistence.ArticleStorageAdapter}
 * deduplicates by exact URL match, these two rows are both persisted,
 * each with its own distinct {@code articleId} — and an LLM asked to cite
 * one of them by ID can end up citing a value that doesn't match either
 * row's exact identifier, which drops the citation during wiki
 * compilation's source resolution.
 *
 * <p>This service provides the normalized-title comparison used as a
 * secondary dedup check, in addition to the existing URL-based check.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-11
 * @updated 2026-12-11
 */
public class ArticleDeduplicator {

    /**
     * Returns {@code true} if any candidate title's normalized form exactly
     * matches the normalized form of the given title.
     *
     * @param title            the title of the article being considered for storage
     * @param candidateTitles  titles of articles already persisted within the comparison window
     * @return {@code true} if a same-day normalized-title match exists
     */
    public boolean isDuplicateTitle(String title, List<String> candidateTitles) {
        String targetKey = normalizeTitle(title);
        if (targetKey.isEmpty()) {
            return false;
        }
        for (String candidateTitle : candidateTitles) {
            if (targetKey.equals(normalizeTitle(candidateTitle))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Normalizes a title for exact-match comparison: lowercase, strip all
     * non-alphanumeric characters, collapse whitespace.
     *
     * @param title the raw title; may be {@code null}
     * @return the normalized key, or an empty string if {@code title} is null/blank
     */
    public String normalizeTitle(String title) {
        if (title == null || title.isBlank()) {
            return "";
        }
        return title.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim();
    }
}
