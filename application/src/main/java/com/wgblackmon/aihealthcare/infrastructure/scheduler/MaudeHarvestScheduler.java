package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;
import com.wgblackmon.aihealthcare.domain.port.outbound.LiabilityIncidentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.MaudeHarvestPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Weekly scheduler that harvests recent FDA MAUDE Death/Injury reports for
 * FDA-listed AI/ML-enabled devices (MD-1) and saves each new one as a
 * {@code PENDING_REVIEW} {@link LiabilityIncident} in the existing AI Liability
 * Registry review queue ({@code /admin/liability}).
 *
 * <p>Filtering, dedup, and field mapping all happen inside
 * {@link MaudeHarvestPort}; this class only persists the returned incidents via
 * {@link LiabilityIncidentPort} and reports success/failure via
 * {@link PipelineHealthService} for OPS-1 failure-email alerting. No LLM calls.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
@Slf4j
@Component
public class MaudeHarvestScheduler {

    private static final String PIPELINE_ID = "maude-harvest";

    private final MaudeHarvestPort harvestPort;
    private final LiabilityIncidentPort incidentPort;
    private final PipelineHealthService pipelineHealthService;

    public MaudeHarvestScheduler(MaudeHarvestPort harvestPort,
                                 LiabilityIncidentPort incidentPort,
                                 PipelineHealthService pipelineHealthService) {
        log.debug("MaudeHarvestScheduler() | harvestPort={}, incidentPort={}, pipelineHealthService={}",
                  harvestPort, incidentPort, pipelineHealthService);
        this.harvestPort = harvestPort;
        this.incidentPort = incidentPort;
        this.pipelineHealthService = pipelineHealthService;
        log.debug("MaudeHarvestScheduler() | return=void");
    }

    @Scheduled(cron = "${aihealthcare.maude.harvest-cron:0 30 7 * * WED}")
    public void harvest() {
        log.info("harvest() | starting FDA MAUDE AI/ML device adverse-event harvest");
        Instant startedAt = Instant.now();
        try {
            List<LiabilityIncident> incidents = harvestPort.harvestRecentDeathInjuryReports();
            for (LiabilityIncident incident : incidents) {
                incidentPort.save(incident);
                log.info("harvest() | proposed incident: title={}, defendant={}", incident.title(), incident.defendant());
            }
            log.info("harvest() | proposed {} new PENDING_REVIEW incidents", incidents.size());
            pipelineHealthService.recordSuccess(PIPELINE_ID, incidents.size(), startedAt);
        } catch (Exception e) {
            log.error("harvest() | FDA MAUDE harvest failed: {}", e.getMessage(), e);
            pipelineHealthService.recordFailure(PIPELINE_ID, startedAt, e);
        }
        log.debug("harvest() | return=void");
    }
}
