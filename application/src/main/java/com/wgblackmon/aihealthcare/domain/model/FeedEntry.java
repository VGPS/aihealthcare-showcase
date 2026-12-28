package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * One item in a public registry feed (RSS-1): a single publicly visible registry record
 * reduced to structured fields only (never article text).
 *
 * @param id          globally unique, stable entry id (a URL ending in the record id)
 * @param title       record title as shown in the registry
 * @param linkUrl     page on this site that lists the record (carries campaign tags)
 * @param relatedUrl  link to the original source (filing, article), or null
 * @param published   record creation time
 * @param updated     record last-change time
 * @param summary     plain-text one-liner built from structured fields
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public record FeedEntry(
        String id,
        String title,
        String linkUrl,
        String relatedUrl,
        Instant published,
        Instant updated,
        String summary
) {

    public FeedEntry {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        if (updated == null) {
            throw new IllegalArgumentException("updated must not be null");
        }
    }
}
