package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.Fda510kDetail;
import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.port.outbound.Fda510kDetailPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.FdaAiDevicePort;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.fda.FdaAiDeviceCsvClient;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.fda.OpenFda510kClient;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link FdaAiDeviceRefreshScheduler} (FDA-1): a good run saves and reports
 * success; a failed download or save is reported as a failure and never escapes the job.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class FdaAiDeviceRefreshSchedulerTest {

    private final FdaAiDeviceCsvClient csvClient = mock(FdaAiDeviceCsvClient.class);
    private final FdaAiDevicePort devicePort = mock(FdaAiDevicePort.class);
    private final OpenFda510kClient detailClient = mock(OpenFda510kClient.class);
    private final Fda510kDetailPort detailPort = mock(Fda510kDetailPort.class);
    private final PipelineHealthService health = mock(PipelineHealthService.class);
    private final FdaAiDeviceRefreshScheduler scheduler =
            new FdaAiDeviceRefreshScheduler(csvClient, devicePort, detailClient, detailPort, health);

    private static Fda510kDetail detail(String k) {
        return new Fda510kDetail(k, "Co", null, null, null, null, null, "SESE",
                "Substantially Equivalent", "Traditional", false, "Summary", Instant.now());
    }

    @Test
    void onlyMissing510kDevicesAreLookedUp() {
        when(csvClient.fetchAll()).thenReturn(List.of());
        when(devicePort.findAll()).thenReturn(List.of(
                new FdaAiDevice("K1", "d", "c", null, null, null, Instant.now()),
                new FdaAiDevice("K2", "d", "c", null, null, null, Instant.now()),
                new FdaAiDevice("DEN3", "d", "c", null, null, null, Instant.now())));
        when(detailPort.allKNumbers()).thenReturn(Set.of("K1"));
        Fda510kDetail k2 = detail("K2");
        when(detailClient.fetch(List.of("K2"))).thenReturn(List.of(k2));

        scheduler.refresh();

        verify(detailPort).saveAll(List.of(k2));
        verify(health).recordSuccess(eq("fda-510k-details"), eq(1), any(Instant.class));
    }

    @Test
    void failedLookupIsReportedSeparatelyAndListRefreshStaysSuccessful() {
        when(csvClient.fetchAll()).thenReturn(List.of());
        when(devicePort.findAll()).thenReturn(List.of(
                new FdaAiDevice("K1", "d", "c", null, null, null, Instant.now())));
        when(detailPort.allKNumbers()).thenReturn(Set.of());
        when(detailClient.fetch(any())).thenThrow(new RuntimeException("openFDA down"));

        scheduler.refresh();

        verify(health).recordSuccess(eq("fda-ai-devices"), eq(0), any(Instant.class));
        verify(health).recordFailure(eq("fda-510k-details"), any(Instant.class), any(RuntimeException.class));
    }

    @Test
    void failedListRefreshSkipsTheLookup() {
        when(csvClient.fetchAll()).thenThrow(new IllegalStateException("header changed"));

        scheduler.refresh();

        verify(detailClient, never()).fetch(any());
    }

    @Test
    void successfulRunSavesDevicesAndRecordsSuccess() {
        List<FdaAiDevice> devices = List.of(
                new FdaAiDevice("K1", "d", "c", null, null, null, Instant.now()),
                new FdaAiDevice("K2", "d", "c", null, null, null, Instant.now()));
        when(csvClient.fetchAll()).thenReturn(devices);

        scheduler.refresh();

        verify(devicePort).saveAll(devices);
        verify(health).recordSuccess(eq("fda-ai-devices"), eq(2), any(Instant.class));
        verify(health, never()).recordFailure(any(), any(), any());
    }

    @Test
    void failedDownloadRecordsFailureAndSavesNothing() {
        when(csvClient.fetchAll()).thenThrow(new IllegalStateException("header changed"));

        scheduler.refresh();

        verify(devicePort, never()).saveAll(any());
        verify(health).recordFailure(eq("fda-ai-devices"), any(Instant.class), any(IllegalStateException.class));
        verify(health, never()).recordSuccess(any(), anyInt(), any());
    }

    @Test
    void failedSaveRecordsFailure() {
        when(csvClient.fetchAll()).thenReturn(List.of(
                new FdaAiDevice("K1", "d", "c", null, null, null, Instant.now())));
        org.mockito.Mockito.doThrow(new RuntimeException("db down")).when(devicePort).saveAll(any());

        scheduler.refresh();

        verify(health).recordFailure(eq("fda-ai-devices"), any(Instant.class), any(RuntimeException.class));
    }
}
