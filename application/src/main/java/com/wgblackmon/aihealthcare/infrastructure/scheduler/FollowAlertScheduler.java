package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.service.FollowService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Daily scheduled job that sends follow alerts (FOLLOW-1).
 *
 * <p>Runs on {@code aihealthcare.follow.alert-schedule} (default 07:45 UTC, after the 07:00
 * embedding and 07:30 briefing jobs). Delegates to {@link FollowService#sendAlerts()}, which only
 * emails confirmed followers who have new articles. Failures are reported through
 * {@link PipelineHealthService} (OPS-1 email alert) and never kill the scheduler thread.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@Slf4j
@Component
public class FollowAlertScheduler {

    static final String PIPELINE_ID = "follow-alert";

    private final FollowService followService;
    private final PipelineHealthService healthService;

    /** Constructor without run tracking — kept for tests. */
    public FollowAlertScheduler(FollowService followService) {
        this(followService, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public FollowAlertScheduler(FollowService followService, PipelineHealthService healthService) {
        log.debug("FollowAlertScheduler() | followService={}", followService.getClass().getSimpleName());
        this.followService = followService;
        this.healthService = healthService;
    }

    @Scheduled(cron = "${aihealthcare.follow.alert-schedule}")
    public void runFollowAlerts() {
        log.debug("runFollowAlerts() | starting");
        java.time.Instant runStart = java.time.Instant.now();
        try {
            int sent = followService.sendAlerts();
            if (healthService != null) {
                healthService.recordSuccess(PIPELINE_ID, sent, runStart);
            }
            log.info("runFollowAlerts() | sent={}", sent);
        } catch (Exception ex) {
            log.error("runFollowAlerts() | follow alert run failed: {}", ex.getMessage(), ex);
            if (healthService != null) {
                healthService.recordFailure(PIPELINE_ID, runStart, ex);
            }
        }
        log.debug("runFollowAlerts() | return=void");
    }
}
