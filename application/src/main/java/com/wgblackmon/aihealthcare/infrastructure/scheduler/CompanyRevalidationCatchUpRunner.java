package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.service.PerplexityCompanyDiscoveryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * One-shot operational runner that re-checks every unvalidated company once at startup.
 *
 * <p>Inert unless {@code aihealthcare.company-discovery.catch-up-on-startup=true}. It exists
 * for the admin-only manual override case: the weekly scheduler re-checks a small batch, and
 * this clears a large backlog in one pass. Runs on its own thread so application startup is
 * not blocked, and must be switched off again after the single run.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-08
 * @updated 2026-12-08
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "aihealthcare.company-discovery.catch-up-on-startup", havingValue = "true")
public class CompanyRevalidationCatchUpRunner implements ApplicationRunner {

    private static final int CATCH_UP_BATCH_SIZE = 1000;

    private final PerplexityCompanyDiscoveryService discoveryService;

    public CompanyRevalidationCatchUpRunner(PerplexityCompanyDiscoveryService discoveryService,
                                            @Value("${aihealthcare.company-discovery.catch-up-on-startup}") boolean enabled) {
        log.debug("CompanyRevalidationCatchUpRunner() | enabled={}", enabled);
        this.discoveryService = discoveryService;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.debug("run() | args={}", args.getSourceArgs().length);
        Thread worker = new Thread(() -> {
            try {
                int flipped = discoveryService.revalidateStale(CATCH_UP_BATCH_SIZE, 0);
                log.info("run() | catch-up re-validation complete — newly validated={}", flipped);
            } catch (Exception e) {
                log.warn("run() | catch-up re-validation failed", e);
            }
        }, "company-revalidation-catch-up");
        worker.setDaemon(true);
        worker.start();
        log.debug("run() | return=void");
    }
}
