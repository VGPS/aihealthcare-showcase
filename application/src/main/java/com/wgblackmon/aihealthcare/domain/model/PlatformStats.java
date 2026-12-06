package com.wgblackmon.aihealthcare.domain.model;

/**
 * Live aggregate counts describing the platform's current scale.
 *
 * <p>Displayed in the shared footer fragment on every page ("# companies",
 * "# saved articles", "# data sources") so public-facing copy never drifts
 * from the real numbers the way hand-typed marketing stats elsewhere in the
 * templates do.
 *
 * @param companyCount    number of distinct companies persisted in the
 *                        AI healthcare company directory
 * @param articleCount    number of news articles persisted (harvested and
 *                        processed by the ingestion pipeline)
 * @param dataSourceCount number of distinct data sources the ingestion
 *                        pipeline currently reads from (configured RSS feeds,
 *                        competitor pages, and integrated external APIs)
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
public record PlatformStats(long companyCount, long articleCount, int dataSourceCount) {
}
