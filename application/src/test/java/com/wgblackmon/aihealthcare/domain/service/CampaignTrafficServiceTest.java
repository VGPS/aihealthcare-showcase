package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.CampaignHitCount;
import com.wgblackmon.aihealthcare.domain.model.CampaignTrafficReport;
import com.wgblackmon.aihealthcare.domain.port.outbound.CampaignHitPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CampaignTrafficService}.
 *
 * <p>Uses a fixed clock (2026-12-31 UTC) and a mocked {@link CampaignHitPort}. Checks the
 * zero-filled day axis, per-path series alignment, ordering, window clamping and the
 * {@code since} instant passed to the port.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
class CampaignTrafficServiceTest {

    private CampaignHitPort port;
    private CampaignTrafficService service;

    @BeforeEach
    void setUp() {
        port = mock(CampaignHitPort.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T15:30:00Z"), ZoneOffset.UTC);
        service = new CampaignTrafficService(port, clock);
    }

    @Test
    void emptyData_givesContinuousZeroFilledAxis() {
        when(port.countsSince(any())).thenReturn(List.of());

        CampaignTrafficReport r = service.report(7);

        assertThat(r.labels()).containsExactly(
                "2026-12-25", "2026-12-26", "2026-12-27", "2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31");
        assertThat(r.seriesByPath()).isEmpty();
        assertThat(r.total()).isZero();
    }

    @Test
    void sinceIsStartOfFirstDayUtc() {
        when(port.countsSince(any())).thenReturn(List.of());

        service.report(7);

        ArgumentCaptor<Instant> captor = ArgumentCaptor.forClass(Instant.class);
        verify(port).countsSince(captor.capture());
        assertThat(captor.getValue()).isEqualTo(Instant.parse("2026-12-25T00:00:00Z"));
    }

    @Test
    void seriesAlignWithLabelsAndBusiestPathComesFirst() {
        when(port.countsSince(any())).thenReturn(List.of(
                new CampaignHitCount(LocalDate.of(2026, 12, 31), "/liability", "linkedin", "post-a", 2),
                new CampaignHitCount(LocalDate.of(2026, 12, 29), "/liability", "linkedin", "post-a", 1),
                new CampaignHitCount(LocalDate.of(2026, 12, 30), "/", "linkedin", "about", 5)));

        CampaignTrafficReport r = service.report(3);

        assertThat(r.labels()).containsExactly("2026-12-29", "2026-12-30", "2026-12-31");
        assertThat(r.seriesByPath().keySet()).containsExactly("/", "/liability");
        assertThat(r.seriesByPath().get("/")).containsExactly(0L, 5L, 0L);
        assertThat(r.seriesByPath().get("/liability")).containsExactly(1L, 0L, 2L);
        assertThat(r.total()).isEqualTo(8);
    }

    @Test
    void rowsAreNewestDayFirstThenMostHits() {
        CampaignHitCount old = new CampaignHitCount(LocalDate.of(2026, 12, 29), "/a", "linkedin", null, 9);
        CampaignHitCount newSmall = new CampaignHitCount(LocalDate.of(2026, 12, 31), "/b", "linkedin", null, 1);
        CampaignHitCount newBig = new CampaignHitCount(LocalDate.of(2026, 12, 31), "/c", "linkedin", null, 4);
        when(port.countsSince(any())).thenReturn(List.of(old, newSmall, newBig));

        CampaignTrafficReport r = service.report(7);

        assertThat(r.rows()).containsExactly(newBig, newSmall, old);
    }

    @Test
    void windowIsClamped() {
        when(port.countsSince(any())).thenReturn(List.of());

        assertThat(service.report(0).labels()).hasSize(1);
        assertThat(service.report(-5).days()).isEqualTo(1);
        assertThat(service.report(10_000).labels()).hasSize(365);
    }
}
