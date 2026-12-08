package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.service.PerplexityCompanyDiscoveryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled driver that runs the Perplexity-powered company discovery pipeline
 * weekly.
 *
 * <p>Calls {@link PerplexityCompanyDiscoveryService#runDiscoveryCycle()} which
 * discovers new AI healthcare companies via the Perplexity API, extracts
 * structured fields, cross-validates against curated lists, and persists
 * results to the database.
 *
 * <p>Default schedule: weekly Sunday at 06:00 UTC. Configurable via
 * {@code aihealthcare.company-discovery.schedule} in {@code application.yml}.
 *
 * @author  Bill Blackmon
 * @version 2.0
 * @since   2026-07-19
 * @updated 2026-12-08
 */
@Slf4j
@Component
public class CompanyDiscoveryScheduler {

    private final PerplexityCompanyDiscoveryService discoveryService;

    private final int revalidateBatchSize;
    private final int revalidateMinAgeDays;
    private final int revalidateValidatedMinAgeDays;

    private final PipelineHealthService healthService;

    /** Legacy constructor without run tracking — kept for tests; failures are not reported. */
    public CompanyDiscoveryScheduler(PerplexityCompanyDiscoveryService discoveryService, int revalidateBatchSize, int revalidateMinAgeDays, int revalidateValidatedMinAgeDays) {
        this(discoveryService, revalidateBatchSize, revalidateMinAgeDays, revalidateValidatedMinAgeDays, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CompanyDiscoveryScheduler(PerplexityCompanyDiscoveryService discoveryService,
                                     @Value("${aihealthcare.company-discovery.revalidate-batch-size:25}") int revalidateBatchSize,
                                     @Value("${aihealthcare.company-discovery.revalidate-min-age-days:30}") int revalidateMinAgeDays,
                                     @Value("${aihealthcare.company-discovery.revalidate-validated-min-age-days:180}") int revalidateValidatedMinAgeDays,
            PipelineHealthService healthService) {
        log.debug("CompanyDiscoveryScheduler() | discoveryService={}, revalidateBatchSize={}, revalidateMinAgeDays={}",
                discoveryService.getClass().getSimpleName(), revalidateBatchSize, revalidateMinAgeDays);
        this.revalidateValidatedMinAgeDays = revalidateValidatedMinAgeDays;
        this.discoveryService = discoveryService;
        this.revalidateBatchSize = revalidateBatchSize;
        this.revalidateMinAgeDays = revalidateMinAgeDays;
        this.healthService = healthService;
    }

    /**
     * Weekly company discovery via Perplexity API.
     * Cron configured via {@code aihealthcare.company-discovery.schedule}
     * (default: Sunday 06:00 UTC).
     */
    @Scheduled(cron = "${aihealthcare.company-discovery.schedule}", zone = "UTC")
    public void runWeeklyCompanyDiscovery() {
        log.debug("runWeeklyCompanyDiscovery() | starting weekly company discovery");
        java.time.Instant runStart = java.time.Instant.now();
        int failures = 0;
        Exception firstFailure = null;
        try {
            int persisted = discoveryService.runDiscoveryCycle();
            log.info("runWeeklyCompanyDiscovery() | discovery complete — new companies persisted={}",
                    persisted);
        } catch (Exception e) {
            log.warn("runWeeklyCompanyDiscovery() | company discovery failed — scheduler continues", e);
            failures++;
            if (firstFailure == null) {
                firstFailure = e;
            }
        }
        try {
            int flipped = discoveryService.revalidateStale(revalidateBatchSize, revalidateMinAgeDays);
            log.info("runWeeklyCompanyDiscovery() | re-validation complete — newly validated={}", flipped);
        } catch (Exception e) {
            log.warn("runWeeklyCompanyDiscovery() | re-validation failed — scheduler continues", e);
            failures++;
            if (firstFailure == null) {
                firstFailure = e;
            }
        }
        try {
            int demoted = discoveryService.revalidateValidated(revalidateBatchSize, revalidateValidatedMinAgeDays);
            log.info("runWeeklyCompanyDiscovery() | validated re-check complete — demoted={}", demoted);
        } catch (Exception e) {
            log.warn("runWeeklyCompanyDiscovery() | validated re-check failed — scheduler continues", e);
            failures++;
            if (firstFailure == null) {
                firstFailure = e;
            }
        }
        if (healthService != null) {
            if (failures > 0) {
                healthService.recordFailure("company-discovery", runStart,
                        failures + " of " + 3 + " steps (discovery / re-validation / validated re-check) failed; first error: " + firstFailure.getMessage(), firstFailure);
            } else {
                healthService.recordSuccess("company-discovery", 0, runStart);
            }
        }
        log.debug("runWeeklyCompanyDiscovery() | return=void");
    }
}
