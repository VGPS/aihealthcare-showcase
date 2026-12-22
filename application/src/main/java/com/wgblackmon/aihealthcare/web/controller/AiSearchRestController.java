package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AiSearchResult;
import com.wgblackmon.aihealthcare.domain.model.AiSearchSynthesis;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.model.UsageRecord;
import com.wgblackmon.aihealthcare.domain.port.inbound.ConductAiSearchUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.UsageTrackingPort;
import com.wgblackmon.aihealthcare.domain.service.LogSanitizer;
import com.wgblackmon.aihealthcare.domain.service.TierGatingService;
import com.wgblackmon.aihealthcare.web.dto.AiSearchResponse;
import com.wgblackmon.aihealthcare.web.dto.AiSearchSynthesisDto;
import com.wgblackmon.aihealthcare.web.dto.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * REST controller exposing the AI-enhanced search endpoint.
 *
 * <p>Provides {@code GET /api/v1/search/ai} which retrieves articles via
 * vector similarity and synthesizes them through multiple LLM models,
 * returning a JSON response with side-by-side model comparisons.
 *
 * <p>Applies the same tier gating and credit-weighted usage metering as the
 * Thymeleaf {@link AiSearchController} (fixed 2026-12-21: this REST endpoint
 * previously had no gating at all — FREE-tier accounts could loop it for
 * unlimited real LLM calls at zero cost, bypassing the paid-tier credit system
 * entirely).
 *
 * @author  Bill Blackmon
 * @version 1.3
 * @since   2026-06-02
 * @updated 2026-12-21 — tier/credit gating added (parity with AiSearchController)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search")
public class AiSearchRestController {

    private static final int DEFAULT_TOP_K        = 10;
    private static final int MAX_TOP_K            = 50;
    private static final int MAX_TOP_K_SUBSCRIBER = 20;

    private final ConductAiSearchUseCase aiSearchUseCase;
    private final TierResolver           tierResolver;
    private final TierGatingService      tierGatingService;
    private final UsageTrackingPort      usageTrackingPort;

    public AiSearchRestController(ConductAiSearchUseCase aiSearchUseCase,
                                   TierResolver tierResolver,
                                   TierGatingService tierGatingService,
                                   UsageTrackingPort usageTrackingPort) {
        log.debug("AiSearchRestController() | aiSearchUseCase={}", aiSearchUseCase.getClass().getSimpleName());
        this.aiSearchUseCase   = aiSearchUseCase;
        this.tierResolver      = tierResolver;
        this.tierGatingService = tierGatingService;
        this.usageTrackingPort = usageTrackingPort;
    }

    /**
     * Executes an AI-enhanced search and returns multi-model syntheses.
     *
     * <p>FREE/FREE_PENDING tier callers are rejected with 403. Other tiers are
     * charged credits against their monthly usage quota (same cost schedule as
     * the Thymeleaf page: Deep Research = 10, Claude/GPT/Gemini = 3, standard
     * Perplexity = 1) and rejected with 429 if the charge would exceed their
     * remaining quota. Admins are unmetered. {@code topK} is capped at 20 for
     * non-ENTERPRISE/non-admin tiers, 50 otherwise.
     *
     * @param q         the natural-language search query (required)
     * @param topK      maximum number of articles to retrieve (default 10, tier-capped)
     * @param principal the authenticated caller, used for tier/usage gating
     * @return 200 OK with {@link AiSearchResponse}; 400 if query is missing;
     *         403 if the caller's tier has no search access; 429 if the monthly
     *         credit quota would be exceeded
     */
    @GetMapping("/ai")
    public ResponseEntity<?> aiSearch(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer topK,
            @RequestParam(required = false) List<String> models,
            Principal principal) {
        log.debug("aiSearch() | q={}, topK={}, models={}, principal={}",
                  q, topK, models, principal != null ? principal.getName() : "null");

        if (q == null || q.isBlank()) {
            log.warn("aiSearch() | missing or blank query parameter");
            return ResponseEntity.badRequest().build();
        }

        boolean admin = tierResolver.isAdmin(principal);
        SubscriptionTier tier = admin ? null : tierResolver.resolveTier(principal);

        if (!admin) {
            if (tier == SubscriptionTier.FREE || tier == SubscriptionTier.FREE_PENDING) {
                log.warn("aiSearch() | tier lacks AI search access: tier={}", tier);
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                        new ErrorResponse("FORBIDDEN", "AI search requires a SUBSCRIBER, DEMO, or ENTERPRISE tier."));
            }

            int creditCost = calculateCreditCost(models);
            String email = principal.getName();
            String currentMonth = YearMonth.now().toString();
            UsageRecord usage = usageTrackingPort.getOrCreateUsage(email, currentMonth);

            if (!tierGatingService.canQueryWithCost(usage, creditCost)) {
                log.warn("aiSearch() | Credit limit reached: email={}, used={}, limit={}, cost={}",
                         LogSanitizer.maskEmail(email), usage.queryCount(), usage.queryLimit(), creditCost);
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(
                        new ErrorResponse("LIMIT_REACHED", "Monthly AI search credit limit reached."));
            }
        }

