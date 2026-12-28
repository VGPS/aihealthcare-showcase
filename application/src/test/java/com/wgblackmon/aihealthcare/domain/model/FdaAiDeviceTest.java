package com.wgblackmon.aihealthcare.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FdaAiDevice} and {@link FdaPathway} (FDA-1): validation and
 * pathway derivation from the submission-number prefix.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class FdaAiDeviceTest {

    private static final Instant NOW = Instant.parse("2026-12-28T06:30:00Z");

    @Test
    void blankSubmissionNumberIsRejected() {
        assertThatThrownBy(() -> new FdaAiDevice(" ", "d", "c", null, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullLastSeenIsRejected() {
        assertThatThrownBy(() -> new FdaAiDevice("K1", "d", "c", null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pathwayComesFromThePrefix() {
        assertThat(FdaPathway.fromSubmissionNumber("K254302")).isEqualTo(FdaPathway.PREMARKET_510K);
        assertThat(FdaPathway.fromSubmissionNumber("DEN250057")).isEqualTo(FdaPathway.DE_NOVO);
        assertThat(FdaPathway.fromSubmissionNumber("P980016S939")).isEqualTo(FdaPathway.PMA);
        assertThat(FdaPathway.fromSubmissionNumber("den250057")).isEqualTo(FdaPathway.DE_NOVO);
        assertThat(FdaPathway.fromSubmissionNumber("X1")).isEqualTo(FdaPathway.UNKNOWN);
        assertThat(FdaPathway.fromSubmissionNumber(null)).isEqualTo(FdaPathway.UNKNOWN);
    }

    @Test
    void deviceExposesItsPathway() {
        FdaAiDevice device = new FdaAiDevice("DEN250057", "Dev", "Co",
                LocalDate.of(2026, 9, 30), "Radiology", "QYE", NOW);
        assertThat(device.pathway()).isEqualTo(FdaPathway.DE_NOVO);
        assertThat(FdaPathway.DE_NOVO.displayName()).isEqualTo("De Novo");
    }
}
