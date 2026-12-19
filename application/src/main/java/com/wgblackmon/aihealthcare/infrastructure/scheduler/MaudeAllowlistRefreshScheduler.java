package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.MaudeAiDeviceClearance;
import com.wgblackmon.aihealthcare.domain.port.outbound.MaudeAiDeviceClearancePort;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.maude.FdaAiDeviceListScraper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Monthly scheduler that refreshes the MD-1 FDA AI/ML-enabled device
 * clearance-number allowlist from FDA's public list page.
 *
 * <p>FDA updates the list irregularly (roughly quarterly), so monthly is ample.
 * Scraped numbers are upserted via {@link MaudeAiDeviceClearancePort}; nothing is
 * ever removed. Reports success/failure via {@link PipelineHealthService} for
 * OPS-1 failure-email alerting.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
@Slf4j
@Component
public class MaudeAllowlistRefreshScheduler {

    private static final String PIPELINE_ID = "maude-allowlist-refresh";

    private final FdaAiDeviceListScraper scraper;
    private final MaudeAiDeviceClearancePort allowlistPort;
    private final PipelineHealthService pipelineHealthService;

    public MaudeAllowlistRefreshScheduler(FdaAiDeviceListScraper scraper,
                                          MaudeAiDeviceClearancePort allowlistPort,
                                          PipelineHealthService pipelineHealthService) {
        log.debug("MaudeAllowlistRefreshScheduler() | scraper={}, allowlistPort={}, pipelineHealthService={}",
                  scraper, allowlistPort, pipelineHealthService);
        this.scraper = scraper;
        this.allowlistPort = allowlistPort;
        this.pipelineHealthService = pipelineHealthService;
        log.debug("MaudeAllowlistRefreshScheduler() | return=void");
    }

    @Scheduled(cron = "${aihealthcare.maude.allowlist-refresh-cron:0 15 6 1 * *}")
    public void refresh() {
        log.info("refresh() | starting FDA AI/ML device allowlist refresh");
        Instant startedAt = Instant.now();
        try {
            List<MaudeAiDeviceClearance> clearances = scraper.scrape();
            allowlistPort.saveAll(clearances);
            log.info("refresh() | upserted {} clearance numbers", clearances.size());
            pipelineHealthService.recordSuccess(PIPELINE_ID, clearances.size(), startedAt);
        } catch (Exception e) {
            log.error("refresh() | FDA AI/ML device allowlist refresh failed: {}", e.getMessage(), e);
            pipelineHealthService.recordFailure(PIPELINE_ID, startedAt, e);
        }
        log.debug("refresh() | return=void");
    }
}
