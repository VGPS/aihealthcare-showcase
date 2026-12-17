package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.H1bLcaFilingSummary;
import com.wgblackmon.aihealthcare.domain.port.outbound.H1bLcaHarvestPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Monthly scheduler that harvests the current federal fiscal quarter's DOL
 * OFLC H-1B LCA Disclosure Data file via {@link H1bLcaHarvestPort}.
 *
 * <p>DOL publishes a new quarterly file at most 4 times a year, so a
 * monthly check is more than sufficient — the harvest port's own
 * change-detection gate (see {@code H1bLcaHarvestAdapter}) makes repeated
 * monthly runs against an unchanged file a cheap no-op. Reports success/
 * failure via {@link PipelineHealthService}, giving this scheduler the same
 * OPS-1 failure-email alerting every other pipeline already has.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Component
public class H1bLcaHarvestScheduler {

    private static final String PIPELINE_ID = "h1b-lca-harvest";

    private final H1bLcaHarvestPort harvestPort;
    private final PipelineHealthService pipelineHealthService;

    public H1bLcaHarvestScheduler(H1bLcaHarvestPort harvestPort, PipelineHealthService pipelineHealthService) {
        log.debug("H1bLcaHarvestScheduler()");
        this.harvestPort = harvestPort;
        this.pipelineHealthService = pipelineHealthService;
    }

    @Scheduled(cron = "${aihealthcare.h1b-lca.schedule:0 0 7 1 * *}")
    public void harvest() {
        log.info("harvest() | starting H-1B LCA disclosure harvest");
        Instant startedAt = Instant.now();
        try {
            List<H1bLcaFilingSummary> summaries = harvestPort.harvestCurrentQuarter();
            log.info("harvest() | ingested {} filing-summary groups", summaries.size());
            pipelineHealthService.recordSuccess(PIPELINE_ID, summaries.size(), startedAt);
        } catch (Exception e) {
            log.error("harvest() | H-1B LCA harvest failed: {}", e.getMessage(), e);
            pipelineHealthService.recordFailure(PIPELINE_ID, startedAt, e);
        }
        log.debug("harvest() | return=void");
    }
}
