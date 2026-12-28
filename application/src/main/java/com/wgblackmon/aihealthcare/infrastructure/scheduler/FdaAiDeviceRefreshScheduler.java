package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.Fda510kDetail;
import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.model.FdaPathway;
import com.wgblackmon.aihealthcare.domain.port.outbound.Fda510kDetailPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.FdaAiDevicePort;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.fda.FdaAiDeviceCsvClient;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.fda.OpenFda510kClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Weekly refresh of the FDA AI Device Tracker's device list (FDA-1).
 *
 * <p>Downloads FDA's AI-enabled device CSV (one 150 KB request, no LLM) and upserts every row
 * into {@code fda_ai_device}. Success and failure are reported through
 * {@link PipelineHealthService} under pipeline id {@code fda-ai-devices}, so a failed run
 * emails the admin (OPS-1). The cron is externalized to {@code application.yml} and can be
 * run on demand from {@code POST /admin/pipelines/fda-ai-devices/refresh}.
 *
 * <p>After the list is saved, a second step looks up the FDA's public 510(k) record for every
 * 510(k) device that has none stored yet (free openFDA API, no LLM) and reports separately under
 * {@code fda-510k-details}, so a failed lookup never marks the list refresh as failed.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Component
public class FdaAiDeviceRefreshScheduler {

    static final String PIPELINE_ID = "fda-ai-devices";
    static final String DETAIL_PIPELINE_ID = "fda-510k-details";

    private final FdaAiDeviceCsvClient csvClient;
    private final FdaAiDevicePort devicePort;
    private final OpenFda510kClient detailClient;
    private final Fda510kDetailPort detailPort;
    private final PipelineHealthService pipelineHealthService;

    public FdaAiDeviceRefreshScheduler(FdaAiDeviceCsvClient csvClient,
                                       FdaAiDevicePort devicePort,
                                       OpenFda510kClient detailClient,
                                       Fda510kDetailPort detailPort,
                                       PipelineHealthService pipelineHealthService) {
        log.debug("FdaAiDeviceRefreshScheduler() | csvClient={}, devicePort={}, detailClient={}, detailPort={}, pipelineHealthService={}",
                  csvClient, devicePort, detailClient, detailPort, pipelineHealthService);
        this.csvClient = csvClient;
        this.devicePort = devicePort;
        this.detailClient = detailClient;
        this.detailPort = detailPort;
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
            log.debug("refresh() | return=void (list refresh failed, 510(k) lookup skipped)");
            return;
        }
        enrichMissing510kRecords();
        log.debug("refresh() | return=void");
    }

    /** Fetches the FDA 510(k) record for each 510(k) device that has none stored; reports on its own pipeline id. */
    void enrichMissing510kRecords() {
        log.debug("enrichMissing510kRecords()");
        Instant startedAt = Instant.now();
        try {
            Set<String> have = detailPort.allKNumbers();
            List<String> missing = devicePort.findAll().stream()
                    .filter(d -> d.pathway() == FdaPathway.PREMARKET_510K)
                    .map(FdaAiDevice::submissionNumber)
                    .filter(k -> !have.contains(k))
                    .toList();
            List<Fda510kDetail> found = missing.isEmpty() ? List.of() : detailClient.fetch(missing);
            if (!found.isEmpty()) {
                detailPort.saveAll(found);
            }
            log.info("enrichMissing510kRecords() | missing={}, saved={}", missing.size(), found.size());
            pipelineHealthService.recordSuccess(DETAIL_PIPELINE_ID, found.size(), startedAt);
        } catch (Exception e) {
            log.error("enrichMissing510kRecords() | 510(k) lookup failed: {}", e.getMessage(), e);
            pipelineHealthService.recordFailure(DETAIL_PIPELINE_ID, startedAt, e);
        }
        log.debug("enrichMissing510kRecords() | return=void");
    }
}
