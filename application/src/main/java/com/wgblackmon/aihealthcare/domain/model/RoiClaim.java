package com.wgblackmon.aihealthcare.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Immutable domain record representing a single curated ROI evidence claim
 * from a primary research source.
 *
 * <p>Unlike {@link FrontierClaim} records (extracted automatically from news
 * articles by the LLM pipeline), RoiClaim records are curated from primary
 * research with full provenance: confidence tags, evidence type, measurement
 * methodology, sample sizes, confidence intervals, and p-values where available.
 *
 * <p>Claim IDs follow the research document convention: C01-C62 for the
 * initial seed, with new claims assigned sequentially.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public record RoiClaim(
        String claimId,
        String sourceId,
        String statement,
        String metric,
        BigDecimal value,
        String unit,
        RoiMeasurementType measurementType,
        String segment,
        String useCase,
        Integer sampleSize,
        String period,
        boolean selfReported,
        ConfidenceLevel confidence,
        EvidenceType evidenceType,
        BigDecimal ci95Lower,
        BigDecimal ci95Upper,
        BigDecimal pValue,
        ReviewStatus reviewStatus,
        Instant createdAt,
        Instant updatedAt
) {
    public RoiClaim {
        if (claimId == null || claimId.isBlank()) {
            throw new IllegalArgumentException("RoiClaim claimId must not be blank");
        }
        if (sourceId == null || sourceId.isBlank()) {
            throw new IllegalArgumentException("RoiClaim sourceId must not be blank");
        }
        if (statement == null || statement.isBlank()) {
            throw new IllegalArgumentException("RoiClaim statement must not be blank");
        }
        if (measurementType == null) {
            throw new IllegalArgumentException("RoiClaim measurementType must not be null");
        }
        if (confidence == null) {
            throw new IllegalArgumentException("RoiClaim confidence must not be null");
        }
        if (reviewStatus == null) {
            throw new IllegalArgumentException("RoiClaim reviewStatus must not be null");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("RoiClaim createdAt must not be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("RoiClaim updatedAt must not be null");
        }
    }
}
