package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.model.FdaPathway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FdaAiDeviceQueryService} (FDA-1): filters, sort orders, paging and facets.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class FdaAiDeviceQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");

    private static FdaAiDevice dev(String number, String company, LocalDate date, String panel) {
        return new FdaAiDevice(number, "Dev " + number, company, date, panel, "AAA", NOW);
    }

    private final List<FdaAiDevice> all = List.of(
            dev("K1", "Acme Imaging, Inc.", LocalDate.of(2025, 3, 1), "Radiology"),
            dev("DEN2", "Beta Health", LocalDate.of(2026, 1, 5), "Cardiovascular"),
            dev("P3", "acme Cardio", LocalDate.of(2024, 7, 9), "Cardiovascular"),
            dev("K4", null, null, null));

    @Test
    void noFiltersReturnsEverythingNewestFirstWithUndatedLast() {
        List<FdaAiDevice> r = FdaAiDeviceQueryService.filter(all, null, "", " ", null, "newest");
        assertThat(r).extracting(FdaAiDevice::submissionNumber).containsExactly("DEN2", "K1", "P3", "K4");
    }

    @Test
    void filtersCombineWithAnd() {
        assertThat(FdaAiDeviceQueryService.filter(all, "Cardiovascular", null, null, "acme", "newest"))
                .extracting(FdaAiDevice::submissionNumber).containsExactly("P3");
        assertThat(FdaAiDeviceQueryService.filter(all, null, "DE_NOVO", null, null, "newest"))
                .extracting(FdaAiDevice::submissionNumber).containsExactly("DEN2");
        assertThat(FdaAiDeviceQueryService.filter(all, null, null, "2025", null, "newest"))
                .extracting(FdaAiDevice::submissionNumber).containsExactly("K1");
    }

    @Test
    void unknownPathwayOrNonNumericYearMatchesNothing() {
        assertThat(FdaAiDeviceQueryService.filter(all, null, "BOGUS", null, null, "newest")).isEmpty();
        assertThat(FdaAiDeviceQueryService.filter(all, null, null, "abc", null, "newest")).isEmpty();
    }

    @Test
    void oldestAndCompanySortsWork() {
        assertThat(FdaAiDeviceQueryService.filter(all, null, null, null, null, "oldest"))
                .extracting(FdaAiDevice::submissionNumber).containsExactly("P3", "K1", "DEN2", "K4");
        assertThat(FdaAiDeviceQueryService.filter(all, null, null, null, null, "company"))
                .extracting(FdaAiDevice::submissionNumber).containsExactly("K4", "P3", "K1", "DEN2");
    }

    @Test
    void panelSortIsAlphabeticalThenNewestWithNoPanelLast() {
        assertThat(FdaAiDeviceQueryService.filter(all, null, null, null, null, "panel"))
                .extracting(FdaAiDevice::submissionNumber).containsExactly("DEN2", "P3", "K1", "K4");
    }

    @Test
    void paginateClampsPageIntoRange() {
        List<FdaAiDevice> many = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            many.add(dev("K" + i, "Co", LocalDate.of(2025, 1, 1), "Radiology"));
        }
        FdaAiDeviceQueryService.Page p3 = FdaAiDeviceQueryService.paginate(many, 3, 50);
        assertThat(p3.items()).hasSize(20);
        assertThat(p3.totalPages()).isEqualTo(3);
        assertThat(FdaAiDeviceQueryService.paginate(many, 99, 50).page()).isEqualTo(3);
        assertThat(FdaAiDeviceQueryService.paginate(many, -4, 50).page()).isEqualTo(1);
        FdaAiDeviceQueryService.Page empty = FdaAiDeviceQueryService.paginate(List.of(), 1, 50);
        assertThat(empty.items()).isEmpty();
        assertThat(empty.totalPages()).isEqualTo(1);
    }

    @Test
    void facetsListDistinctPanelsYearsAndPathwayCounts() {
        assertThat(FdaAiDeviceQueryService.panels(all)).containsExactly("Cardiovascular", "Radiology");
        assertThat(FdaAiDeviceQueryService.years(all)).containsExactly(2026, 2025, 2024);
        assertThat(FdaAiDeviceQueryService.countByPathway(all))
                .containsEntry(FdaPathway.PREMARKET_510K, 2L)
                .containsEntry(FdaPathway.DE_NOVO, 1L)
                .containsEntry(FdaPathway.PMA, 1L);
    }
}
