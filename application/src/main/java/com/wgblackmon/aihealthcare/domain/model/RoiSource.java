package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * Immutable domain record representing a primary research source for
 * healthcare AI ROI evidence.
 *
 * <p>Each source is a specific publication, survey, government dataset, or
 * vendor report that produces quantitative ROI claims. Sources are tracked
 * by reliability tier and expected publication cadence so the system can
 * flag when a new edition is due and stale data needs refresh.
 *
 * <p>Source IDs follow the convention from the research document: S-prefixed
 * for original secondary sources, P-prefixed for the primary registry,
 * N-prefixed for NEJM-sourced evidence.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public record RoiSource(
        String id,
        String name,
        String url,
        RoiSourceType sourceType,
        ReliabilityTier reliabilityTier,
        String cadence,
        Integer expectedPublishMonth,
        Instant lastCheckedAt,
        String lastSeenVersion
) {
    public RoiSource {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("RoiSource id must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("RoiSource name must not be blank");
        }
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("RoiSource url must not be blank");
        }
        if (sourceType == null) {
            throw new IllegalArgumentException("RoiSource sourceType must not be null");
        }
        if (reliabilityTier == null) {
            throw new IllegalArgumentException("RoiSource reliabilityTier must not be null");
        }
        if (cadence == null || cadence.isBlank()) {
            throw new IllegalArgumentException("RoiSource cadence must not be blank");
        }
    }
}
