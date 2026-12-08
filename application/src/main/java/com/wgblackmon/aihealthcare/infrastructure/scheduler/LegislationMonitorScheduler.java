package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.port.inbound.ManageStateLawsUseCase;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled job that checks legislation source URLs for content changes.
 *
 * <p>Runs weekly on Monday at 10:30 UTC (5:30 AM Chicago). Fetches each
 * source URL in the registry, computes a SHA-256 hash, and records a
 * {@link com.wgblackmon.aihealthcare.domain.model.LawChangeEvent} when
 * content has changed since the last check.
 *
 * <p>The cron expression is externalized to {@code application.yml} via
 * {@code aihealthcare.legislation.source-check-schedule}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-09-07
 * @updated 2026-12-08
 */
@Slf4j
@Component
public class LegislationMonitorScheduler {

    private final ManageStateLawsUseCase manageStateLawsUseCase;

    private final PipelineHealthService healthService;

    /** Legacy constructor without run tracking — kept for tests; failures are not reported. */
    public LegislationMonitorScheduler(ManageStateLawsUseCase manageStateLawsUseCase) {
        this(manageStateLawsUseCase, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public LegislationMonitorScheduler(ManageStateLawsUseCase manageStateLawsUseCase,
            PipelineHealthService healthService) {
        log.debug("LegislationMonitorScheduler() | manageStateLawsUseCase={}",
                  manageStateLawsUseCase.getClass().getSimpleName());
        this.manageStateLawsUseCase = manageStateLawsUseCase;
        this.healthService = healthService;
    }

    /**
     * Weekly source-freshness check. Re-fetches all law source URLs and
     * records change events for any content that has drifted.
     */
    @Scheduled(cron = "${aihealthcare.legislation.source-check-schedule}")
    public void runSourceFreshnessCheck() {
        log.debug("runSourceFreshnessCheck()");
        java.time.Instant runStart = java.time.Instant.now();
        try {
            int changedCount = manageStateLawsUseCase.triggerRefresh();
            log.info("LegislationMonitorScheduler | source check complete — {} sources changed", changedCount);
            if (healthService != null) {
                healthService.recordSuccess("legislation-monitor", changedCount, runStart);
            }
        } catch (Exception e) {
            log.error("runSourceFreshnessCheck() | failed: {}", e.getMessage(), e);
            if (healthService != null) {
                healthService.recordFailure("legislation-monitor", runStart, e);
            }
        }
        log.debug("runSourceFreshnessCheck() | return=void");
    }
}
