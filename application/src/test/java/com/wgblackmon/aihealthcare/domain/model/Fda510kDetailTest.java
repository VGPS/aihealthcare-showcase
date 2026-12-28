package com.wgblackmon.aihealthcare.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Fda510kDetail} (FDA-1): validation, days-to-decision arithmetic and the
 * conditions under which a summary PDF link is built.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class Fda510kDetailTest {

    private static Fda510kDetail of(String k, LocalDate received, LocalDate decided, String summary) {
        return new Fda510kDetail(k, "Co", null, null, null, received, decided, "SESE",
                "Substantially Equivalent", "Traditional", false, summary, Instant.parse("2026-12-28T00:00:00Z"));
    }

    @Test
    void rejectsBlankKNumberAndNullFetchedAt() {
        assertThatThrownBy(() -> of(" ", null, null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Fda510kDetail("K1", null, null, null, null, null, null, null, null, null,
                false, null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void daysToDecisionIsCalendarDaysAndNullWhenUnknownOrBackwards() {
        assertThat(of("K260140", LocalDate.of(2026, 1, 20), LocalDate.of(2026, 9, 25), null).daysToDecision()).isEqualTo(248L);
        assertThat(of("K1", null, LocalDate.of(2026, 9, 25), null).daysToDecision()).isNull();
        assertThat(of("K1", LocalDate.of(2026, 9, 25), LocalDate.of(2026, 1, 20), null).daysToDecision()).isNull();
    }

    @Test
    void summaryPdfUrlOnlyForSummaryListedModernKNumbers() {
        assertThat(of("K260140", null, null, "Summary").summaryPdfUrl())
                .isEqualTo("https://www.accessdata.fda.gov/cdrh_docs/pdf26/K260140.pdf");
        assertThat(of("K120123", null, null, "summary").summaryPdfUrl())
                .isEqualTo("https://www.accessdata.fda.gov/cdrh_docs/pdf12/K120123.pdf");
        assertThat(of("K260140", null, null, "Statement").summaryPdfUrl()).isNull();
        assertThat(of("K260140", null, null, null).summaryPdfUrl()).isNull();
        assertThat(of("K960001", null, null, "Summary").summaryPdfUrl()).isNull();
        assertThat(of("K09123", null, null, "Summary").summaryPdfUrl()).isNull();
    }
}
