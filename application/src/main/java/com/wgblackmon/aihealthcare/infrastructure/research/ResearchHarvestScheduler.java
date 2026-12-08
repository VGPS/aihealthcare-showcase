package com.wgblackmon.aihealthcare.infrastructure.research;

import com.wgblackmon.aihealthcare.domain.model.ResearchMode;
import com.wgblackmon.aihealthcare.domain.model.ResearchRequest;
import com.wgblackmon.aihealthcare.domain.port.inbound.ConductResearchUseCase;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.PipelineContext;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.PipelineHealthService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Scheduled driver that proactively harvests research results for all configured
 * topics using the {@code COMBINED} pipeline (Perplexity + DB merge).
 *
 * <p>Runs on the cron schedule defined by
 * {@code aihealthcare.research.harvest.cron} (default: 06:00 UTC daily).
 * For each topic in {@code aihealthcare.research.harvest.topics}, the full
 * {@code COMBINED} research pipeline is executed:
 * <ol>
 *   <li>AI query planning via {@link com.wgblackmon.aihealthcare.domain.service.ResearchPlanningService}</li>
 *   <li>Perplexity Sonar retrieval for current, AI-curated web sources</li>
 *   <li>Legacy DB retrieval for historical depth</li>
 *   <li>Merge + URL deduplication + AI synthesis</li>
 *   <li>New Perplexity articles persisted to {@code news_articles}</li>
 *   <li>Articles exported to the NotebookLM on-disk corpus</li>
 *   <li>A {@code ResearchRun} audit record written to {@code research_runs}</li>
 * </ol>
 *
 * <p>Topics are configured as a plain YAML list — add, remove, or reorder in
 * {@code application.yml} without touching any Java code:
 * <pre>
 * aihealthcare:
 *   research:
 *     harvest:
 *       topics:
 *         - "AI Healthcare Software Development"
 *         - "Healthcare Outsourcing"
 * </pre>
 *
 * <p>Per-topic failures are caught, logged, and swallowed so that a single
 * failing topic does not abort the remainder of the harvest run.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-05-07
 * @updated 2026-12-08
 */
@Slf4j
@Component
public class ResearchHarvestScheduler {

    private final ConductResearchUseCase    conductResearchUseCase;
    private final ResearchHarvestProperties harvestProperties;
    private final PipelineHealthService     healthService;

    /**
     * Constructs the scheduler with its use-case and configuration dependencies.
     *
     * @param conductResearchUseCase Use case driving the COMBINED research pipeline.
     * @param harvestProperties      Externalized config: topics, cron, maxSources.
     * @param healthService          Pipeline health tracker for last-run recording.
     */
    public ResearchHarvestScheduler(ConductResearchUseCase conductResearchUseCase,
                                    ResearchHarvestProperties harvestProperties,
                                    PipelineHealthService healthService) {
        log.debug("ResearchHarvestScheduler() | conductResearchUseCase={}, topics={}",
                  conductResearchUseCase.getClass().getSimpleName(),
                  harvestProperties.getTopics().size());
        this.conductResearchUseCase = conductResearchUseCase;
        this.harvestProperties      = harvestProperties;
        this.healthService          = healthService;
        log.debug("ResearchHarvestScheduler() | return=void");
    }

    /**
     * Runs the COMBINED research pipeline for each configured topic.
     *
     * <p>Schedule is controlled by {@code aihealthcare.research.harvest.cron}
     * (default: {@code 0 0 6 * * *} = 06:00 UTC daily).
     *
     * <p>Per-topic exceptions are swallowed so a single failure does not abort
     * subsequent topics in the same run.
     */
    @Scheduled(cron = "${aihealthcare.research.harvest.cron:0 0 6 * * *}", zone = "UTC")
    public void harvestResearchTopics() {
        log.debug("harvestResearchTopics() | topicCount={}", harvestProperties.getTopics().size());
        Instant start = Instant.now();

        if (harvestProperties.getTopics().isEmpty()) {
            log.info("harvestResearchTopics() | no topics configured — skipping");
            log.debug("harvestResearchTopics() | return=void");
            return;
        }

        int success = 0;
        int failed  = 0;
        String firstError = null;

        PipelineContext.set("research-harvest");
        try {
            for (String topic : harvestProperties.getTopics()) {
                log.info("harvestResearchTopics() | harvesting topic='{}'", topic);
                try {
                    ResearchRequest request = new ResearchRequest(
                            topic,
                            ResearchMode.COMBINED,
                            null,
                            harvestProperties.getMaxSourcesPerTopic());
                    conductResearchUseCase.conduct(request);
                    success++;
                    log.info("harvestResearchTopics() | topic='{}' complete", topic);
                } catch (Exception ex) {
                    failed++;
                    if (firstError == null) {
                        firstError = ex.getMessage();
                    }
                    log.error("harvestResearchTopics() | topic='{}' failed — skipping: {}",
                              topic, ex.getMessage());
                }
            }
        } finally {
            PipelineContext.clear();
        }

        log.info("harvestResearchTopics() | harvest run complete: {} succeeded, {} failed",
                 success, failed);
        if (failed == 0) {
            healthService.recordRun("research-harvest", PipelineHealthService.PipelineRunRecord.success(
                    "research-harvest", success, start, Instant.now()));
        } else {
            healthService.recordRun("research-harvest", PipelineHealthService.PipelineRunRecord.failure(
                    "research-harvest", failed + " topic(s) failed; first error: " + firstError, start, Instant.now()));
        }
        if (success == 0 && failed > 0) {
            // Every topic failed: surface it to the caller (pipeline cascade / manual trigger) so the
            // run is recorded as FAILED, not SUCCESS. Partial failures are recorded and alerted above.
            log.debug("harvestResearchTopics() | return=throw (all topics failed)");
            throw new IllegalStateException("Research harvest: all " + failed
                    + " topic(s) failed; first error: " + firstError);
        }
        log.debug("harvestResearchTopics() | return=void");
    }
}
