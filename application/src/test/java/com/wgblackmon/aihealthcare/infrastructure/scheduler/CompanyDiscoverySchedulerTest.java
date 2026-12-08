package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.service.PerplexityCompanyDiscoveryService;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CompanyDiscoveryScheduler}.
 *
 * <p>Verifies that the scheduler delegates to the Perplexity-powered discovery
 * service and survives exceptions without killing the scheduler thread.
 *
 * @author  Bill Blackmon
 * @version 2.0
 * @since   2026-07-19
 * @updated 2026-08-02
 */
class CompanyDiscoverySchedulerTest {

    @Test
    void runWeeklyCompanyDiscovery_callsDiscoveryService() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        when(discoveryService.runDiscoveryCycle()).thenReturn(5);

        CompanyDiscoveryScheduler scheduler = new CompanyDiscoveryScheduler(discoveryService, 25, 30, 180);
        scheduler.runWeeklyCompanyDiscovery();

        verify(discoveryService).runDiscoveryCycle();
    }

    @Test
    void runWeeklyCompanyDiscovery_swallowsExceptions() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        doThrow(new RuntimeException("API error")).when(discoveryService).runDiscoveryCycle();

        CompanyDiscoveryScheduler scheduler = new CompanyDiscoveryScheduler(discoveryService, 25, 30, 180);
        // Should not throw — scheduler must survive
        scheduler.runWeeklyCompanyDiscovery();

        verify(discoveryService).runDiscoveryCycle();
    }

    @Test
    void runWeeklyCompanyDiscovery_revalidatesEvenWhenDiscoveryFails() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        doThrow(new RuntimeException("API error")).when(discoveryService).runDiscoveryCycle();
        when(discoveryService.revalidateStale(25, 30)).thenReturn(4);

        new CompanyDiscoveryScheduler(discoveryService, 25, 30, 180).runWeeklyCompanyDiscovery();

        verify(discoveryService).revalidateStale(25, 30);
    }

    @Test
    void runWeeklyCompanyDiscovery_swallowsRevalidationExceptions() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        doThrow(new RuntimeException("boom")).when(discoveryService).revalidateStale(25, 30);

        new CompanyDiscoveryScheduler(discoveryService, 25, 30, 180).runWeeklyCompanyDiscovery();

        verify(discoveryService).revalidateStale(25, 30);
    }

    @Test
    void runWeeklyCompanyDiscovery_alsoRechecksValidatedCompanies_andSurvivesItsFailure() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        doThrow(new RuntimeException("boom")).when(discoveryService).revalidateValidated(25, 180);

        new CompanyDiscoveryScheduler(discoveryService, 25, 30, 180).runWeeklyCompanyDiscovery();

        verify(discoveryService).revalidateValidated(25, 180);
    }

    @Test
    void runWeeklyCompanyDiscovery_zeroResults_completesNormally() {
        PerplexityCompanyDiscoveryService discoveryService =
                mock(PerplexityCompanyDiscoveryService.class);
        when(discoveryService.runDiscoveryCycle()).thenReturn(0);

        CompanyDiscoveryScheduler scheduler = new CompanyDiscoveryScheduler(discoveryService, 25, 30, 180);
        scheduler.runWeeklyCompanyDiscovery();

        verify(discoveryService).runDiscoveryCycle();
    }

    @Test
    void runWeeklyCompanyDiscovery_anyStepFailing_reportsOneFailureWithTheFirstError() {
        PerplexityCompanyDiscoveryService discoveryService = mock(PerplexityCompanyDiscoveryService.class);
        PipelineHealthService health = org.mockito.Mockito.mock(PipelineHealthService.class);
        RuntimeException first = new RuntimeException("discovery down");
        doThrow(first).when(discoveryService).runDiscoveryCycle();
        doThrow(new RuntimeException("revalidation down")).when(discoveryService).revalidateValidated(25, 180);

        new CompanyDiscoveryScheduler(discoveryService, 25, 30, 180, health).runWeeklyCompanyDiscovery();

        org.mockito.Mockito.verify(health).recordFailure(org.mockito.ArgumentMatchers.eq("company-discovery"), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.startsWith("2 of 3 steps"), org.mockito.ArgumentMatchers.same(first));
        org.mockito.Mockito.verify(health, org.mockito.Mockito.never()).recordSuccess(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.any());
    }
}
