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
 * @version 1.1
 * @since   2026-12-16
 * @updated 2026-12-17
 */
public interface H1bLcaPort {

    /** Upsert a batch of summaries, keyed by (employerNameNormalized, fiscalYear, fiscalQuarter, socCode). */
    void saveAll(List<H1bLcaFilingSummary> summaries);

    /**
     * Return all summaries whose employer name matches the given company
     * name, newest fiscal year/quarter first. The match is a normalized,
     * bidirectional prefix comparison, not equality — pass a directory
     * company's own name (its {@code nameNormalized} is fine, in whatever
     * casing/punctuation it happens to be stored in) and the implementation
     * normalizes and matches it against the longer DOL legal-entity names
     * (e.g. {@code "Optum"} matches a stored {@code "Optum Services, Inc."}
     * filing).
     */
    List<H1bLcaFilingSummary> findByEmployerNameNormalized(String employerNameNormalized);

    /** True if the given source file version was already ingested with the given content hash — skip re-parsing if so. */
    boolean hasAlreadyIngested(String sourceFileVersion, String contentHash);

    /** Record that the given source file version/content hash has been ingested, for future change-detection checks. */
    void recordIngestedFileHash(String sourceFileVersion, String contentHash);
}
