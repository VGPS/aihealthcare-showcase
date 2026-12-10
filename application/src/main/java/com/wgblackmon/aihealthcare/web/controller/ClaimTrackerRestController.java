package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.inbound.TrackFrontierClaimsUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * REST controller for the Frontier AI Claim Tracker, exposing JSON endpoints
 * for claim retrieval and pipeline triggering at {@code /api/v1/claims}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-10-05
 * @updated 2026-12-10
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/claims")
public class ClaimTrackerRestController {

    private final TrackFrontierClaimsUseCase claimsUseCase;
    private final ArticleIngestionPort ingestionPort;

    public ClaimTrackerRestController(TrackFrontierClaimsUseCase claimsUseCase,
                                       ArticleIngestionPort ingestionPort) {
        log.debug("ClaimTrackerRestController() | claimsUseCase={}", claimsUseCase.getClass().getSimpleName());
        this.claimsUseCase = claimsUseCase;
        this.ingestionPort = ingestionPort;
    }

    /**
     * Returns all claims with optional filters.
     *
     * @param company optional company name filter
     * @param verdict optional verdict filter (must match {@link ClaimVerdict#name()})
     * @param type    optional claim type filter (must match {@link ClaimType#name()})
     */
    @GetMapping
    public ResponseEntity<List<FrontierClaim>> getAll(
            @RequestParam(required = false) String company,
            @RequestParam(required = false) String verdict,
            @RequestParam(required = false) String type) {
        log.debug("getAll() | company={}, verdict={}, type={}", company, verdict, type);

        List<FrontierClaim> result;
        if (company != null && !company.isBlank()) {
            result = claimsUseCase.getByCompany(company);
        } else if (verdict != null && !verdict.isBlank()) {
            result = claimsUseCase.getByVerdict(ClaimVerdict.valueOf(verdict));
        } else if (type != null && !type.isBlank()) {
            result = claimsUseCase.getByType(ClaimType.valueOf(type));
        } else {
            result = claimsUseCase.getAll();
        }

        log.debug("getAll() | return={} claims", result.size());
        return ResponseEntity.ok(result);
    }

    /**
     * Returns a single claim by its identifier.
     */
    @GetMapping("/{claimId}")
    public ResponseEntity<FrontierClaim> getById(@PathVariable String claimId) {
        log.debug("getById() | claimId={}", claimId);
        return claimsUseCase.getById(claimId)
                .map(c -> {
                    log.debug("getById() | return=present");
                    return ResponseEntity.ok(c);
                })
                .orElseGet(() -> {
                    log.debug("getById() | return=notFound");
                    return ResponseEntity.notFound().build();
                });
    }

    /**
     * Triggers claim detection against recent articles (ADMIN). Defaults to the
     * standing 24-hour window used by the daily cascade; pass a larger {@code days}
     * value for a one-time historical backfill (e.g. covering a company's article
     * history that predates this pipeline's launch). Safe to re-run over an
     * overlapping or repeated window — {@code detectClaims()} dedupes by
     * company + normalized claim text before persisting, so already-seen claims
     * are never re-saved.
     *
     * @param days       lookback window in days; defaults to 1 (the standing daily scan)
     * @param titleMatch optional comma-separated list of case-insensitive substrings;
     *                   when present, only articles whose title contains at least one
     *                   match are classified. Scopes a wide {@code days} backfill to a
     *                   specific set of companies instead of re-classifying the entire
     *                   article corpus for that window.
     */
    @PostMapping("/detect")
    public ResponseEntity<List<FrontierClaim>> detect(
            @RequestParam(required = false, defaultValue = "1") int days,
            @RequestParam(required = false) String titleMatch) {
        log.debug("detect() | days={}, titleMatch={}", days, titleMatch);
        List<NewsArticle> articles = ingestionPort.fetchRecentArticles(days);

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

        List<FrontierClaim> result = claimsUseCase.detectClaims(articles);
        log.debug("detect() | return={} new claims (scanned {} articles)", result.size(), articles.size());
        return ResponseEntity.ok(result);
    }
}
