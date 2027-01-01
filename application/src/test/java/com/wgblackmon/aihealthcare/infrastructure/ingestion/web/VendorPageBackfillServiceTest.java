package com.wgblackmon.aihealthcare.infrastructure.ingestion.web;

import com.wgblackmon.aihealthcare.domain.model.PageChangeSource;
import com.wgblackmon.aihealthcare.domain.model.VendorPageChange;
import com.wgblackmon.aihealthcare.domain.port.outbound.ContentHashPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.VendorPageChangePort;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.feed.FeedSourceConfig.FeedTier;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.feed.FeedSourceProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link VendorPageBackfillService} with a mocked Wayback client (no network).
 *
 * <p>Uses a real {@link WebPageHarvester} only for its text extraction, so the backfill is
 * tested against the same extraction the live monitor uses.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VendorPageBackfillServiceTest {

    private static final String URL = "https://example.com/health";
    private static final String OTHER_URL = "https://example.com/other";

    @Mock private WaybackClient waybackClient;
    @Mock private VendorPageChangePort changePort;
    @Mock private ContentHashPort contentHashPort;
    @Mock private RobotsTxtGate robotsTxtGate;

    private FeedSourceProperties properties;
    private WebPageHarvester harvester;

    private static WaybackClient.Snapshot snap(String ts) {
        return new WaybackClient.Snapshot(ts, URL);
    }

    private static String page(String... paragraphs) {
        StringBuilder sb = new StringBuilder("<html><head><title>Page</title></head><body><main>");
        for (String p : paragraphs) {
            sb.append("<p>").append(p).append("</p>");
        }
        return sb.append("</main></body></html>").toString();
    }

    private FeedSourceProperties.FeedEntry entry(String name, String url) {
        FeedSourceProperties.FeedEntry e = new FeedSourceProperties.FeedEntry();
        e.setTopicId(1L);
        e.setName(name);
        e.setTopic("Topic");
        e.setUrl(url);
        e.setTier(FeedTier.COMPETITOR);
        e.setBaseWeight(0.7);
        e.setMaxItems(1);
        e.setKeywords(List.of());
        return e;
    }

    @BeforeEach
    void setUp() {
        properties = new FeedSourceProperties();
        properties.setSources(List.of(entry("Pilot Page", URL), entry("Not Pilot", OTHER_URL)));
        harvester = new WebPageHarvester(properties, contentHashPort, robotsTxtGate, changePort);
    }

    private VendorPageBackfillService service(int maxSnapshots) {
        return new VendorPageBackfillService(properties, waybackClient, harvester, changePort,
                "Pilot Page", 2024, maxSnapshots, 0L);
    }

    @Test
    void consecutiveSnapshots_saveOneArchiveChangeEach() {
        when(waybackClient.listMonthlySnapshots(URL, 2024)).thenReturn(List.of(
                snap("20240115000000"), snap("20240215000000"), snap("20240315000000")));
        when(waybackClient.fetchRaw(any())).thenReturn(
                page("Claim A"), page("Claim A", "Claim B"), page("Claim B"));

        VendorPageBackfillService.BackfillReport report = service(40).run();

        ArgumentCaptor<VendorPageChange> captor = ArgumentCaptor.forClass(VendorPageChange.class);
        verify(changePort, times(2)).save(captor.capture());
        VendorPageChange first = captor.getAllValues().get(0);
        VendorPageChange second = captor.getAllValues().get(1);
        assertThat(first.source()).isEqualTo(PageChangeSource.ARCHIVE);
        assertThat(first.addedLines()).containsExactly("Claim B");
        assertThat(first.archiveUrl()).isEqualTo("https://web.archive.org/web/20240215000000/" + URL);
        assertThat(first.detectedAt()).isEqualTo(Instant.parse("2024-02-15T00:00:00Z"));
        assertThat(first.vendorName()).isEqualTo("Pilot Page");
        assertThat(second.removedLines()).containsExactly("Claim A");
        assertThat(report.pages().get(0).changesSaved()).isEqualTo(2);
        assertThat(report.rateLimited()).isFalse();
    }

    @Test
    void singleSnapshot_isOnlyABaseline() {
        when(waybackClient.listMonthlySnapshots(URL, 2024)).thenReturn(List.of(snap("20240115000000")));
        when(waybackClient.fetchRaw(any())).thenReturn(page("Claim A"));

        service(40).run();

        verify(changePort, never()).save(any());
    }

    @Test
    void blankSnapshot_isSkippedWithoutMovingTheComparisonPoint() {
        when(waybackClient.listMonthlySnapshots(URL, 2024)).thenReturn(List.of(
                snap("20240115000000"), snap("20240215000000"), snap("20240315000000")));
        when(waybackClient.fetchRaw(any())).thenReturn(
                page("Claim A"), "", page("Claim A", "Claim B"));

        VendorPageBackfillService.BackfillReport report = service(40).run();

        ArgumentCaptor<VendorPageChange> captor = ArgumentCaptor.forClass(VendorPageChange.class);
        verify(changePort, times(1)).save(captor.capture());
        assertThat(captor.getValue().addedLines()).containsExactly("Claim B");
        assertThat(captor.getValue().removedLines()).isEmpty();
        assertThat(report.pages().get(0).emptySnapshots()).isEqualTo(1);
    }

    @Test
    void alreadyStoredArchiveChange_isNotSavedAgain() {
        when(waybackClient.listMonthlySnapshots(URL, 2024)).thenReturn(List.of(
                snap("20240115000000"), snap("20240215000000")));
        when(waybackClient.fetchRaw(any())).thenReturn(page("Claim A"), page("Claim B"));
        when(changePort.existsByArchiveUrl("https://web.archive.org/web/20240215000000/" + URL)).thenReturn(true);

        VendorPageBackfillService.BackfillReport report = service(40).run();

        verify(changePort, never()).save(any());
        assertThat(report.pages().get(0).alreadyStored()).isEqualTo(1);
    }

    @Test
    void fetchFailure_isCountedAndTheRunContinues() {
        when(waybackClient.listMonthlySnapshots(URL, 2024)).thenReturn(List.of(
                snap("20240115000000"), snap("20240215000000"), snap("20240315000000")));
        when(waybackClient.fetchRaw(any()))
                .thenReturn(page("Claim A"))
                .thenThrow(new RuntimeException("boom"))
                .thenReturn(page("Claim A", "Claim B"));

        VendorPageBackfillService.BackfillReport report = service(40).run();

        verify(changePort, times(1)).save(any());
        assertThat(report.pages().get(0).failed()).isEqualTo(1);
    }

    @Test
    void rateLimit_stopsTheRunKeepsEarlierRowsAndFails() {
        when(waybackClient.listMonthlySnapshots(URL, 2024)).thenReturn(List.of(
                snap("20240115000000"), snap("20240215000000"), snap("20240315000000")));
        when(waybackClient.fetchRaw(any()))
                .thenReturn(page("Claim A"), page("Claim A", "Claim B"))
                .thenThrow(new WaybackClient.RateLimitedException("429"));

        assertThatThrownBy(() -> service(40).run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("rate-limited");

        verify(changePort, times(1)).save(any());
    }

    @Test
    void onlyConfiguredPilotPages_areProcessed() {
        when(waybackClient.listMonthlySnapshots(anyString(), anyInt())).thenReturn(List.of());

        service(40).run();

        verify(waybackClient, times(1)).listMonthlySnapshots(URL, 2024);
        verify(waybackClient, never()).listMonthlySnapshots(OTHER_URL, 2024);
    }

    @Test
    void maxSnapshots_keepsTheNewestOnes() {
        when(waybackClient.listMonthlySnapshots(URL, 2024)).thenReturn(List.of(
                snap("20240115000000"), snap("20240215000000"), snap("20240315000000"), snap("20240415000000")));
        when(waybackClient.fetchRaw(any())).thenReturn(page("Claim A"), page("Claim B"));

        service(2).run();

        verify(waybackClient, never()).fetchRaw(snap("20240115000000"));
        verify(waybackClient, never()).fetchRaw(snap("20240215000000"));
        verify(waybackClient, times(1)).fetchRaw(snap("20240315000000"));
        verify(waybackClient, times(1)).fetchRaw(snap("20240415000000"));
    }
}
