package com.wgblackmon.aihealthcare.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link H1bLcaFilingSummary} compact constructor validation.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
class H1bLcaFilingSummaryTest {

    private static H1bLcaFilingSummary valid() {
        return new H1bLcaFilingSummary("S01", "trinity health", "Trinity Health Corporation",
                2026, 2, "29-1141", "Registered Nurses", 12, 15, 4, "FY2026_Q2", Instant.now());
    }

    @Test
    void rejectsBlankSummaryId() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("", "trinity health", "Trinity Health",
                2026, 2, "29-1141", "Registered Nurses", 12, 15, 4, "FY2026_Q2", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankEmployerNameNormalized() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "", "Trinity Health",
                2026, 2, "29-1141", "Registered Nurses", 12, 15, 4, "FY2026_Q2", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankEmployerNameRaw() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "trinity health", "",
                2026, 2, "29-1141", "Registered Nurses", 12, 15, 4, "FY2026_Q2", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsFiscalQuarterOutOfRange() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "trinity health", "Trinity Health",
                2026, 5, "29-1141", "Registered Nurses", 12, 15, 4, "FY2026_Q2", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "trinity health", "Trinity Health",
                2026, 0, "29-1141", "Registered Nurses", 12, 15, 4, "FY2026_Q2", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeCertifiedFilingCount() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "trinity health", "Trinity Health",
                2026, 2, "29-1141", "Registered Nurses", -1, 15, 4, "FY2026_Q2", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeTotalWorkerPositions() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "trinity health", "Trinity Health",
                2026, 2, "29-1141", "Registered Nurses", 12, -1, 4, "FY2026_Q2", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeSecondaryEntityFilingCount() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "trinity health", "Trinity Health",
                2026, 2, "29-1141", "Registered Nurses", 12, 15, -1, "FY2026_Q2", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankSourceFileVersion() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "trinity health", "Trinity Health",
                2026, 2, "29-1141", "Registered Nurses", 12, 15, 4, "", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullIngestedAt() {
        assertThatThrownBy(() -> new H1bLcaFilingSummary("S01", "trinity health", "Trinity Health",
                2026, 2, "29-1141", "Registered Nurses", 12, 15, 4, "FY2026_Q2", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsValidSummary() {
        H1bLcaFilingSummary summary = valid();
        assertThat(summary.summaryId()).isEqualTo("S01");
        assertThat(summary.employerNameNormalized()).isEqualTo("trinity health");
        assertThat(summary.fiscalYear()).isEqualTo(2026);
        assertThat(summary.fiscalQuarter()).isEqualTo(2);
        assertThat(summary.certifiedFilingCount()).isEqualTo(12);
        assertThat(summary.secondaryEntityFilingCount()).isEqualTo(4);
    }
}
