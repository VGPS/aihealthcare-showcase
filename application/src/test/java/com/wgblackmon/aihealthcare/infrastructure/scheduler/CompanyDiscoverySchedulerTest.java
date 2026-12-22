package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.MaudeAiDeviceClearancePort;
import com.wgblackmon.aihealthcare.domain.service.PerplexityCompanyDiscoveryService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CompanyDiscoveryScheduler}.
 *
 * <p>Verifies that the scheduler delegates to the Perplexity-powered discovery
 * service and survives exceptions without killing the scheduler thread.
 * {@link MaudeAiDeviceClearancePort} and {@link ArticleIngestionPort} are left
 * unstubbed (returning {@code null}) in tests that don't care about those two
 * new steps — the scheduler null-guards both.
 *
 * @author  Bill Blackmon
 * @version 3.0
 * @since   2026-07-19
 * @updated 2026-12-22 — updated for the new 7-arg constructor (added
 *          MaudeAiDeviceClearancePort/ArticleIngestionPort); added coverage for
 *          the FDA-manufacturer and Crunchbase-article discovery steps
 */
class CompanyDiscoverySchedulerTest {

    private static CompanyDiscoveryScheduler scheduler(PerplexityCompanyDiscoveryService discoveryService,
                                                         MaudeAiDeviceClearancePort maudePort,
                                                         ArticleIngestionPort articlePort,
                                                         PipelineHealthService health) {
        return new CompanyDiscoveryScheduler(discoveryService, maudePort, articlePort, 25, 30, 180, health);
    }

