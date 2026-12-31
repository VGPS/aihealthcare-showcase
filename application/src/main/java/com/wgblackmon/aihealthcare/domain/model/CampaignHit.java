package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * One page view that arrived through a UTM-tagged link (for example a LinkedIn post).
 *
 * <p>Holds only what the admin chart needs: when, which page, and the three UTM labels.
 * It deliberately carries no IP address, user agent, session or user id, so a row cannot
 * be tied back to a person. {@code medium} and {@code campaign} are optional.
 *
 * @param occurredAt when the page was served
 * @param path       request path without the query string, for example {@code /liability}
 * @param source     the {@code utm_source} value, lower case, for example {@code linkedin}
 * @param medium     the {@code utm_medium} value or {@code null}
 * @param campaign   the {@code utm_campaign} value or {@code null}
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public record CampaignHit(Instant occurredAt, String path, String source, String medium, String campaign) {

    public CampaignHit {
        if (occurredAt == null) {
            throw new IllegalArgumentException("occurredAt must not be null");
        }
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("path must not be blank");
        }
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source must not be blank");
        }
    }
}
