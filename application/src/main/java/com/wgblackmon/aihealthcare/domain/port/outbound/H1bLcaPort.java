package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.H1bLcaFilingSummary;

import java.util.List;

/**
 * Outbound port for persisting and querying aggregated
 * {@link H1bLcaFilingSummary} records.
 *
 * <p>All methods use domain types only — no Spring, JPA, or infrastructure
 * types appear on this interface. Upserts are keyed by
 * (employerNameNormalized, fiscalYear, fiscalQuarter, socCode), since the
 * harvester re-derives the same groups on every run of an unchanged or
 * updated source file. The file-hash methods back the change-detection gate
 * that avoids re-downloading/re-parsing DOL's 150–240MB quarterly file when
 * it hasn't changed since the last run.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public interface H1bLcaPort {

    /** Upsert a batch of summaries, keyed by (employerNameNormalized, fiscalYear, fiscalQuarter, socCode). */
    void saveAll(List<H1bLcaFilingSummary> summaries);

    /** Return all summaries for the given normalized employer name, newest fiscal year/quarter first. */
    List<H1bLcaFilingSummary> findByEmployerNameNormalized(String employerNameNormalized);

    /** True if the given source file version was already ingested with the given content hash — skip re-parsing if so. */
    boolean hasAlreadyIngested(String sourceFileVersion, String contentHash);

    /** Record that the given source file version/content hash has been ingested, for future change-detection checks. */
    void recordIngestedFileHash(String sourceFileVersion, String contentHash);
}
