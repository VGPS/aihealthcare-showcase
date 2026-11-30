package com.wgblackmon.aihealthcare.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RoiClaim} compact constructor validation.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
class RoiClaimTest {

    private static final Instant NOW = Instant.now();

    @Test
    void rejectsBlankClaimId() {
        assertThatThrownBy(() -> buildClaim("", "S01"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankSourceId() {
        assertThatThrownBy(() -> buildClaim("C01", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankStatement() {
        assertThatThrownBy(() -> new RoiClaim("C01", "S01", "",
                "roi_multiple", new BigDecimal("3.5"), "x",
                RoiMeasurementType.REALIZED, "provider", "general",
                226, "2026", true, ConfidenceLevel.HIGH, EvidenceType.SURVEY,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullMeasurementType() {
        assertThatThrownBy(() -> new RoiClaim("C01", "S01", "Statement",
                "roi_multiple", new BigDecimal("3.5"), "x",
                null, "provider", "general",
                226, "2026", true, ConfidenceLevel.HIGH, EvidenceType.SURVEY,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullConfidence() {
        assertThatThrownBy(() -> new RoiClaim("C01", "S01", "Statement",
                "roi_multiple", new BigDecimal("3.5"), "x",
                RoiMeasurementType.REALIZED, "provider", "general",
                226, "2026", true, null, EvidenceType.SURVEY,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullReviewStatus() {
        assertThatThrownBy(() -> new RoiClaim("C01", "S01", "Statement",
                "roi_multiple", new BigDecimal("3.5"), "x",
                RoiMeasurementType.REALIZED, "provider", "general",
                226, "2026", true, ConfidenceLevel.HIGH, EvidenceType.SURVEY,
                null, null, null, null, NOW, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullCreatedAt() {
        assertThatThrownBy(() -> new RoiClaim("C01", "S01", "Statement",
                "roi_multiple", new BigDecimal("3.5"), "x",
                RoiMeasurementType.REALIZED, "provider", "general",
                226, "2026", true, ConfidenceLevel.HIGH, EvidenceType.SURVEY,
                null, null, null, ReviewStatus.APPROVED, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsValidClaim() {
        RoiClaim claim = buildClaim("C01", "S01");
        assertThat(claim.claimId()).isEqualTo("C01");
        assertThat(claim.value()).isEqualByComparingTo(new BigDecimal("3.5"));
        assertThat(claim.selfReported()).isTrue();
    }

    @Test
    void acceptsNullOptionalFields() {
        RoiClaim claim = new RoiClaim("C47", "N09", "No financial outcomes reported",
                null, null, null,
                RoiMeasurementType.REALIZED, null, null,
                null, null, false, ConfidenceLevel.HIGH, EvidenceType.RCT,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW);
        assertThat(claim.metric()).isNull();
        assertThat(claim.value()).isNull();
        assertThat(claim.segment()).isNull();
        assertThat(claim.sampleSize()).isNull();
    }

    @Test
    void acceptsClaimWithConfidenceIntervals() {
        RoiClaim claim = new RoiClaim("C40", "N09", "Nabla reduced time-in-note",
                "time_in_note_change_pct", new BigDecimal("-9.5"), "percent",
                RoiMeasurementType.REALIZED, "provider", "clinical_documentation",
                238, "2024-11/2025-01", false, ConfidenceLevel.HIGH, EvidenceType.RCT,
                new BigDecimal("-17.2"), new BigDecimal("-1.8"), new BigDecimal("0.02"),
                ReviewStatus.APPROVED, NOW, NOW);
        assertThat(claim.ci95Lower()).isEqualByComparingTo(new BigDecimal("-17.2"));
        assertThat(claim.ci95Upper()).isEqualByComparingTo(new BigDecimal("-1.8"));
        assertThat(claim.pValue()).isEqualByComparingTo(new BigDecimal("0.02"));
    }

    private RoiClaim buildClaim(String claimId, String sourceId) {
        return new RoiClaim(claimId, sourceId,
                "Average realized ROI of 3.5x",
                "roi_multiple", new BigDecimal("3.5"), "x",
                RoiMeasurementType.REALIZED, "provider", "general",
                226, "2026", true, ConfidenceLevel.HIGH, EvidenceType.SURVEY,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW);
    }
}