        int resolvedTopK = resolveTopKForTier(topK, tier, admin);
        int creditCost = calculateCreditCost(models);
        AiSearchResult result = aiSearchUseCase.search(q.trim(), resolvedTopK, models);

        if (!admin) {
            String email = principal.getName();
            String currentMonth = YearMonth.now().toString();
            usageTrackingPort.incrementByCredits(email, currentMonth, creditCost);
        }

        List<AiSearchSynthesisDto> synthesisDtos = new ArrayList<>();
        for (AiSearchSynthesis synthesis : result.syntheses()) {
            synthesisDtos.add(new AiSearchSynthesisDto(
                    synthesis.modelName(),
                    synthesis.summary(),
                    synthesis.keyFindings()));
        }

        AiSearchResponse response = new AiSearchResponse(
                result.searchId(),
                result.query(),
                result.articles().size(),
                synthesisDtos,
                result.noMatchModelNames(),
                result.searchedAt());

        log.debug("aiSearch() | return=AiSearchResponse[articles={}, syntheses={}]",
                  response.articleCount(), response.syntheses().size());
        return ResponseEntity.ok(response);
    }

    /**
     * Resolves the topK parameter with tier-based caps, mirroring
     * {@code AiSearchController.resolveTopKForTier}. ENTERPRISE and admin
     * users get up to 50; all other authenticated tiers are capped at 20.
     */
    private int resolveTopKForTier(Integer topK, SubscriptionTier tier, boolean admin) {
        log.debug("resolveTopKForTier() | topK={}, tier={}, admin={}", topK, tier, admin);
        int cap = (admin || tier == SubscriptionTier.ENTERPRISE) ? MAX_TOP_K : MAX_TOP_K_SUBSCRIBER;
        int resolved = (topK == null || topK < 1) ? DEFAULT_TOP_K : topK;
        int result = Math.min(resolved, cap);
        log.debug("resolveTopKForTier() | return={}", result);
        return result;
    }

    /**
     * Calculates the total credit cost for one search, mirroring
     * {@code AiSearchController.calculateCreditCost}.
     */
    private int calculateCreditCost(List<String> selectedModels) {
        log.debug("calculateCreditCost() | selectedModels={}", selectedModels);
        if (selectedModels == null || selectedModels.isEmpty()) {
            log.debug("calculateCreditCost() | return=3 (default)");
            return 3;
        }
        int total = 0;
        for (String name : selectedModels) {
            total += creditCostFor(name);
        }
        int result = Math.max(1, total);
        log.debug("calculateCreditCost() | return={}", result);
        return result;
    }

    private static int creditCostFor(String modelName) {
        if (modelName == null) return 1;
        String lower = modelName.toLowerCase();
        if (lower.contains("deep")) return 10;
        if (lower.contains("claude") || lower.contains("gpt") || lower.contains("gemini")) return 3;
        return 1;
    }
}