    @Test
    void runWeeklyCompanyDiscovery_callsDiscoveryService() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        when(discoveryService.runDiscoveryCycle()).thenReturn(5);

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class),
                mock(ArticleIngestionPort.class), null).runWeeklyCompanyDiscovery();

        verify(discoveryService).runDiscoveryCycle();
    }

    @Test
    void runWeeklyCompanyDiscovery_swallowsExceptions() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        doThrow(new RuntimeException("API error")).when(discoveryService).runDiscoveryCycle();

        // Should not throw — scheduler must survive
        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class),
                mock(ArticleIngestionPort.class), null).runWeeklyCompanyDiscovery();

        verify(discoveryService).runDiscoveryCycle();
    }

    @Test
    void runWeeklyCompanyDiscovery_revalidatesEvenWhenDiscoveryFails() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        doThrow(new RuntimeException("API error")).when(discoveryService).runDiscoveryCycle();
        when(discoveryService.revalidateStale(25, 30)).thenReturn(4);

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class),
                mock(ArticleIngestionPort.class), null).runWeeklyCompanyDiscovery();

        verify(discoveryService).revalidateStale(25, 30);
    }

    @Test
    void runWeeklyCompanyDiscovery_swallowsRevalidationExceptions() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        doThrow(new RuntimeException("boom")).when(discoveryService).revalidateStale(25, 30);

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class),
                mock(ArticleIngestionPort.class), null).runWeeklyCompanyDiscovery();

        verify(discoveryService).revalidateStale(25, 30);
    }

    @Test
    void runWeeklyCompanyDiscovery_alsoRechecksValidatedCompanies_andSurvivesItsFailure() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        doThrow(new RuntimeException("boom")).when(discoveryService).revalidateValidated(25, 180);

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class),
                mock(ArticleIngestionPort.class), null).runWeeklyCompanyDiscovery();

        verify(discoveryService).revalidateValidated(25, 180);
    }

    @Test
    void runWeeklyCompanyDiscovery_zeroResults_completesNormally() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        when(discoveryService.runDiscoveryCycle()).thenReturn(0);

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class),
                mock(ArticleIngestionPort.class), null).runWeeklyCompanyDiscovery();

        verify(discoveryService).runDiscoveryCycle();
    }

    @Test
    void runWeeklyCompanyDiscovery_anyStepFailing_reportsOneFailureWithTheFirstError() {
        PerplexityCompanyDiscoveryService discoveryService = mock(PerplexityCompanyDiscoveryService.class);
        PipelineHealthService health = mock(PipelineHealthService.class);
        RuntimeException first = new RuntimeException("discovery down");
        doThrow(first).when(discoveryService).runDiscoveryCycle();
        doThrow(new RuntimeException("revalidation down")).when(discoveryService).revalidateValidated(25, 180);

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class),
                mock(ArticleIngestionPort.class), health).runWeeklyCompanyDiscovery();

        verify(health).recordFailure(org.mockito.ArgumentMatchers.eq("company-discovery"), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.startsWith("2 of 5 steps"), org.mockito.ArgumentMatchers.same(first));
        verify(health, org.mockito.Mockito.never()).recordSuccess(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.any());
    }

    // -------------------------------------------------------------------------
    // FDA-manufacturer discovery step
    // -------------------------------------------------------------------------

    @Test
    void runWeeklyCompanyDiscovery_feedsMaudeCompanyNamesToDiscoveryService() {
        PerplexityCompanyDiscoveryService discoveryService = mock(PerplexityCompanyDiscoveryService.class);
        MaudeAiDeviceClearancePort maudePort = mock(MaudeAiDeviceClearancePort.class);
        when(maudePort.allCompanyNames()).thenReturn(Set.of("Acme Medical", "Cardiosense"));

        scheduler(discoveryService, maudePort, mock(ArticleIngestionPort.class), null)
                .runWeeklyCompanyDiscovery();

        verify(discoveryService).runDiscoveryCycleForNames(anyList());
    }

    @Test
    void runWeeklyCompanyDiscovery_emptyMaudeNames_skipsFdaStep() {
        PerplexityCompanyDiscoveryService discoveryService = mock(PerplexityCompanyDiscoveryService.class);
        MaudeAiDeviceClearancePort maudePort = mock(MaudeAiDeviceClearancePort.class);
        when(maudePort.allCompanyNames()).thenReturn(Set.of());

        scheduler(discoveryService, maudePort, mock(ArticleIngestionPort.class), null)
                .runWeeklyCompanyDiscovery();

        verify(discoveryService, org.mockito.Mockito.never()).runDiscoveryCycleForNames(anyList());
    }

    @Test
    void runWeeklyCompanyDiscovery_nullMaudeNames_doesNotThrow() {
        PerplexityCompanyDiscoveryService discoveryService = mock(PerplexityCompanyDiscoveryService.class);
        MaudeAiDeviceClearancePort maudePort = mock(MaudeAiDeviceClearancePort.class);
        when(maudePort.allCompanyNames()).thenReturn(null);

        scheduler(discoveryService, maudePort, mock(ArticleIngestionPort.class), null)
                .runWeeklyCompanyDiscovery();

        verify(discoveryService, org.mockito.Mockito.never()).runDiscoveryCycleForNames(anyList());
    }

    // -------------------------------------------------------------------------
    // Crunchbase-article discovery step
    // -------------------------------------------------------------------------

    @Test
    void runWeeklyCompanyDiscovery_feedsVcFundingTierHeadlinesToDiscoveryService() {
        PerplexityCompanyDiscoveryService discoveryService = mock(PerplexityCompanyDiscoveryService.class);
        ArticleIngestionPort articlePort = mock(ArticleIngestionPort.class);
        NewsArticle vcArticle = new NewsArticle(
                "art-1", "Acme Health raises $20M Series A", java.net.URI.create("https://news.crunchbase.com/x"),
                "Acme Health body text.", "AI Healthcare VC Funding", "author", 1L,
                "Crunchbase News", "VC_FUNDING", 0.6, Instant.now());
        NewsArticle otherArticle = new NewsArticle(
                "art-2", "Unrelated article", java.net.URI.create("https://example.com/y"),
                "body", "General AI Healthcare News", "author", 1L,
                "STAT News", "INDUSTRY", 0.85, Instant.now());
        when(articlePort.fetchRecentArticles(7)).thenReturn(List.of(vcArticle, otherArticle));

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class), articlePort, null)
                .runWeeklyCompanyDiscovery();

        verify(discoveryService).runDiscoveryCycleFromArticleText(List.of("Acme Health raises $20M Series A"));
    }

    @Test
    void runWeeklyCompanyDiscovery_noVcFundingArticles_skipsCrunchbaseStep() {
        PerplexityCompanyDiscoveryService discoveryService = mock(PerplexityCompanyDiscoveryService.class);
        ArticleIngestionPort articlePort = mock(ArticleIngestionPort.class);
        NewsArticle otherArticle = new NewsArticle(
                "art-2", "Unrelated article", java.net.URI.create("https://example.com/y"),
                "body", "General AI Healthcare News", "author", 1L,
                "STAT News", "INDUSTRY", 0.85, Instant.now());
        when(articlePort.fetchRecentArticles(7)).thenReturn(List.of(otherArticle));

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class), articlePort, null)
                .runWeeklyCompanyDiscovery();

        verify(discoveryService, org.mockito.Mockito.never()).runDiscoveryCycleFromArticleText(anyList());
    }

    @Test
    void runWeeklyCompanyDiscovery_nullRecentArticles_doesNotThrow() {
        PerplexityCompanyDiscoveryService discoveryService = mock(PerplexityCompanyDiscoveryService.class);
        ArticleIngestionPort articlePort = mock(ArticleIngestionPort.class);
        when(articlePort.fetchRecentArticles(7)).thenReturn(null);

        scheduler(discoveryService, mock(MaudeAiDeviceClearancePort.class), articlePort, null)
                .runWeeklyCompanyDiscovery();

        verify(discoveryService, org.mockito.Mockito.never()).runDiscoveryCycleFromArticleText(anyList());
    }
}
