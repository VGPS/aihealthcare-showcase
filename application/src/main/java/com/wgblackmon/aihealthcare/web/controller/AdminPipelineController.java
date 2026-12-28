package com.wgblackmon.aihealthcare.web.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.wgblackmon.aihealthcare.domain.marketanalysis.port.ProduceMarketDigestUseCase;
import com.wgblackmon.aihealthcare.domain.marketanalysis.PriceReactionService;
import com.wgblackmon.aihealthcare.domain.model.LlmCallUsage;
import com.wgblackmon.aihealthcare.domain.model.LlmUsageSummary;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.PipelineRunEvent;
import com.wgblackmon.aihealthcare.domain.port.inbound.DeliverNewsletterUseCase;
import com.wgblackmon.aihealthcare.domain.port.inbound.DetectTrendsUseCase;
import com.wgblackmon.aihealthcare.domain.port.inbound.TrackFrontierClaimsUseCase;
import com.wgblackmon.aihealthcare.domain.model.NoisySourceEntry;
import com.wgblackmon.aihealthcare.domain.model.NotableItem;
import com.wgblackmon.aihealthcare.domain.model.NotableReason;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleStoragePort;
import com.wgblackmon.aihealthcare.domain.port.outbound.LlmCallUsagePort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PipelinePausePort;
import com.wgblackmon.aihealthcare.domain.service.LlmUsageSummaryService;
import com.wgblackmon.aihealthcare.domain.service.NotableTodayService;
import com.wgblackmon.aihealthcare.domain.service.OutreachSyncService;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.LiabilityClassificationScheduler;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.NewsletterGenerationScheduler;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.PipelineAsyncRunner;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.PipelineHealthService;
import com.wgblackmon.aihealthcare.infrastructure.ai.WikiFaithfulnessRecheckAdapter;
import com.wgblackmon.aihealthcare.infrastructure.ai.WikiSourceReattachAdapter;
import com.wgblackmon.aihealthcare.infrastructure.delivery.OkfBundleExporterAdapter;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.WikiEmbeddingScheduler;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.WorkforceDisplacementClassificationScheduler;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.H1bLcaHarvestScheduler;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.FdaAiDeviceRefreshScheduler;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.MaudeAllowlistRefreshScheduler;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.MaudeHarvestScheduler;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin pipeline management page — lets admins trigger all data pipelines on demand.
 *
 * <p>Displays a card grid of every data-gathering pipeline in the system with
 * its schedule, description, and a manual trigger button. Pre-flight validation
 * warns about missing prerequisites before execution. Pipelines are triggered
 * directly from the browser via JavaScript fetch calls to their native endpoints.
 *
 * <p>Also exposes three pipeline kill switches — {@code digest-send},
 * {@code enterprise-push}, and {@code pipeline-cascade} — backed by
 * {@link PipelinePausePort}. These are sticky operator pauses (not
 * date-scoped overrides); an admin can halt a bad run without a redeploy.
 * {@code pipeline-cascade} is the broadest: it halts every remaining step
 * of {@code StartupPipelineOrchestrator}'s full cascade (and the standalone
 * deal-detection cron) mid-run, recording each skipped step for the audit
 * trail, rather than covering a single one-shot send like the other two.
 *
 * <p>Also renders a 7-day LLM token usage panel broken down by pipeline and by
 * model (via {@link LlmUsageSummaryService}), so cost can be attributed to a
 * specific scheduled pipeline rather than just observed in aggregate.
 *
 * <p>Restricted to ADMIN role via SecurityConfig ({@code /admin/**}).
 *
 * <p>Also renders a read-only Competitor Source Health panel flagging
 * {@code COMPETITOR}-tier sources that have re-ingested the same article
 * title repeatedly within a 90-day window — see {@link NoisySourceEntry}.
 *
 * <p>MD-1 adds a manual "Run Now" for the FDA MAUDE AI/ML device adverse-event
 * harvest ({@code POST /admin/pipelines/maude/harvest}).
 *
 * @author  Bill Blackmon
 * @version 3.5
 * @since   2026-07-30
 * @updated 2026-12-24 - wiki faithfulness re-check trigger
 */
@Slf4j
@Controller
@RequestMapping("/admin/pipelines")
public class AdminPipelineController {

    private static final String DIGEST_PAUSE_KEY = "digest-send";
    private static final String ENTERPRISE_PUSH_PAUSE_KEY = "enterprise-push";
    private static final String PIPELINE_CASCADE_PAUSE_KEY = "pipeline-cascade";

    /** Lookback window for the Competitor Source Health panel. */
    private static final int NOISY_SOURCE_LOOKBACK_DAYS = 90;
    /** A source/title pair repeated more than this many times in the window is flagged. */
    private static final int NOISY_SOURCE_MIN_OCCURRENCES = 2;

    /** Lookback window for the Notable Today panel. */
    private static final Duration NOTABLE_TODAY_LOOKBACK = Duration.ofHours(24);

    private static final DateTimeFormatter DISPLAY_FMT =
            DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm:ss z")
                    .withZone(ZoneId.of("America/New_York"));

    private static final DateTimeFormatter SHORT_FMT =
            DateTimeFormatter.ofPattern("EEEE, MMM d z HH:mm:ss")
                    .withZone(ZoneId.of("America/Chicago"));

    private final PipelineHealthService healthService;
    private final PipelineAsyncRunner asyncRunner;
    private final NewsletterGenerationScheduler newsletterScheduler;
    private final ProduceMarketDigestUseCase marketDigestService;
    private final DeliverNewsletterUseCase deliverUseCase;
    private final PriceReactionService priceReactionService;
    private final DetectTrendsUseCase detectTrendsUseCase;
    private final TrackFrontierClaimsUseCase trackFrontierClaimsUseCase;
    private final ArticleIngestionPort articleIngestionPort;
    private final ArticleStoragePort articleStoragePort;
    private final PipelinePausePort pausePort;
    private final OutreachSyncService outreachSyncService;
    private final LlmCallUsagePort llmCallUsagePort;
    private final LlmUsageSummaryService llmUsageSummaryService;
    private final WikiEmbeddingScheduler wikiEmbeddingScheduler;
    private final OkfBundleExporterAdapter okfBundleExporter;
    private final LiabilityClassificationScheduler liabilityClassificationScheduler;
    private final WorkforceDisplacementClassificationScheduler workforceDisplacementClassificationScheduler;
    private final H1bLcaHarvestScheduler h1bLcaHarvestScheduler;
    private final MaudeAllowlistRefreshScheduler maudeAllowlistRefreshScheduler;
    private final MaudeHarvestScheduler maudeHarvestScheduler;
    private final FdaAiDeviceRefreshScheduler fdaAiDeviceRefreshScheduler;
    private final NotableTodayService notableTodayService;
    private final WikiFaithfulnessRecheckAdapter wikiFaithfulnessRecheck;
    private final WikiSourceReattachAdapter wikiSourceReattach;

    public AdminPipelineController(PipelineHealthService healthService,
                                   PipelineAsyncRunner asyncRunner,
                                   NewsletterGenerationScheduler newsletterScheduler,
                                   ProduceMarketDigestUseCase marketDigestService,
                                   DeliverNewsletterUseCase deliverUseCase,
                                   PriceReactionService priceReactionService,
                                   DetectTrendsUseCase detectTrendsUseCase,
                                   TrackFrontierClaimsUseCase trackFrontierClaimsUseCase,
                                   ArticleIngestionPort articleIngestionPort,
                                   ArticleStoragePort articleStoragePort,
                                   PipelinePausePort pausePort,
                                   OutreachSyncService outreachSyncService,
                                   LlmCallUsagePort llmCallUsagePort,
                                   LlmUsageSummaryService llmUsageSummaryService,
                                   WikiEmbeddingScheduler wikiEmbeddingScheduler,
                                   OkfBundleExporterAdapter okfBundleExporter,
                                   LiabilityClassificationScheduler liabilityClassificationScheduler,
                                   WorkforceDisplacementClassificationScheduler workforceDisplacementClassificationScheduler,
                                   H1bLcaHarvestScheduler h1bLcaHarvestScheduler,
                                   MaudeAllowlistRefreshScheduler maudeAllowlistRefreshScheduler,
                                   MaudeHarvestScheduler maudeHarvestScheduler,
                                   FdaAiDeviceRefreshScheduler fdaAiDeviceRefreshScheduler,
                                   NotableTodayService notableTodayService,
                                   WikiFaithfulnessRecheckAdapter wikiFaithfulnessRecheck,
                                   WikiSourceReattachAdapter wikiSourceReattach) {
        log.debug("AdminPipelineController() | healthService={}, asyncRunner={}, newsletterScheduler={}, marketDigestService={}, deliverUseCase={}, priceReactionService={}, detectTrendsUseCase={}, trackFrontierClaimsUseCase={}, articleIngestionPort={}, articleStoragePort={}, pausePort={}, outreachSyncService={}, llmCallUsagePort={}, llmUsageSummaryService={}, wikiEmbeddingScheduler={}, okfBundleExporter={}, liabilityClassificationScheduler={}, workforceDisplacementClassificationScheduler={}, h1bLcaHarvestScheduler={}, maudeAllowlistRefreshScheduler={}, maudeHarvestScheduler={}, fdaAiDeviceRefreshScheduler={}, notableTodayService={}",
                  healthService, asyncRunner, newsletterScheduler, marketDigestService, deliverUseCase, priceReactionService, detectTrendsUseCase, trackFrontierClaimsUseCase, articleIngestionPort, articleStoragePort, pausePort, outreachSyncService, llmCallUsagePort, llmUsageSummaryService, wikiEmbeddingScheduler, okfBundleExporter, liabilityClassificationScheduler, workforceDisplacementClassificationScheduler, h1bLcaHarvestScheduler, maudeAllowlistRefreshScheduler, maudeHarvestScheduler, fdaAiDeviceRefreshScheduler, notableTodayService);
        this.healthService = healthService;
        this.asyncRunner = asyncRunner;
        this.wikiFaithfulnessRecheck = wikiFaithfulnessRecheck;
        this.wikiSourceReattach = wikiSourceReattach;
        this.newsletterScheduler = newsletterScheduler;
        this.marketDigestService = marketDigestService;
        this.deliverUseCase = deliverUseCase;
        this.priceReactionService = priceReactionService;
        this.detectTrendsUseCase = detectTrendsUseCase;
        this.trackFrontierClaimsUseCase = trackFrontierClaimsUseCase;
        this.articleIngestionPort = articleIngestionPort;
        this.articleStoragePort = articleStoragePort;
        this.pausePort = pausePort;
        this.outreachSyncService = outreachSyncService;
        this.llmCallUsagePort = llmCallUsagePort;
        this.llmUsageSummaryService = llmUsageSummaryService;
        this.wikiEmbeddingScheduler = wikiEmbeddingScheduler;
        this.okfBundleExporter = okfBundleExporter;
        this.liabilityClassificationScheduler = liabilityClassificationScheduler;
        this.workforceDisplacementClassificationScheduler = workforceDisplacementClassificationScheduler;
        this.h1bLcaHarvestScheduler = h1bLcaHarvestScheduler;
        this.maudeAllowlistRefreshScheduler = maudeAllowlistRefreshScheduler;
        this.maudeHarvestScheduler = maudeHarvestScheduler;
        this.fdaAiDeviceRefreshScheduler = fdaAiDeviceRefreshScheduler;
        this.notableTodayService = notableTodayService;
    }

    /**
     * Renders the pipeline management dashboard.
     *
     * @param model Thymeleaf model
     * @return the "admin-pipelines" view name
     */
    @GetMapping
    public String pipelines(Model model) {
        log.debug("pipelines()");

        List<PipelineInfo> pipelineList = buildPipelineList();

        // Pre-flight checks for all pipelines
        List<String> pipelineIds = new ArrayList<>();
        for (PipelineInfo p : pipelineList) {
            pipelineIds.add(p.id());
        }
        Map<String, List<String>> preFlightWarnings = healthService.preFlightCheckAll(pipelineIds);

        // Last run info for all pipelines
        Map<String, PipelineHealthService.PipelineRunRecord> lastRuns = healthService.getAllLastRuns();
        Map<String, String> lastRunSummaries = new HashMap<>();
        Map<String, String> lastRunTimes = new HashMap<>();
        Map<String, String> lastRunStatuses = new HashMap<>();
        for (Map.Entry<String, PipelineHealthService.PipelineRunRecord> entry : lastRuns.entrySet()) {
            PipelineHealthService.PipelineRunRecord run = entry.getValue();
            lastRunSummaries.put(entry.getKey(), formatRunSummary(run));
            lastRunTimes.put(entry.getKey(), SHORT_FMT.format(run.completedAt()));
            lastRunStatuses.put(entry.getKey(), run.status());
        }

        // Pipeline registry for JS: id → {triggerUrl, httpMethod, requiresCsrf}
        Map<String, Map<String, Object>> pipelineRegistry = new LinkedHashMap<>();
        for (PipelineInfo p : pipelineList) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("triggerUrl", p.triggerUrl());
            entry.put("httpMethod", p.httpMethod());
            entry.put("requiresCsrf", p.requiresCsrf());
            pipelineRegistry.put(p.id(), entry);
        }

        // Recent pipeline run history (persisted in DB)
        List<PipelineRunEvent> recentEvents = healthService.getRecentHistory(50);
        Map<Long, String> eventTimestamps = new HashMap<>();
        for (PipelineRunEvent event : recentEvents) {
            if (event.startedAt() != null) {
                eventTimestamps.put(event.id(), DISPLAY_FMT.format(event.startedAt()));
            }
        }

        model.addAttribute("pipelines", pipelineList);
        model.addAttribute("pipelineCount", pipelineList.size());
        model.addAttribute("serverTime", DISPLAY_FMT.format(Instant.now()));
        model.addAttribute("preFlightWarnings", preFlightWarnings);
        model.addAttribute("lastRunSummaries", lastRunSummaries);
        model.addAttribute("lastRunTimes", lastRunTimes);
        model.addAttribute("lastRunStatuses", lastRunStatuses);
        model.addAttribute("pipelineRegistry", pipelineRegistry);
        model.addAttribute("recentEvents", recentEvents);
        model.addAttribute("eventTimestamps", eventTimestamps);

        boolean digestPaused = pausePort.isPaused(DIGEST_PAUSE_KEY);
        boolean enterprisePushPaused = pausePort.isPaused(ENTERPRISE_PUSH_PAUSE_KEY);
        boolean cascadePaused = pausePort.isPaused(PIPELINE_CASCADE_PAUSE_KEY);
        model.addAttribute("digestPaused", digestPaused);
        model.addAttribute("enterprisePushPaused", enterprisePushPaused);
        model.addAttribute("cascadePaused", cascadePaused);

        // LLM token usage — last 7 days, broken down by pipeline and by model
        List<LlmCallUsage> recentUsage = llmCallUsagePort.findSince(Instant.now().minus(Duration.ofDays(7)));
        List<LlmUsageSummary> usageByPipeline = llmUsageSummaryService.summarizeByPipeline(recentUsage);
        List<LlmUsageSummary> usageByModel = llmUsageSummaryService.summarizeByModel(recentUsage);
        double totalEstimatedCostUsd = 0;
        long totalTokens = 0;
        for (LlmUsageSummary summary : usageByModel) {
            totalEstimatedCostUsd += summary.estimatedCostUsd();
            totalTokens += summary.totalTokens();
        }
        model.addAttribute("usageByPipeline", usageByPipeline);
        model.addAttribute("usageByModel", usageByModel);
        model.addAttribute("totalEstimatedCostUsd", totalEstimatedCostUsd);
        model.addAttribute("totalUsageTokens", totalTokens);
        model.addAttribute("totalUsageCalls", recentUsage.size());

        // Competitor Source Health — flags COMPETITOR-tier pages re-ingesting the same
        // title repeatedly (stale-content false positives from WebPageHarvester's SHA-256
        // change detection), so an operator can set that source's `active: false` in
        // application.yml without deleting the entry.
        List<NoisySourceEntry> noisySources = articleStoragePort.findNoisyCompetitorSources(
                NOISY_SOURCE_LOOKBACK_DAYS, NOISY_SOURCE_MIN_OCCURRENCES);
        Map<Integer, String> noisySourceLastSeen = new LinkedHashMap<>();
        for (int i = 0; i < noisySources.size(); i++) {
            noisySourceLastSeen.put(i, SHORT_FMT.format(noisySources.get(i).lastSeenAt()));
        }
        model.addAttribute("noisySources", noisySources);
        model.addAttribute("noisySourceLastSeen", noisySourceLastSeen);
        model.addAttribute("noisySourceLookbackDays", NOISY_SOURCE_LOOKBACK_DAYS);

        // Notable Today — merges severe-hype claims, wrongful-death/device-malfunction/
        // privacy-breach liability incidents, and newly proposed payer-litigation/workforce-
        // displacement events from the last 24h, grouped by reason for the template. Reads
        // fields each tracker's own classifier already populated; no new LLM call is made.
        List<NotableItem> notableItems =
                notableTodayService.findNotableSince(Instant.now().minus(NOTABLE_TODAY_LOOKBACK));
        Map<NotableReason, List<NotableItem>> notableByReason = new LinkedHashMap<>();
        for (NotableItem item : notableItems) {
            notableByReason.computeIfAbsent(item.reason(), r -> new ArrayList<>()).add(item);
        }
        Map<String, String> notableOccurredAt = new LinkedHashMap<>();
        for (NotableItem item : notableItems) {
            notableOccurredAt.put(item.sourceId(), SHORT_FMT.format(item.occurredAt()));
        }
        model.addAttribute("notableByReason", notableByReason);
        model.addAttribute("notableOccurredAt", notableOccurredAt);
        model.addAttribute("notableCount", notableItems.size());

        log.debug("pipelines() | return=admin-pipelines, count={}, recentEvents={}, digestPaused={}, enterprisePushPaused={}, cascadePaused={}, usageCalls={}, noisySources={}, notableItems={}",
                  pipelineList.size(), recentEvents.size(), digestPaused, enterprisePushPaused, cascadePaused, recentUsage.size(), noisySources.size(), notableItems.size());
        return "admin-pipelines";
    }

    /**
     * Toggles the digest-send kill switch. When paused, {@code DigestDeliveryScheduler}
     * skips its daily tick entirely until an admin resumes it here.
     *
     * @param paused true to pause, false to resume
     * @return JSON acknowledgement with the new state
     */
    @PostMapping("/digest/pause")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> setDigestPaused(
            @RequestParam(defaultValue = "false") boolean paused) {
        log.debug("setDigestPaused() | paused={}", paused);
        pausePort.setPaused(DIGEST_PAUSE_KEY, paused);
        log.info("setDigestPaused() | Digest send {} by admin", paused ? "paused" : "resumed");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pipelineKey", DIGEST_PAUSE_KEY);
        result.put("paused", paused);
        log.debug("setDigestPaused() | return={}", result);
        return ResponseEntity.ok(result);
    }

    /**
     * Toggles the enterprise-push kill switch. When paused, {@code EnterpriseDataPushScheduler}
     * skips its per-minute sweep entirely (all customers) until an admin resumes it here.
     * Distinct from each schedule's own {@code active} flag — this halts every schedule at once.
     *
     * @param paused true to pause, false to resume
     * @return JSON acknowledgement with the new state
     */
    @PostMapping("/enterprise-push/pause")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> setEnterprisePushPaused(
            @RequestParam(defaultValue = "false") boolean paused) {
        log.debug("setEnterprisePushPaused() | paused={}", paused);
        pausePort.setPaused(ENTERPRISE_PUSH_PAUSE_KEY, paused);
        log.info("setEnterprisePushPaused() | Enterprise push {} by admin", paused ? "paused" : "resumed");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pipelineKey", ENTERPRISE_PUSH_PAUSE_KEY);
        result.put("paused", paused);
        log.debug("setEnterprisePushPaused() | return={}", result);
        return ResponseEntity.ok(result);
    }

    /**
     * Toggles the pipeline-cascade kill switch. When paused, every remaining step of
     * {@code StartupPipelineOrchestrator.runAllPipelines()} (and the standalone deal-detection
     * cron) is skipped and recorded as {@code SKIPPED} rather than run — an admin can halt a
     * misbehaving cascade mid-run without a redeploy. Broader than the digest/enterprise-push
     * switches: it covers the whole 16-pipeline cascade, not a single one-shot send.
     *
     * @param paused true to pause, false to resume
     * @return JSON acknowledgement with the new state
     */
    @PostMapping("/cascade/pause")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> setCascadePaused(
            @RequestParam(defaultValue = "false") boolean paused) {
        log.debug("setCascadePaused() | paused={}", paused);
        pausePort.setPaused(PIPELINE_CASCADE_PAUSE_KEY, paused);
        log.info("setCascadePaused() | Pipeline cascade {} by admin", paused ? "paused" : "resumed");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pipelineKey", PIPELINE_CASCADE_PAUSE_KEY);
        result.put("paused", paused);
        log.debug("setCascadePaused() | return={}", result);
        return ResponseEntity.ok(result);
    }

    /**
     * Returns pre-flight check results for all pipelines as JSON.
     *
     * @return map of pipeline ID to warnings list
     */
    @GetMapping("/preflight")
    @ResponseBody
    public ResponseEntity<Map<String, List<String>>> preflight() {
        log.debug("preflight()");
        List<PipelineInfo> pipelineList = buildPipelineList();
        List<String> ids = new ArrayList<>();
        for (PipelineInfo p : pipelineList) {
            ids.add(p.id());
        }
        Map<String, List<String>> result = healthService.preFlightCheckAll(ids);
        log.debug("preflight() | return={} entries", result.size());
        return ResponseEntity.ok(result);
    }

    /**
     * Performs a dry-run check for a specific pipeline.
     *
     * @param id the pipeline identifier
     * @return dry-run result
     */
    @GetMapping("/dry-run/{id}")
    @ResponseBody
    public ResponseEntity<PipelineHealthService.DryRunResult> dryRun(@PathVariable String id) {
        log.debug("dryRun() | id={}", id);
        PipelineHealthService.DryRunResult result = healthService.dryRun(id);
        log.debug("dryRun() | return={}", result);
        return ResponseEntity.ok(result);
    }

    /**
     * Records a pipeline run result reported by the browser after direct
     * execution. Called by JavaScript after each pipeline fetch completes.
     *
     * @param id   the pipeline identifier
     * @param body run result details from the browser
     * @return acknowledgement
     */
    @PostMapping("/record/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, String>> recordRun(
            @PathVariable String id,
            @RequestBody Map<String, Object> body) {
        log.debug("recordRun() | id={}, body={}", id, body);

        String status = (String) body.getOrDefault("status", "UNKNOWN");
        String message = (String) body.getOrDefault("message", "");
        long durationMs = body.containsKey("durationMs")
                ? ((Number) body.get("durationMs")).longValue() : 0;

        Instant completedAt = Instant.now();
        Instant startedAt = completedAt.minusMillis(durationMs);

        PipelineHealthService.PipelineRunRecord record;
        if ("SUCCESS".equals(status)) {
            record = PipelineHealthService.PipelineRunRecord.success(id, 1, startedAt, completedAt);
        } else {
            record = PipelineHealthService.PipelineRunRecord.failure(id, message, startedAt, completedAt);
        }
        healthService.recordRun(id, record);

        Map<String, String> result = new LinkedHashMap<>();
        result.put("recorded", "true");
        log.debug("recordRun() | return=recorded");
        return ResponseEntity.ok(result);
    }

    /**
     * Returns last run info for all pipelines as JSON.
     *
     * @return map of pipeline ID to run record
     */
    @GetMapping("/last-runs")
    @ResponseBody
    public ResponseEntity<Map<String, PipelineHealthService.PipelineRunRecord>> lastRuns() {
        log.debug("lastRuns()");
        Map<String, PipelineHealthService.PipelineRunRecord> result = healthService.getAllLastRuns();
        log.debug("lastRuns() | return={} entries", result.size());
        return ResponseEntity.ok(result);
    }

    /**
     * Manually triggers the full newsletter pipeline: ingest, generate, deliver.
     * Bypasses the auto-send override check — always sends.
     *
     * @return JSON result with draftId and recipient count
     */
    @PostMapping("/newsletter/generate-and-send")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> generateAndSendNewsletter() {
        log.debug("generateAndSendNewsletter()");
        return asyncRunner.runAsync("newsletter-send", () -> newsletterScheduler.runWeeklyDraftGeneration());
    }

    /**
     * Manually triggers the FREE-tier digest send. Independent of the paid
     * newsletter pipeline above — builds a fresh digest and delivers it to
     * all active FREE subscribers. Use this if the scheduled daily run failed.
     *
     * @return JSON result with recipient count
     */
    @PostMapping("/digest/send")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> sendDigest() {
        log.debug("sendDigest()");
        return asyncRunner.runAsync("digest-send", () -> deliverUseCase.deliverDigest());
    }

    /**
     * Manually triggers the daily market digest pipeline for today.
     * Idempotent — if a digest already exists for today it is returned unchanged.
     *
     * @return JSON result with entry count, date, and duration
     */
    @PostMapping("/market-digest/generate")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> generateMarketDigest() {
        log.debug("generateMarketDigest()");
        return asyncRunner.runAsync("market-digest", () -> marketDigestService.generateDailyDigest(LocalDate.now()));
    }

    /**
     * Manually triggers one pass of the price-reaction poller for all due,
     * uncaptured horizons across recent market digest entries.
     * Idempotent — skips horizons already captured.
     *
     * @return JSON result with snapshot count and duration
     */
    @PostMapping("/market-digest/price-reactions/capture")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> captureMarketPriceReactions() {
        log.debug("captureMarketPriceReactions()");
        return asyncRunner.runAsync("price-reaction-capture", () -> priceReactionService.capturePendingReactions(Instant.now()));
    }

    /**
     * Manually triggers keyword trend detection — the same pipeline that runs
     * automatically on Sunday mornings. Analyzes keyword frequency across 30/90/180-day
     * windows, classifies rising/fading/new signals, generates Perplexity summaries,
     * and persists the snapshot. Runs synchronously — expect 15-20 minutes.
     *
     * @return JSON result with signal count and duration
     */
    @PostMapping("/trend-detection/run")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runTrendDetection() {
        log.debug("runTrendDetection()");
        return asyncRunner.runAsync("trend-detection", () -> detectTrendsUseCase.detectTrends());
    }

    /**
     * Manually triggers frontier claim detection with a configurable lookback window.
     *
     * <p>Fetches recent articles, sends them to the LLM in batches of 10,
     * deduplicates by company + claim-text hash, and persists new claims.
     * Results are visible at {@code /dashboard/claims}.
     *
     * @param days       lookback window in days (default 30, capped at 365)
     * @param titleMatch optional comma-separated list of case-insensitive substrings;
     *                   when present, only articles whose title contains at least one
     *                   match are classified. Scopes a wide historical backfill to a
     *                   specific set of companies instead of re-classifying the entire
     *                   article corpus for that window.
     * @return JSON result with claim count and duration
     */
    @PostMapping("/claims/detect")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> detectFrontierClaims(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) String titleMatch) {
        int effectiveDays = Math.min(days, 365);
        log.debug("detectFrontierClaims() | days={}, effectiveDays={}, titleMatch={}",
                  days, effectiveDays, titleMatch);
        return asyncRunner.runAsync("claim-detection", () -> {
            List<NewsArticle> articles = articleIngestionPort.fetchRecentArticles(effectiveDays);
            if (titleMatch != null && !titleMatch.isBlank()) {
                List<String> keywords = Arrays.stream(titleMatch.split(","))
                        .map(String::trim)
                        .filter(k -> !k.isEmpty())
                        .map(k -> k.toLowerCase(Locale.ROOT))
                        .toList();
                articles = articles.stream()
                        .filter(a -> a.title() != null
                                && keywords.stream().anyMatch(k -> a.title().toLowerCase(Locale.ROOT).contains(k)))
                        .toList();
            }
            trackFrontierClaimsUseCase.detectClaims(articles);
        });
    }

    /**
     * Manually triggers the outreach sync pipeline.
     *
     * <p>Creates NOT_STARTED EMPLOYMENT and SUBSCRIPTION outreach rows for every
     * company in the healthcare AI directory that does not yet have them.
     * Idempotent — safe to run multiple times.
     *
     * @return JSON result with created row count and duration
     */
    @PostMapping("/outreach-sync/run")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runOutreachSync() {
        log.debug("runOutreachSync()");
        return asyncRunner.runAsync("outreach-sync", () -> outreachSyncService.syncOutreachRows());
    }

    /**
     * Manually triggers wiki page embedding — the same pipeline that runs automatically
     * at 08:15 UTC after the wiki lint. Embeds all wiki pages whose current revision has
     * not yet been pushed to the vector store, enabling hybrid keyword + semantic search.
     * Idempotent — already-embedded pages at their current revision are skipped.
     *
     * @return JSON result with page count and duration
     */
    @PostMapping("/wiki-embedding/run")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runWikiEmbedding() {
        log.debug("runWikiEmbedding()");
        return asyncRunner.runAsync("wiki-embedding", () -> wikiEmbeddingScheduler.embedWikiPages());
    }

    /**
     * Manually triggers the liability incident classification scan — the same pipeline
     * that runs automatically at 06:45 UTC daily. Scans LEGAL-tier articles harvested
     * within {@code aihealthcare.liability.lookback-days} (default 7) for candidate
     * incidents, skips URLs already in the registry, and proposes new
     * {@code PENDING_REVIEW} incidents via LLM classification for admin approval
     * at {@code /admin/liability}. Idempotent — re-running does not duplicate
     * incidents already proposed from the same source URL.
     *
     * @return JSON acknowledgement; the scan runs in the background
     */
    @PostMapping("/liability/classify")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runLiabilityClassification() {
        log.debug("runLiabilityClassification()");
        return asyncRunner.runAsync("liability-classify", liabilityClassificationScheduler::scanAndPropose);
    }

    /**
     * Manually triggers the workforce displacement classification scan — the same
     * pipeline that runs automatically at 06:55 UTC daily. Scans COMPETITOR/INDUSTRY/
     * PERPLEXITY-tier articles harvested within
     * {@code aihealthcare.workforce-displacement.lookback-days} (default 7) for candidate
     * layoffs, offshoring moves, and AI-automation job cuts, skips URLs already in the
     * registry, and proposes new {@code PENDING_REVIEW} events via LLM classification for
     * admin approval at {@code /admin/workforce-displacement}. Idempotent — re-running
     * does not duplicate events already proposed from the same source URL.
     *
     * @return JSON acknowledgement; the scan runs in the background
     */
    @PostMapping("/workforce-displacement/classify")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runWorkforceDisplacementClassification() {
        log.debug("runWorkforceDisplacementClassification()");
        return asyncRunner.runAsync("workforce-displacement-classify", workforceDisplacementClassificationScheduler::scanAndPropose);
    }

    /**
     * Manually triggers the H-1B LCA disclosure harvest — the same pipeline that
     * runs automatically monthly. Resolves the current federal fiscal quarter's
     * DOL OFLC Disclosure Data file, skips re-parsing if unchanged since the last
     * run, and (if changed) streams, filters, and aggregates healthcare-sector/
     * directory-matched filing counts into {@code h1b_lca_filing_summary}. No LLM
     * calls — pure structured-data ingestion.
     *
     * @return JSON acknowledgement; the harvest runs in the background
     */
    @PostMapping("/h1b-lca/harvest")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runH1bLcaHarvest() {
        log.debug("runH1bLcaHarvest()");
        return asyncRunner.runAsync("h1b-lca-harvest", h1bLcaHarvestScheduler::harvest);
    }

    /**
     * Manually triggers the FDA MAUDE AI/ML device adverse-event harvest (MD-1) —
     * the same pipeline that runs automatically weekly. Refreshes the FDA AI/ML
     * device clearance-number allowlist first (otherwise only refreshed monthly, so
     * a first manual run on a fresh deploy would find an empty allowlist), then
     * pulls the lookback window's Death/Injury MAUDE reports from openFDA, keeps
     * those for allowlisted devices, skips reports already proposed, and saves the
     * rest as {@code PENDING_REVIEW} liability incidents for admin approval at
     * {@code /admin/liability}. No LLM calls.
     *
     * @return JSON acknowledgement; the harvest runs in the background
     */
    @PostMapping("/maude/harvest")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runMaudeHarvest() {
        log.debug("runMaudeHarvest()");
        return asyncRunner.runAsync("maude-harvest", () -> {
            maudeAllowlistRefreshScheduler.refresh();
            maudeHarvestScheduler.harvest();
        });
    }

    /**
     * Manually refreshes the FDA AI Device Tracker's device list (FDA-1): downloads FDA's
     * AI-enabled device CSV and upserts every row into {@code fda_ai_device}. One 150 KB
     * request, no LLM calls. Independent of the MAUDE harvest above.
     *
     * @return JSON acknowledgement; the refresh runs in the background
     */
    @PostMapping("/fda-ai-devices/refresh")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> runFdaAiDeviceRefresh() {
        log.debug("runFdaAiDeviceRefresh()");
        return asyncRunner.runAsync("fda-ai-devices", fdaAiDeviceRefreshScheduler::refresh);
    }

    /**
     * Exports the wiki knowledge base as an OKF v0.2 bundle — a directory of markdown
     * files with YAML frontmatter consumable by Obsidian, MkDocs, Hugo, raw git diff, etc.
     *
     * <p>No LLM calls — pure serialization of existing wiki pages and contradictions from
     * the database. The bundle is written to the path configured by
     * {@code aihealthcare.wiki.okf-export-dir} (default: {@code ~/wiki-bundle}).
     *
     * @return JSON result with page count, contradiction count, and bundle directory
     */
    @PostMapping("/wiki-okf/export")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> exportWikiOkfBundle() {
        log.debug("exportWikiOkfBundle()");
        return asyncRunner.runAsync("wiki-okf-export", () -> {
            var result = okfBundleExporter.exportBundle();
            log.info("exportWikiOkfBundle() | exported {} pages, {} contradictions to {}",
                    result.pageCount(), result.contradictionCount(), result.bundleDir());
        });
    }

    /**
     * Re-attaches source articles to wiki pages that have none: nearest articles by vector similarity,
     * verified by the faithfulness judge before any source ref is saved. LLM cost: one Sonnet call per 5 pages.
     */
    @PostMapping("/wiki-sources/reattach")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> reattachWikiSources(
            @RequestParam(defaultValue = "25") int limit) {
        log.debug("reattachWikiSources() | limit={}", limit);
        int capped = Math.max(1, Math.min(limit, 300));
        return asyncRunner.runAsync("wiki-sources-reattach", () -> wikiSourceReattach.reattach(capped));
    }

    /**
     * Re-runs the wiki faithfulness judge over a limited number of still-unchecked pages (LLM cost:
     * roughly one Sonnet call per 5 pages). Start small, e.g. {@code limit=25}, and read the logged summary.
     */
    @PostMapping("/wiki-faithfulness/recheck")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> recheckWikiFaithfulness(
            @RequestParam(defaultValue = "25") int limit) {
        log.debug("recheckWikiFaithfulness() | limit={}", limit);
        int capped = Math.max(1, Math.min(limit, 200));
        return asyncRunner.runAsync("wiki-faithfulness-recheck", () -> wikiFaithfulnessRecheck.recheckUnchecked(capped));
    }

    /**
     * Syncs the NotebookLM corpus from EC2 to the local dev machine via SSH + SCP.
     *
     * <p>EC2 runs {@code ResearchHarvestScheduler} (06:00 &amp; 12:00 UTC daily),
     * continuously writing article
     * {@code .txt} files and date-stamped summaries into
     * {@code /opt/aihealthcare/NotebookLMDirectory}. This endpoint:
     * <ol>
     *   <li>SSH-creates a tar of all article files and the summaries directory on EC2.</li>
     *   <li>SCPs the tar to the local machine's temp directory.</li>
     *   <li>Extracts into {@code C:/workspaces/MiscFiles/NotebookLMDirectory} —
     *       never overwriting files already present locally ({@code --keep-old-files}).</li>
     *   <li>Removes the temp tar from both sides.</li>
     * </ol>
     *
     * <p>Returns 503 immediately if the EC2 PEM key is not found at its expected
     * local path — this endpoint only functions on the dev machine, not when the
     * app is deployed to EC2 itself.
     *
     * @return JSON result with article and summary counts before/after sync
     */
    @PostMapping("/notebooklm/sync")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> syncNotebookLm() {
        log.debug("syncNotebookLm()");

        Path keyPath = Paths.get("C:/workspaces/SpringAIClaude/N_VaKeyPair.pem");

        if (!Files.exists(keyPath)) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("status", "FAILED");
            result.put("message", "EC2 PEM key not found at " + keyPath
                    + " — this pipeline only works on the local dev machine, not EC2.");
            log.warn("syncNotebookLm() | key not found: {}", keyPath);
            log.debug("syncNotebookLm() | return=503");
            return ResponseEntity.status(503).body(result);
        }

        String key      = keyPath.toString();
        String ip       = "100.61.13.237";
        String ssh      = "C:/Windows/System32/OpenSSH/ssh.exe";
        String scp      = "C:/Windows/System32/OpenSSH/scp.exe";
        String tmpTar   = System.getProperty("java.io.tmpdir").replace('\\', '/') + "/notebooklm_full.tar.gz";
        String localDir = "C:/workspaces/MiscFiles/NotebookLMDirectory";

        return asyncRunner.runAsync("notebooklm-sync", () -> {
            try {
                int articlesBefore  = countFiles(localDir, ".txt");
                int summariesBefore = countFiles(localDir + "/summaries", null);

                // Step 1 — create tar on EC2 (articles + summaries)
                log.info("syncNotebookLm() | step 1: creating EC2 tar");
                runProcess(ssh, "-i", key, "-o", "StrictHostKeyChecking=no",
                        "ec2-user@" + ip,
                        "cd /opt/aihealthcare/NotebookLMDirectory && tar -czf /tmp/notebooklm_full.tar.gz *.txt summaries/");

                // Step 2 — download tar
                log.info("syncNotebookLm() | step 2: downloading tar from EC2");
                runProcess(scp, "-i", key, "-o", "StrictHostKeyChecking=no",
                        "ec2-user@" + ip + ":/tmp/notebooklm_full.tar.gz", tmpTar);

                // Step 3 — extract locally, never overwriting existing files
                log.info("syncNotebookLm() | step 3: extracting to {}", localDir);
                runProcess("tar", "-xzf", tmpTar, "-C", localDir, "--keep-old-files");

                // Step 4 — cleanup
                Files.deleteIfExists(Paths.get(tmpTar));
                runProcess(ssh, "-i", key, "-o", "StrictHostKeyChecking=no",
                        "ec2-user@" + ip, "rm -f /tmp/notebooklm_full.tar.gz");

                int articlesAfter  = countFiles(localDir, ".txt");
                int summariesAfter = countFiles(localDir + "/summaries", null);
                log.info("syncNotebookLm() | complete: +{} articles, +{} summaries",
                        articlesAfter - articlesBefore, summariesAfter - summariesBefore);
            } catch (Exception ex) {
                throw new RuntimeException("NotebookLM sync failed: " + ex.getMessage(), ex);
            }
        });
    }

    /**
     * Runs an external process and blocks until it exits. Throws {@link IOException}
     * with captured output if the exit code is non-zero.
     *
     * @param cmd command and arguments
     * @throws IOException          if the process fails or cannot start
     * @throws InterruptedException if the calling thread is interrupted while waiting
     */
    private void runProcess(String... cmd) throws IOException, InterruptedException {
        log.debug("runProcess() | cmd={}", String.join(" ", cmd));
        Process process = new ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start();
        byte[] output = process.getInputStream().readAllBytes();
        process.waitFor();
        int exit = process.exitValue();
        if (exit != 0) {
            throw new IOException("Command failed (exit=" + exit + "): " + new String(output).trim());
        }
        log.debug("runProcess() | return=void (exit=0)");
    }

    /**
     * Counts files in a directory, optionally filtered by extension suffix.
     *
     * @param dir       directory path (relative or absolute)
     * @param extension file extension filter (e.g. {@code ".txt"}); null counts all files
     * @return file count; 0 if directory does not exist
     */
    private int countFiles(String dir, String extension) {
        log.debug("countFiles() | dir={}, extension={}", dir, extension);
        File d = new File(dir);
        if (!d.exists() || !d.isDirectory()) {
            log.debug("countFiles() | return=0 (not found)");
            return 0;
        }
        String[] files = extension != null
                ? d.list((f, name) -> name.endsWith(extension))
                : d.list((f, name) -> new File(f, name).isFile());
        int count = files != null ? files.length : 0;
        log.debug("countFiles() | return={}", count);
        return count;
    }

    private String formatRunSummary(PipelineHealthService.PipelineRunRecord run) {
        if ("SUCCESS".equals(run.status())) {
            return "OK in " + run.durationMs() + "ms";
        } else if ("FAILED".equals(run.status())) {
            String err = run.errors().isEmpty() ? "unknown" : run.errors().get(0);
            if (err.length() > 80) err = err.substring(0, 80) + "...";
            return "Failed: " + err;
        } else {
            return run.itemsProcessed() + " processed, " + run.itemsFailed() + " failed";
        }
    }

    private List<PipelineInfo> buildPipelineList() {
        log.debug("buildPipelineList()");

        List<PipelineInfo> list = new ArrayList<>();

        // ── High LLM cost (most complex first) ──────────────────────────────
        list.add(new PipelineInfo("market-digest", "Market Digest Generator",
                "Generates the daily AI healthcare market digest: researches news via Perplexity, classifies market impact via Claude, persists digest. Idempotent — safe to re-run for today.",
                "Daily 07:00 AM CT", "MarketDigestScheduler",
                "/admin/pipelines/market-digest/generate", "POST", true, "~3 min", "High (LLM cost)"));

        list.add(new PipelineInfo("price-reaction-capture", "Market Price Reaction Capture",
                "Polls Alpaca for stock price moves at 1h/4h/1d/3d horizons after each qualifying market digest entry. Idempotent — skips horizons already captured. Run after market hours to pick up 1d/3d closes.",
                "Hourly (top of hour)", "MarketAnalysisScheduler",
                "/admin/pipelines/market-digest/price-reactions/capture", "POST", true, "~15 sec", "Low"));

        list.add(new PipelineInfo("wiki-compile", "Wiki Compilation",
                "Compiles recent articles into wiki pages via LLM with provenance and contradiction detection. Requires AI API key.",
                "After daily feed harvest", "FeedHarvestScheduler",
                "/monitoring/wiki/compile", "POST", false, "~5 min", "High (LLM cost)"));

        list.add(new PipelineInfo("newsletter-send", "Newsletter Generate & Send",
                "Runs the full paid-newsletter pipeline on demand: ingest the trailing week's articles across all topics, generate draft via AI, and deliver to ENTERPRISE/SUBSCRIBER/DEMO subscribers. Use this if the scheduled run failed. Does not send the FREE digest — see below.",
                "Weekly Monday 08:00 UTC", "NewsletterGenerationScheduler",
                "/admin/pipelines/newsletter/generate-and-send", "POST", true, "~30 sec", "High (LLM cost)"));

        list.add(new PipelineInfo("digest-send", "FREE Digest Send",
                "Builds a fresh digest (with Article of the Day) and delivers it to all active FREE subscribers. Independent of the paid newsletter pipeline above. Use this if the scheduled daily run failed.",
                "Daily midnight UTC", "DigestDeliveryScheduler",
                "/admin/pipelines/digest/send", "POST", true, "~15 sec", "High (LLM cost)"));

        list.add(new PipelineInfo("wiki-gap-analysis", "Wiki Gap Analysis",
                "Analyzes recent articles against wiki coverage to identify knowledge gaps with specific article references. Requires AI API key.",
                "Weekly after wiki lint", "FeedHarvestScheduler",
                "/monitoring/wiki/gap-analysis", "POST", false, "~2 min", "High (LLM cost)"));

        list.add(new PipelineInfo("topic-summaries", "Topic Summary Generation",
                "Generates AI-powered 3-sentence summaries for each news topic. Requires AI API key.",
                "After daily feed harvest", "FeedHarvestScheduler",
                "/api/v1/monitoring/summaries", "POST", false, "~3 min", "High (LLM cost)"));

        // ── High CPU + API ───────────────────────────────────────────────────
        list.add(new PipelineInfo("embedding", "Article Embedding",
                "Embeds new articles into vector store for semantic search. Skips already-embedded articles. Requires pgvector.",
                "Daily 07:00 UTC", "EmbeddingScheduler",
                "/api/v1/monitoring/embeddings", "POST", false, "~10 min", "High (CPU + API)"));

        list.add(new PipelineInfo("wiki-embedding", "Wiki Page Embedding",
                "Embeds wiki pages into the shared vector store so hybrid search can find them via semantic similarity. " +
                "Only processes pages whose current revision has not yet been embedded (revision > lastEmbeddedRevision). " +
                "Idempotent — re-compiled pages overwrite their prior embedding in place. " +
                "Runs automatically at 08:15 UTC (15 min after wiki lint). " +
                "Trigger manually after a fresh wiki compilation to make new pages immediately searchable.",
                "Daily 08:15 UTC", "WikiEmbeddingScheduler",
                "/admin/pipelines/wiki-embedding/run", "POST", true, "~1-2 min", "High (CPU + API)"));

        list.add(new PipelineInfo("wiki-okf-export", "Wiki OKF Bundle Export",
                "Exports all wiki pages and contradictions as an OKF v0.2 bundle — markdown files with YAML frontmatter " +
                "(type, title, description, tags, generated, sources, status). Zero LLM cost — pure serialization of existing " +
                "DB data. Output written to ~/wiki-bundle/ (configurable via aihealthcare.wiki.okf-export-dir). " +
                "Bundle is consumable by Obsidian, MkDocs, Hugo, or any markdown tool. " +
                "Includes index.md files at root and each type subdirectory for progressive disclosure.",
                "Manual only", "OkfBundleExporterAdapter",
                "/admin/pipelines/wiki-okf/export", "POST", true, "~2 sec", "Minimal"));

        // ── Medium LLM ───────────────────────────────────────────────────────
        list.add(new PipelineInfo("legal-trends", "Legal Trend Detection",
                "Detects trends in legal, policy, and regulatory articles via LLM-based topic extraction.",
                "Weekly Sunday 09:00 UTC", "LegalTrendScheduler",
                "/dashboard/legal/trends/detect", "POST", true, "~1 min", "Medium (LLM)"));

        list.add(new PipelineInfo("liability-classify", "Liability Incident Classification",
                "Scans LEGAL-tier articles harvested in the last 7 days (aihealthcare.liability.lookback-days), " +
                "skips URLs already in the registry, and sends the rest to Claude Haiku to propose new liability " +
                "incidents. Proposals are saved as PENDING_REVIEW for admin approval at /admin/liability — nothing " +
                "publishes to the public registry without review. Capped at aihealthcare.liability.max-articles-per-run " +
                "(default 20) per execution. Idempotent — already-classified source URLs are skipped.",
                "Daily 06:45 UTC", "LiabilityClassificationScheduler",
                "/admin/pipelines/liability/classify", "POST", true, "~30 sec", "Medium (LLM)"));

        list.add(new PipelineInfo("workforce-displacement-classify", "Workforce Displacement Classification",
                "Scans COMPETITOR/INDUSTRY/PERPLEXITY-tier articles harvested in the last 7 days " +
                "(aihealthcare.workforce-displacement.lookback-days), skips URLs already in the registry, and sends " +
                "the rest to Claude Haiku to propose new layoff/offshoring/AI-automation events. Proposals are saved " +
                "as PENDING_REVIEW for admin approval at /admin/workforce-displacement — nothing publishes to the " +
                "public registry without review. Capped at aihealthcare.workforce-displacement.max-articles-per-run " +
                "(default 20) per execution. Idempotent — already-classified source URLs are skipped.",
                "Daily 06:55 UTC", "WorkforceDisplacementClassificationScheduler",
                "/admin/pipelines/workforce-displacement/classify", "POST", true, "~30 sec", "Medium (LLM)"));

        list.add(new PipelineInfo("h1b-lca-harvest", "H-1B LCA Disclosure Harvest",
                "Resolves the current federal fiscal quarter's DOL OFLC H-1B LCA Disclosure Data file, skips " +
                "re-downloading/re-parsing if unchanged since the last run (SHA-256 content-hash gate), and — if " +
                "changed — streams the 150-240MB .xlsx (Apache POI SAX reader, never materialized fully in memory), " +
                "filters to Health Care/Social Assistance NAICS codes or employers already in the Company Directory, " +
                "and aggregates certified-filing counts by employer/fiscal-quarter/SOC-code into " +
                "h1b_lca_filing_summary. Surfaces as a neutral 'H-1B Filing Activity' fact panel on company pages and " +
                "as corroboration context for the Workforce Displacement classifier's H1B_SUBSTITUTION type — never " +
                "an automatic trigger on its own. No LLM calls.",
                "Monthly, 1st @ 07:00 UTC", "H1bLcaHarvestScheduler",
                "/admin/pipelines/h1b-lca/harvest", "POST", true, "Several min (large file)", "None (no LLM)"));

        list.add(new PipelineInfo("maude-harvest", "FDA MAUDE AI/ML Device Adverse Events",
                "Refreshes the allowlist of FDA authorization numbers on FDA's own AI-Enabled Medical Devices list, " +
                "then pulls every Death/Injury report received in the last 35 days " +
                "(aihealthcare.maude.lookback-days) from openFDA's MAUDE device/event API, keeps only reports whose " +
                "pma_pmn_number is on that allowlist (exact match, no name guessing), skips reports already proposed, " +
                "and saves the rest as PENDING_REVIEW incidents (FDA Flag / Device Malfunction) for admin approval " +
                "at /admin/liability — nothing publishes to /liability without review. A match means a mandatory " +
                "adverse-event report exists for an FDA-listed AI/ML device, not that the AI caused the harm; it " +
                "does not cover non-FDA-cleared software such as consumer chatbots. Pages through tens of thousands " +
                "of openFDA reports per run (faster with aihealthcare.maude.api-key set). No LLM calls.",
                "Weekly Wed 07:30 UTC (allowlist: monthly, 1st @ 06:15 UTC)", "MaudeHarvestScheduler",
                "/admin/pipelines/maude/harvest", "POST", true, "Several min (paged openFDA pull)", "None (no LLM)"));

        list.add(new PipelineInfo("fda-ai-devices", "FDA AI Device Tracker refresh",
                "Downloads FDA's own AI-Enabled Medical Devices list as a CSV (decision date, submission number, " +
                "device, company, panel, product code) and upserts every row into fda_ai_device, which backs the " +
                "public /fda-ai tracker. Rows are never deleted. Separate from the MAUDE allowlist. Fails loudly " +
                "(admin alert) if FDA changes the CSV header or returns fewer than 1,000 rows. No LLM calls.",
                "Weekly Mon 06:30 UTC", "FdaAiDeviceRefreshScheduler",
                "/admin/pipelines/fda-ai-devices/refresh", "POST", true, "Seconds (one 150 KB download)", "None (no LLM)"));

        list.add(new PipelineInfo("research-harvest", "Research Harvest (Perplexity)",
                "Runs the COMBINED research pipeline (Perplexity + Google) for all configured topics. Persists new articles to DB.",
                "Daily 06:00 & 12:00 UTC", "ResearchHarvestScheduler",
                "/api/v1/monitoring/research-harvest", "POST", false, "~5 min", "Medium (LLM)"));

        list.add(new PipelineInfo("company-discovery", "Company Discovery (Perplexity)",
                "Discovers AI healthcare companies via Perplexity API: broad discovery, structured extraction, cross-validation. Deduplicates against DB.",
                "Weekly Sunday 06:00 UTC", "CompanyDiscoveryScheduler",
                "/api/v1/monitoring/company-discovery", "POST", false, "~5 min", "Medium (LLM)"));

        list.add(new PipelineInfo("deal-signals", "Deal Signal Detection",
                "Keyword-scans the last 7 days of articles for funding/acquisition/partnership/IPO/product-launch signals, then sends matches to Claude for confirmation and enrichment (amount, counterparty, analysis). Falls back to keyword-only classification only when no LLM port is configured — not when an LLM call transiently fails, so a bad API key can silently drop keyword-matched candidates. Previously only ran as a step inside Run Full Cascade with no way to test it in isolation.",
                "Manual only (also runs inside Run Full Cascade)", "StartupPipelineOrchestrator (cascade step)",
                "/api/v1/deals/detect", "POST", false, "~1-3 min", "Medium (LLM)"));

        list.add(new PipelineInfo("framework-analysis", "Framework Competitive Analysis",
                "Scores all configured AI healthcare companies (AWS, Anthropic, OpenAI, Google) across 6 dimensions " +
                "(Technical Maturity, Clinical Validation, Regulatory Positioning, Platform Strategy, Market Momentum, Developer Experience) " +
                "using Claude. Stores exact article IDs used in each analysis — run this to refresh the 'Articles Analyzed' count " +
                "on the /dashboard/frameworks pages after new articles have been harvested.",
                "Manual only (also runs inside Run Full Cascade)", "StartupPipelineOrchestrator (cascade step)",
                "/api/v1/frameworks/analyze", "POST", false, "~2-4 min", "Medium (LLM)"));

        list.add(new PipelineInfo("claim-detection", "Frontier Claim Detection",
                "Scans up to 1 year of articles for claims made by frontier AI companies " +
                "(OpenAI, Anthropic, Google, Meta, Microsoft, NVIDIA, etc.) and classifies each by evidence quality: " +
                "EVIDENCE_BACKED (peer-reviewed / independently verified), ALLEGED_UNVERIFIED (stated without citation), " +
                "MARKETING_HYPE (superlatives without data), CONTRADICTED (conflicts with other sourced evidence), " +
                "RETRACTED (company walked it back). LLM processes articles in batches of 10 and writes structured " +
                "evidence notes explaining each verdict. Deduplicates by company + claim-text before persisting. " +
                "This button triggers a 365-day scan; pass ?days=N (max 365) to override. " +
                "Also runs automatically as cascade step 15 in StartupPipelineOrchestrator (1-day window). " +
                "Results visible at /dashboard/claims.",
                "Manual only (also runs inside Run Full Cascade)", "StartupPipelineOrchestrator (cascade step 15)",
                "/admin/pipelines/claims/detect?days=365", "POST", true, "~3-8 min", "Medium (LLM)"));

        // ── Medium (no LLM) ──────────────────────────────────────────────────
        list.add(new PipelineInfo("legal-backfill", "Legal & Regulatory Backfill",
                "Backfills legal articles from CourtListener and PubMed, plus regulatory events. Configurable lookback window.",
                "Manual only", "None",
                "/monitoring/legal-backfill?days=30", "POST", false, "~3 min", "Medium"));

        list.add(new PipelineInfo("pubmed-backfill", "PubMed Article Backfill",
                "Queries PubMed E-utilities API across 11 predefined healthcare AI search queries.",
                "Manual only", "None",
                "/monitoring/backfill?fromYear=2024&toYear=2026&maxPerQuery=20", "POST", false, "~2 min", "Medium"));

        // ── Low ──────────────────────────────────────────────────────────────
        list.add(new PipelineInfo("rss-feeds", "RSS Feed Harvest",
                "Harvests articles from all configured RSS feeds (ACADEMIC, REGULATORY, INDUSTRY). Runs relevance filter, saves to DB.",
                "Daily 04:00 UTC", "FeedHarvestScheduler",
                "/api/v1/monitoring/feeds", "POST", false, "~2 min", "Low"));

        list.add(new PipelineInfo("competitor", "Competitor Web Pages",
                "Scrapes competitor pages (Anthropic, Perplexity, Google, OpenAI, Epic) for content changes via SHA-256 hashing. Saves changed content as articles to news_articles table.",
                "Daily 05:00 UTC", "WebMonitoringScheduler",
                "/api/v1/monitoring/harvest", "POST", false, "~1 min", "Low"));

        list.add(new PipelineInfo("huggingface", "HuggingFace Model Discovery",
                "Discovers healthcare AI models from HuggingFace API with metadata (likes, library, card data).",
                "Daily 05:30 UTC", "WebMonitoringScheduler",
                "/api/v1/monitoring/huggingface", "POST", false, "~30 sec", "Low"));

        list.add(new PipelineInfo("regulatory", "Regulatory Harvest",
                "Harvests FDA 510(k), De Novo, and CMS rules from federal APIs. Deduplicates by reference number. Matches watchlists.",
                "Daily 04:30 UTC", "RegulatoryHarvestScheduler",
                "/monitoring/regulatory/harvest", "POST", false, "~1 min", "Low"));

        list.add(new PipelineInfo("legislation-seed", "Legislation Registry Seed",
                "Seeds 58 health-AI laws (43 state + 15 federal) from bundled JSON on every startup. " +
                "Covers enacted statutes, executive orders, agency rules (FDA/CMS/ONC/HHS), and pending bills. " +
                "Idempotent — existing records are updated only if the dataset version is newer. " +
                "No manual trigger needed; runs automatically via StateLawSeedRunner (@Order 1).",
                "Every startup", "StateLawSeedRunner",
                null, null, false, "<1 sec", "Minimal"));

        list.add(new PipelineInfo("legislation-monitor", "Legislation Source Monitor",
                "Re-fetches all law source URLs across the 58-law registry (43 state + 15 federal), " +
                "computes SHA-256 content hashes, and records LawChangeEvent records in the law_change_events table " +
                "when content has drifted since the last check. Updates state_law_sources with lastFetchedAt, " +
                "lastContentHash, lastHttpStatus, and changedSinceLastReview. Detects amended statutes, " +
                "updated agency rules, and URLs that have gone offline (HTTP 4xx/5xx). " +
                "Review detected changes at /legislation/changes or /api/v1/legislation/changes.",
                "Weekly Monday 10:30 UTC", "LegislationMonitorScheduler",
                "/api/v1/legislation/refresh", "POST", true, "~2-5 min", "Low"));

        list.add(new PipelineInfo("clinical-trials", "Clinical Trial Harvest",
                "Harvests AI-related clinical trials from ClinicalTrials.gov. Deduplicates by NCT ID. Matches watchlists.",
                "Daily 05:00 UTC", "ClinicalTrialHarvestScheduler",
                "/monitoring/clinical-trials-harvest", "POST", true, "~1 min", "Low"));

        list.add(new PipelineInfo("outreach-sync", "Outreach Sync",
                "Creates NOT_STARTED EMPLOYMENT and SUBSCRIPTION outreach rows for every company in the " +
                "healthcare AI directory that does not yet have a row in the CRM. Idempotent — safe to re-run. " +
                "Results visible at /admin/outreach.",
                "After daily pipeline cascade", "StartupPipelineOrchestrator (cascade step 16)",
                "/admin/pipelines/outreach-sync/run", "POST", true, "~5 sec", "Minimal"));

        list.add(new PipelineInfo("trend-detection", "Trend Detection",
                "Analyzes keyword frequency across 30/90/180-day windows to identify rising, fading, and new trends. LLM scores articles per keyword then calls Perplexity Deep Research for analyst summaries — runs synchronously, expect 15-20 minutes.",
                "Weekly Sunday 08:00 UTC", "TrendDetectionScheduler",
                "/admin/pipelines/trend-detection/run", "POST", true, "~15-20 min", "High (LLM cost)"));

        // ── Minimal ──────────────────────────────────────────────────────────
        list.add(new PipelineInfo("wiki-lint", "Wiki Linting",
                "Checks wiki pages for orphans, broken cross-references, stale content (>30 days), missing provenance.",
                "Daily 08:00 UTC", "WikiLintScheduler",
                "/monitoring/wiki/lint", "POST", false, "~10 sec", "Minimal"));

        list.add(new PipelineInfo("notebooklm-sync", "Download NotebookLM Corpus",
                "Syncs the NotebookLM corpus from EC2 to this local machine via SSH + SCP. " +
                "EC2 runs ResearchHarvestScheduler (06:00 & 12:00 UTC daily), " +
                "continuously writing article .txt files and date-stamped summaries into /opt/aihealthcare/NotebookLMDirectory. " +
                "This pipeline: (1) SSH-tars all EC2 article files and the summaries/ directory into /tmp/notebooklm_full.tar.gz, " +
                "(2) SCPs the tar to this machine's temp dir, " +
                "(3) extracts into C:/workspaces/MiscFiles/NotebookLMDirectory — never overwriting files already present locally, " +
                "(4) removes /tmp artifacts from both sides. " +
                "Run this after the local app has been dark for several days, or before uploading to Google NotebookLM. " +
                "LOCAL-ONLY: returns 503 when triggered from EC2 (PEM key not present there). " +
                "Also available as /goDownloadNotebookLM Claude skill for dev-machine use.",
                "Manual only", "goDownloadNotebookLM (Claude skill)",
                "/admin/pipelines/notebooklm/sync", "POST", true, "~2-3 min (SSH + SCP)", "Low"));

        log.debug("buildPipelineList() | return={} pipelines", list.size());
        return list;
    }

    /**
     * Immutable record describing a data pipeline for the admin UI.
     */
    public record PipelineInfo(
            String id,
            String name,
            String description,
            String schedule,
            String schedulerClass,
            String triggerUrl,
            String httpMethod,
            boolean requiresCsrf,
            String estimatedDuration,
            String performanceImpact
    ) {}
}
