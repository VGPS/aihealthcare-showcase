package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * Immutable domain record representing an aggregated count of H-1B Labor
 * Condition Application (LCA) filings for one employer, fiscal year,
 * fiscal quarter, and SOC occupation code.
 *
 * <p>This is deliberately a per-group aggregate, not a per-raw-row record —
 * DOL's quarterly disclosure file has ~700k rows; only the
 * (employer, fiscal year/quarter, SOC code) grouping matters for the
 * "H-1B Filing Activity" fact panel and classifier corroboration use cases.
 * A filing is lawful, routine immigration paperwork — this record carries
 * no displacement claim of its own; it is corroborating context only. See
 * {@code docs/slice-wf2-h1b-lca-harvester.md} §5–6.
 *
 * @param summaryId                  unique identifier (UUID, caller-assigned)
 * @param employerNameNormalized     employer name after {@code CompanyAliasResolver} normalization; used for directory cross-reference
 * @param employerNameRaw            employer name as filed with DOL, for display
 * @param fiscalYear                 DOL fiscal year (e.g. 2026)
 * @param fiscalQuarter              DOL fiscal quarter, 1-4
 * @param socCode                    Standard Occupational Classification code
 * @param socTitle                   human-readable SOC title
 * @param certifiedFilingCount       number of certified LCAs in this group
 * @param totalWorkerPositions       sum of TOTAL_WORKER_POSITIONS across this group's filings
 * @param secondaryEntityFilingCount number of filings in this group flagged as a secondary-entity (client-site/staffing-vendor) placement
 * @param sourceFileVersion          DOL source file identifier (e.g. "FY2026_Q2"), for provenance
 * @param ingestedAt                 timestamp this summary was computed/persisted
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public record H1bLcaFilingSummary(
        String summaryId,
        String employerNameNormalized,
        String employerNameRaw,
        int fiscalYear,
        int fiscalQuarter,
        String socCode,
        String socTitle,
        int certifiedFilingCount,
        int totalWorkerPositions,
        int secondaryEntityFilingCount,
        String sourceFileVersion,
        Instant ingestedAt
) {

    public H1bLcaFilingSummary {
        if (summaryId == null || summaryId.isBlank()) {
            throw new IllegalArgumentException("summaryId must not be blank");
        }
        if (employerNameNormalized == null || employerNameNormalized.isBlank()) {
            throw new IllegalArgumentException("employerNameNormalized must not be blank");
        }
        if (employerNameRaw == null || employerNameRaw.isBlank()) {
            throw new IllegalArgumentException("employerNameRaw must not be blank");
        }
        if (fiscalQuarter < 1 || fiscalQuarter > 4) {
            throw new IllegalArgumentException("fiscalQuarter must be between 1 and 4");
        }
        if (certifiedFilingCount < 0) {
            throw new IllegalArgumentException("certifiedFilingCount must not be negative");
        }
        if (totalWorkerPositions < 0) {
            throw new IllegalArgumentException("totalWorkerPositions must not be negative");
        }
        if (secondaryEntityFilingCount < 0) {
            throw new IllegalArgumentException("secondaryEntityFilingCount must not be negative");
        }
        if (sourceFileVersion == null || sourceFileVersion.isBlank()) {
            throw new IllegalArgumentException("sourceFileVersion must not be blank");
        }
        if (ingestedAt == null) {
            throw new IllegalArgumentException("ingestedAt must not be null");
        }
    }
}
