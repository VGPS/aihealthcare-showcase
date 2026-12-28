package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.port.outbound.FdaAiDevicePort;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.fda.FdaAiDeviceCsvClient;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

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
    private final PipelineHealthService health = mock(PipelineHealthService.class);
    private final FdaAiDeviceRefreshScheduler scheduler =
            new FdaAiDeviceRefreshScheduler(csvClient, devicePort, health);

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
