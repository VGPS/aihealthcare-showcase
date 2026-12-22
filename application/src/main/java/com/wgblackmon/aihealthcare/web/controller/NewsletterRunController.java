package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.NewsletterRun;
import com.wgblackmon.aihealthcare.domain.port.outbound.NewsletterRunPort;
import com.wgblackmon.aihealthcare.web.dto.ErrorResponse;
import com.wgblackmon.aihealthcare.web.dto.RunDetailResponse;
import com.wgblackmon.aihealthcare.web.dto.RunSummaryResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

/**
 * REST controller exposing the newsletter run archive endpoints.
 *
 * <p>Two endpoints serve the subscriber archive use case:
 * <ol>
 *   <li>{@code GET /api/v1/runs} — returns a compact summary list of all
 *       historical runs (no HTML content) suitable for an archive index page.</li>
 *   <li>{@code GET /api/v1/runs/{runId}} — returns the full run detail
 *       including {@code htmlContent} (for a styled {@code <div>} rendering)
 *       and {@code plainTextContent} (for a {@code <textarea>}).</li>
 * </ol>
 *
 * <p>Domain exceptions (e.g. {@code RunNotFoundException}) are mapped to HTTP
 * status codes by {@link GlobalExceptionHandler} — this controller contains no
 * try/catch blocks.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-04-11
 * @updated 2026-12-21 — gate full run content behind tier access (403 for
 *          FREE/FREE_PENDING); this endpoint previously served the full
 *          paid-SUBSCRIBER newsletter to any authenticated caller
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
public class NewsletterRunController {

    private final NewsletterRunPort newsletterRunPort;
    private final TierResolver tierResolver;

    public NewsletterRunController(NewsletterRunPort newsletterRunPort, TierResolver tierResolver) {
        log.debug("NewsletterRunController() | newsletterRunPort={}",
                  newsletterRunPort.getClass().getSimpleName());
        this.newsletterRunPort = newsletterRunPort;
        this.tierResolver = tierResolver;
    }

    /**
     * Returns a summary list of all persisted newsletter runs.
     *
     * @return 200 OK with list of {@link RunSummaryResponse} (no HTML content)
     */
    @GetMapping("/runs")
    public ResponseEntity<List<RunSummaryResponse>> listRuns() {
        log.debug("listRuns() |");

        List<NewsletterRun> runs = newsletterRunPort.findAll();
        List<RunSummaryResponse> summaries = new ArrayList<>();

        for (NewsletterRun run : runs) {
            summaries.add(new RunSummaryResponse(
                    run.runId(),
                    run.title(),
                    run.weekOf(),
                    run.status().name(),
                    run.generatedAt()
            ));
        }

        log.debug("listRuns() | return={} runs", summaries.size());
        return ResponseEntity.ok(summaries);
    }

    /**
     * Returns the full detail of a single newsletter run including both rendered
     * content formats.
     *
     * <p>Full {@code htmlContent}/{@code plainTextContent} requires a full-access tier
     * (SUBSCRIBER, DEMO, ENTERPRISE, or ADMIN — see {@link TierResolver#hasFullAccess}).
     * FREE-tier and unauthenticated-via-API-key callers get 403 instead of the full
     * newsletter body (fixed 2026-12-21: this endpoint previously had no tier check at
     * all, serving the full paid-SUBSCRIBER newsletter to any authenticated caller).
     *
     * @param runId     path variable identifying the run
     * @param principal the authenticated caller, used to resolve tier access
     * @return 200 OK with {@link RunDetailResponse}, 403 if the caller's tier lacks
     *         full access, or 404 via {@link GlobalExceptionHandler} if not found
     */
    @GetMapping("/runs/{runId}")
    public ResponseEntity<?> getNewsletterRun(@PathVariable String runId, Principal principal) {
        log.debug("getNewsletterRun() | runId={}, principal={}",
                  runId, principal != null ? principal.getName() : "null");

        if (!tierResolver.hasFullAccess(principal)) {
            log.warn("getNewsletterRun() | tier lacks full access, denying: runId={}, principal={}",
                      runId, principal != null ? principal.getName() : "null");
            ErrorResponse body = new ErrorResponse("FORBIDDEN",
                    "Full newsletter content requires a SUBSCRIBER, DEMO, or ENTERPRISE tier.");
            log.debug("getNewsletterRun() | return=403");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
        }

        NewsletterRun run = newsletterRunPort.findByRunId(runId);

        RunDetailResponse response = new RunDetailResponse(
                run.runId(),
                run.title(),
                run.weekOf(),
                run.htmlContent(),
                run.plainTextContent(),
                run.status().name(),
                run.generatedAt()
        );

        log.debug("getNewsletterRun() | return={}", response.runId());
        return ResponseEntity.ok(response);
    }
}
