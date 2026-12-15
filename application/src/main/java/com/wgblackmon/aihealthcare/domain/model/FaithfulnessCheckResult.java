package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * Immutable domain record capturing the outcome of a single wiki page's
 * groundedness check — whether its generated content is supported by the
 * source excerpts it was compiled from.
 *
 * @param pageSlug  kebab-case identifier of the checked page, as emitted by the
 *                  compiler (may be an LLM-drifted slug, pre-canonicalization)
 * @param verdict   the groundedness verdict
 * @param rationale free-text explanation from the judge model; may be {@code null}
 * @param checkedAt timestamp when the check ran
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
public record FaithfulnessCheckResult(
        String pageSlug,
        FaithfulnessVerdict verdict,
        String rationale,
        Instant checkedAt
) {
    /**
     * Compact canonical constructor — validates required fields.
     */
    public FaithfulnessCheckResult {
        if (pageSlug == null || pageSlug.isBlank()) {
            throw new IllegalArgumentException("pageSlug must not be blank");
        }
        if (verdict == null) {
            throw new IllegalArgumentException("verdict must not be null");
        }
        if (checkedAt == null) {
            throw new IllegalArgumentException("checkedAt must not be null");
        }
    }
}
