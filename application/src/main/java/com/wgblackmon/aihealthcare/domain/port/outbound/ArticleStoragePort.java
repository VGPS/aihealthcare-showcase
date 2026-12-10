package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.NoisySourceEntry;

import java.util.List;

/**
 * Outbound port for persisting harvested {@link NewsArticle} records.
 *
 * <p>Implementations must silently skip articles whose URL already exists in
 * the store — deduplication is the adapter's responsibility, not the caller's.
 * This ensures that repeated scheduler invocations (every 4 hours for INDUSTRY
 * feeds, daily for ACADEMIC/REGULATORY) do not produce duplicate rows.
 *
 * <p>Callers pass the full harvested list; the adapter filters duplicates
 * internally and persists only new articles.  An empty input list is a no-op.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-04-11
 * @updated 2026-12-06
 */
public interface ArticleStoragePort {

    /**
     * Persists the supplied articles, skipping any whose URL is already stored.
     *
     * @param articles articles to persist; must not be {@code null}; may be empty
     */
    void save(List<NewsArticle> articles);

    /**
     * Returns the total count of articles currently persisted, computed live
     * (never cached or hardcoded).
     */
    long countAll();

    /**
     * Finds {@code COMPETITOR}-tier sources that have produced the same
     * article title more than {@code minOccurrences} times within the last
     * {@code lookbackDays} — a signal of stale-content re-ingestion rather
     * than genuine page changes.
     *
     * @param lookbackDays    how many days back to scan
     * @param minOccurrences  minimum repeat count (exclusive floor) to flag
     * @return flagged source/title groups, most repeated first; empty if none
     */
    List<NoisySourceEntry> findNoisyCompetitorSources(int lookbackDays, int minOccurrences);
}
