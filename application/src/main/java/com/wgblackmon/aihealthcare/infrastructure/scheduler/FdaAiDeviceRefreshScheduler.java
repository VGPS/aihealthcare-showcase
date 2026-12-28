package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.port.outbound.FdaAiDevicePort;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.fda.FdaAiDeviceCsvClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Weekly refresh of the FDA AI Device Tracker's device list (FDA-1).
 *
 * <p>Downloads FDA's AI-enabled device CSV (one 150 KB request, no LLM) and upserts every row
 * into {@code fda_ai_device}. Success and failure are reported through
 * {@link PipelineHealthService} under pipeline id {@code fda-ai-devices}, so a failed run
 * emails the admin (OPS-1). The cron is externalized to {@code application.yml} and can be
 * run on demand from {@code POST /admin/pipelines/fda-ai-devices/refresh}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Component
public class FdaAiDeviceRefreshScheduler {

    static final String PIPELINE_ID = "fda-ai-devices";

    private final FdaAiDeviceCsvClient csvClient;
    private final FdaAiDevicePort devicePort;
    private final PipelineHealthService pipelineHealthService;

    public FdaAiDeviceRefreshScheduler(FdaAiDeviceCsvClient csvClient,
                                       FdaAiDevicePort devicePort,
                                       PipelineHealthService pipelineHealthService) {
        log.debug("FdaAiDeviceRefreshScheduler() | csvClient={}, devicePort={}, pipelineHealthService={}",
                  csvClient, devicePort, pipelineHealthService);
        this.csvClient = csvClient;
        this.devicePort = devicePort;
        this.pipelineHealthService = pipelineHealthService;
        log.debug("FdaAiDeviceRefreshScheduler() | return=void");
    }

    /** Downloads the CSV and upserts all devices; reports to the pipeline health service. */
    @Scheduled(cron = "${aihealthcare.fda-ai-devices.refresh-cron:0 30 6 * * MON}")
    public void refresh() {
        log.info("refresh() | starting FDA AI device list refresh");
        Instant startedAt = Instant.now();
        try {
            List<FdaAiDevice> devices = csvClient.fetchAll();
            devicePort.saveAll(devices);
            log.info("refresh() | upserted {} FDA AI devices", devices.size());
            pipelineHealthService.recordSuccess(PIPELINE_ID, devices.size(), startedAt);
        } catch (Exception e) {
            log.error("refresh() | FDA AI device list refresh failed: {}", e.getMessage(), e);
            pipelineHealthService.recordFailure(PIPELINE_ID, startedAt, e);
        }
        log.debug("refresh() | return=void");
    }
}
