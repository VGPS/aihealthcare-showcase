package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

/**
 * Intermediate aggregate produced by {@link DolLcaStreamingParser} for one
 * (employer, SOC code) group within a single DOL source file — before the
 * harvest adapter assigns a {@code summaryId}, resolves
 * {@code employerNameNormalized}, and stamps {@code ingestedAt} to turn it
 * into a persistable {@code H1bLcaFilingSummary}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public record H1bLcaRawAggregate(
        String employerNameRaw,
        int fiscalYear,
        int fiscalQuarter,
        String socCode,
        String socTitle,
        int certifiedFilingCount,
        int totalWorkerPositions,
        int secondaryEntityFilingCount
) {
}
