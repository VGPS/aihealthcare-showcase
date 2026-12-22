package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.MaudeAiDeviceClearancePort;
import com.wgblackmon.aihealthcare.domain.service.PerplexityCompanyDiscoveryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Scheduled driver that runs the Perplexity-powered company discovery pipeline
 * weekly.
 *
 * <p>Calls {@link PerplexityCompanyDiscoveryService#runDiscoveryCycle()} which
 * discovers new AI healthcare companies via the Perplexity API, extracts
 * structured fields, cross-validates against curated lists, and persists
 * results to the database. Two additional discovery sources run in the same
 * weekly cycle: FDA 510(k)/De Novo/PMA manufacturer names already scraped into
 * the MD-1 MAUDE allowlist ({@link #runFdaManufacturerDiscovery()}), and company
 * names mentioned in recently harvested Crunchbase News funding-roundup articles
 * ({@link #runCrunchbaseArticleDiscovery()}).
 *
 * <p>Default schedule: weekly Sunday at 06:00 UTC. Configurable via
 * {@code aihealthcare.company-discovery.schedule} in {@code application.yml}.
 *
 * @author  Bill Blackmon
 * @version 3.0
 * @since   2026-07-19
 * @updated 2026-12-22 — added FDA-manufacturer and Crunchbase-News-article
 *          discovery steps to the weekly cycle; retired the unused legacy
 *          4-arg constructor
 */
@Slf4j
@Component
public class CompanyDiscoveryScheduler {

    private static final String VC_FUNDING_TIER = "VC_FUNDING";
    private static final int CRUNCHBASE_LOOKBACK_DAYS = 7;

    private final PerplexityCompanyDiscoveryService discoveryService;
    private final MaudeAiDeviceClearancePort maudeClearancePort;
    private final ArticleIngestionPort articleIngestionPort;

    private final int revalidateBatchSize;
    private final int revalidateMinAgeDays;
    private final int revalidateValidatedMinAgeDays;

    private final PipelineHealthService healthService;

    public CompanyDiscoveryScheduler(PerplexityCompanyDiscoveryService discoveryService,
                                     MaudeAiDeviceClearancePort maudeClearancePort,
                                     ArticleIngestionPort articleIngestionPort,
                                     @Value("${aihealthcare.company-discovery.revalidate-batch-size:25}") int revalidateBatchSize,
                                     @Value("${aihealthcare.company-discovery.revalidate-min-age-days:30}") int revalidateMinAgeDays,
                                     @Value("${aihealthcare.company-discovery.revalidate-validated-min-age-days:180}") int revalidateValidatedMinAgeDays,
            PipelineHealthService healthService) {
        log.debug("CompanyDiscoveryScheduler() | discoveryService={}, revalidateBatchSize={}, revalidateMinAgeDays={}",
                discoveryService.getClass().getSimpleName(), revalidateBatchSize, revalidateMinAgeDays);
        this.revalidateValidatedMinAgeDays = revalidateValidatedMinAgeDays;
        this.discoveryService = discoveryService;
        this.maudeClearancePort = maudeClearancePort;
        this.articleIngestionPort = articleIngestionPort;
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
        try {
            int persisted = runFdaManufacturerDiscovery();
            log.info("runWeeklyCompanyDiscovery() | FDA-manufacturer discovery complete — new companies persisted={}",
                    persisted);
        } catch (Exception e) {
            log.warn("runWeeklyCompanyDiscovery() | FDA-manufacturer discovery failed — scheduler continues", e);
            failures++;
            if (firstFailure == null) {
                firstFailure = e;
            }
        }
        try {
            int persisted = runCrunchbaseArticleDiscovery();
            log.info("runWeeklyCompanyDiscovery() | Crunchbase-article discovery complete — new companies persisted={}",
                    persisted);
        } catch (Exception e) {
            log.warn("runWeeklyCompanyDiscovery() | Crunchbase-article discovery failed — scheduler continues", e);
            failures++;
            if (firstFailure == null) {
                firstFailure = e;
            }
        }
        if (healthService != null) {
            if (failures > 0) {
                healthService.recordFailure("company-discovery", runStart,
                        failures + " of " + 5 + " steps (discovery / re-validation / validated re-check"
                                + " / FDA-manufacturer discovery / Crunchbase-article discovery) failed;"
                                + " first error: " + firstFailure.getMessage(), firstFailure);
            } else {
                healthService.recordSuccess("company-discovery", 0, runStart);
            }
        }
        log.debug("runWeeklyCompanyDiscovery() | return=void");
    }

    /** FDA 510(k)/De Novo/PMA manufacturer names already scraped into the MD-1 MAUDE allowlist. */
    private int runFdaManufacturerDiscovery() {
        java.util.Set<String> companyNames = maudeClearancePort.allCompanyNames();
        if (companyNames == null || companyNames.isEmpty()) {
            return 0;
        }
        return discoveryService.runDiscoveryCycleForNames(new ArrayList<>(companyNames));
    }

    /** Company names mentioned in recently harvested Crunchbase News funding-roundup articles. */
    private int runCrunchbaseArticleDiscovery() {
        List<NewsArticle> recent = articleIngestionPort.fetchRecentArticles(CRUNCHBASE_LOOKBACK_DAYS);
        if (recent == null || recent.isEmpty()) {
            return 0;
        }
        List<String> headlines = new ArrayList<>();
        for (NewsArticle article : recent) {
            if (VC_FUNDING_TIER.equals(article.sourceTier())) {
                headlines.add(article.title());
            }
        }
        if (headlines.isEmpty()) {
            return 0;
        }
        return discoveryService.runDiscoveryCycleFromArticleText(headlines);
    }
}
