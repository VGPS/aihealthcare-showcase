package com.wgblackmon.aihealthcare.domain.model;

/**
 * Flags a harvested source that has produced the same title repeatedly within
 * a lookback window — a signal that a {@code COMPETITOR}-tier static page is
 * being re-ingested as "changed" even though its content is not meaningfully
 * different (see {@code WebPageHarvester}'s SHA-256 change detection).
 *
 * <p>Surfaced read-only on {@code /admin/pipelines} so an operator can decide
 * whether to set the source's {@code active: false} flag in
 * {@code application.yml} to stop it without deleting the configuration entry.
 *
 * @param sourceName    the {@code sourceName} stamped on the duplicated articles
 * @param title         the repeated article title
 * @param occurrences   how many times this exact title was ingested from this
 *                       source within the lookback window
 * @param lastSeenAt    the most recent {@code createdAt} among the duplicates
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-10
 * @updated 2026-12-10
 */
public record NoisySourceEntry(
        String sourceName,
        String title,
        long occurrences,
        java.time.Instant lastSeenAt
) {
}
