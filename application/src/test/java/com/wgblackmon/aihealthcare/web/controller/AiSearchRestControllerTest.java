package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AiSearchResult;
import com.wgblackmon.aihealthcare.domain.model.AiSearchSynthesis;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.model.UsageRecord;
import com.wgblackmon.aihealthcare.domain.port.inbound.ConductAiSearchUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.UsageTrackingPort;
import com.wgblackmon.aihealthcare.domain.service.TierGatingService;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc slice tests for {@link AiSearchRestController}.
 *
 * <p>Covers the {@code GET /api/v1/search/ai} REST endpoint — successful searches,
 * empty results, missing query parameter, authentication requirements, and tier/
 * credit gating.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-06-02
 * @updated 2026-12-21 — tier/credit gating added to the controller (parity with
 *          the Thymeleaf AiSearchController); success-path tests default to an
 *          admin principal (unmetered, bypasses tier checks) via
 *          {@link #defaultToAdminPrincipal()}, with dedicated new tests for the
 *          FREE-tier 403 and credit-limit 429 cases this fix introduced
 */
@Import(SecurityConfig.class)
@WebMvcTest(AiSearchRestController.class)
class AiSearchRestControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private ConductAiSearchUseCase aiSearchUseCase;

    @MockitoBean
    private TierResolver tierResolver;

    @MockitoBean
    private TierGatingService tierGatingService;

    @MockitoBean
    private UsageTrackingPort usageTrackingPort;

    @BeforeEach
    void defaultToAdminPrincipal() {
        // Admins are unmetered and skip tier/credit checks entirely — the default
        // for tests that are really exercising search behavior, not gating.
        when(tierResolver.isAdmin(any())).thenReturn(true);
    }

    // -------------------------------------------------------------------------
    // Fixtures
    // -------------------------------------------------------------------------

    private NewsArticle sampleArticle(String id, String title) {
        return new NewsArticle(
                id, title, URI.create("https://example.com/" + id),
                "Body text for " + title, "AI Healthcare", "Dr. Smith",
                1L, "PubMed", "ACADEMIC", 0.9, Instant.parse("2026-05-15T10:00:00Z"));
    }

    // -------------------------------------------------------------------------
    // Successful search (admin principal — unmetered)
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void aiSearch_withQuery_returns200WithSyntheses() throws Exception {
        NewsArticle a1 = sampleArticle("a1", "AI Diagnostics");
        AiSearchSynthesis claude = new AiSearchSynthesis(
                "Claude", "Claude summary", List.of("Finding 1", "Finding 2"), Instant.now());
        AiSearchSynthesis gpt = new AiSearchSynthesis(
                "GPT", "GPT summary", List.of("Finding 3"), Instant.now());
        AiSearchSynthesis perplexity = new AiSearchSynthesis(
                "Perplexity", "Perplexity summary", List.of("Finding 4", "Finding 5"), Instant.now());
        AiSearchResult result = new AiSearchResult(
                "search-1", "AI diagnostics", List.of(a1), List.of(claude, gpt, perplexity), List.of(), Instant.now());

        when(aiSearchUseCase.search(eq("AI diagnostics"), eq(10), isNull())).thenReturn(result);

        mockMvc.perform(get("/api/v1/search/ai").param("q", "AI diagnostics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.searchId", is("search-1")))
                .andExpect(jsonPath("$.query", is("AI diagnostics")))
                .andExpect(jsonPath("$.articleCount", is(1)))
                .andExpect(jsonPath("$.syntheses", hasSize(3)))
                .andExpect(jsonPath("$.syntheses[0].modelName", is("Claude")))
                .andExpect(jsonPath("$.syntheses[0].summary", is("Claude summary")))
                .andExpect(jsonPath("$.syntheses[0].keyFindings", hasSize(2)))
                .andExpect(jsonPath("$.syntheses[1].modelName", is("GPT")))
                .andExpect(jsonPath("$.syntheses[2].modelName", is("Perplexity")))
                .andExpect(jsonPath("$.syntheses[2].keyFindings", hasSize(2)));
    }

    @Test
    @WithMockUser
    void aiSearch_partialNoMatch_returnsNoMatchModelsInResponse() throws Exception {
        NewsArticle a1 = sampleArticle("a1", "Unrelated hospital merger news");
        AiSearchSynthesis claude = new AiSearchSynthesis(
                "Claude", "Claude summary", List.of("Finding 1"), Instant.now());
        AiSearchResult result = new AiSearchResult(
                "search-3", "Grelin Health business model", List.of(a1), List.of(claude),
                List.of("GPT", "Perplexity"), Instant.now());

        when(aiSearchUseCase.search(eq("Grelin Health business model"), eq(10), isNull())).thenReturn(result);

        mockMvc.perform(get("/api/v1/search/ai").param("q", "Grelin Health business model"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.syntheses", hasSize(1)))
                .andExpect(jsonPath("$.noMatchModels", hasSize(2)))
                .andExpect(jsonPath("$.noMatchModels[0]", is("GPT")))
                .andExpect(jsonPath("$.noMatchModels[1]", is("Perplexity")));
    }

    // -------------------------------------------------------------------------
    // Empty results
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void aiSearch_noArticlesFound_returns200WithEmptySyntheses() throws Exception {
        AiSearchResult empty = new AiSearchResult(
                "search-2", "obscure", List.of(), List.of(), List.of(), Instant.now());
        when(aiSearchUseCase.search(eq("obscure"), eq(10), isNull())).thenReturn(empty);

        mockMvc.perform(get("/api/v1/search/ai").param("q", "obscure"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.articleCount", is(0)))
                .andExpect(jsonPath("$.syntheses", hasSize(0)));
    }

    // -------------------------------------------------------------------------
    // Missing query — 400
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void aiSearch_missingQuery_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/search/ai"))
                .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------------
    // Unauthenticated — API requires auth
    // -------------------------------------------------------------------------

    @Test
    void aiSearch_noAuth_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/api/v1/search/ai").param("q", "test"))
                .andExpect(status().is3xxRedirection());
    }

    // -------------------------------------------------------------------------
    // Tier/credit gating (2026-12-21 fix regression coverage)
    // -------------------------------------------------------------------------

    @Test
    @WithMockUser
    void aiSearch_freeTier_returns403AndNeverCallsSearch() throws Exception {
        when(tierResolver.isAdmin(any())).thenReturn(false);
        when(tierResolver.resolveTier(any(java.security.Principal.class))).thenReturn(SubscriptionTier.FREE);

        mockMvc.perform(get("/api/v1/search/ai").param("q", "test"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", is("FORBIDDEN")));

        org.mockito.Mockito.verifyNoInteractions(aiSearchUseCase);
    }

    @Test
    @WithMockUser
    void aiSearch_subscriberOverCreditLimit_returns429() throws Exception {
        when(tierResolver.isAdmin(any())).thenReturn(false);
        when(tierResolver.resolveTier(any(java.security.Principal.class))).thenReturn(SubscriptionTier.SUBSCRIBER);
        UsageRecord usage = new UsageRecord("user", "2026-12", 100, 100);
        when(usageTrackingPort.getOrCreateUsage(any(), any())).thenReturn(usage);
        when(tierGatingService.canQueryWithCost(eq(usage), org.mockito.ArgumentMatchers.anyInt())).thenReturn(false);

        mockMvc.perform(get("/api/v1/search/ai").param("q", "test"))
                .andExpect(status().is(429))
                .andExpect(jsonPath("$.code", is("LIMIT_REACHED")));

        org.mockito.Mockito.verifyNoInteractions(aiSearchUseCase);
    }

    @Test
    @WithMockUser
    void aiSearch_subscriberUnderCreditLimit_succeedsAndIncrementsUsage() throws Exception {
        when(tierResolver.isAdmin(any())).thenReturn(false);
        when(tierResolver.resolveTier(any(java.security.Principal.class))).thenReturn(SubscriptionTier.SUBSCRIBER);
        UsageRecord usage = new UsageRecord("user", "2026-12", 0, 100);
        when(usageTrackingPort.getOrCreateUsage(any(), any())).thenReturn(usage);
        when(tierGatingService.canQueryWithCost(eq(usage), org.mockito.ArgumentMatchers.anyInt())).thenReturn(true);

        AiSearchResult result = new AiSearchResult(
                "search-4", "test", List.of(), List.of(), List.of(), Instant.now());
        when(aiSearchUseCase.search(eq("test"), eq(10), isNull())).thenReturn(result);

        mockMvc.perform(get("/api/v1/search/ai").param("q", "test"))
                .andExpect(status().isOk());

        org.mockito.Mockito.verify(usageTrackingPort)
                .incrementByCredits(any(), any(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    @WithMockUser
    void aiSearch_subscriberTier_topKCappedAt20() throws Exception {
        when(tierResolver.isAdmin(any())).thenReturn(false);
        when(tierResolver.resolveTier(any(java.security.Principal.class))).thenReturn(SubscriptionTier.SUBSCRIBER);
        UsageRecord usage = new UsageRecord("user", "2026-12", 0, 100);
        when(usageTrackingPort.getOrCreateUsage(any(), any())).thenReturn(usage);
        when(tierGatingService.canQueryWithCost(eq(usage), org.mockito.ArgumentMatchers.anyInt())).thenReturn(true);

        AiSearchResult result = new AiSearchResult(
                "search-5", "test", List.of(), List.of(), List.of(), Instant.now());
        when(aiSearchUseCase.search(eq("test"), eq(20), isNull())).thenReturn(result);

        mockMvc.perform(get("/api/v1/search/ai").param("q", "test").param("topK", "50"))
                .andExpect(status().isOk());

        org.mockito.Mockito.verify(aiSearchUseCase).search("test", 20, null);
    }
}
