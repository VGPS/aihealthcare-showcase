package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.port.outbound.CompanyResearchPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PerplexityCitationPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link PerplexityCompanyDiscoveryService}.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-08-02
 * @updated 2026-12-22 — added coverage for runDiscoveryCycleForNames() and
 *          runDiscoveryCycleFromArticleText(), both backed by the newly
 *          extracted persistNewCandidates() shared loop
 */
class PerplexityCompanyDiscoveryServiceTest {

    private CompanyResearchPort researchPort;
    private HealthcareAiCompanyPort companyPort;
    private PerplexityCitationPort citationPort;
    private PerplexityCompanyDiscoveryService service;

    @BeforeEach
    void setUp() {
        researchPort = mock(CompanyResearchPort.class);
        companyPort = mock(HealthcareAiCompanyPort.class);
        citationPort = mock(PerplexityCitationPort.class);
        service = new PerplexityCompanyDiscoveryService(researchPort, companyPort, citationPort, new com.wgblackmon.aihealthcare.domain.service.HealthcareAiCompanyClassifier(), 30);
    }

    @Test
    void runDiscoveryCycle_apiNotAvailable_returnsZero() {
        when(researchPort.isAvailable()).thenReturn(false);

        int result = service.runDiscoveryCycle();

        assertThat(result).isZero();
        verify(researchPort, never()).discoverCompanies(anyString());
    }

    @Test
    void runDiscoveryCycle_discoversAndPersistsNewCompanies() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(researchPort.discoverCompanies(anyString())).thenReturn(
                new CompanyResearchPort.DiscoveryResult(
                        List.of("Tempus AI", "Viz.ai"), List.of("https://src.com"), "raw content"));
        when(companyPort.existsByNameOrDomain(anyString(), any())).thenReturn(false);
        when(researchPort.extractCompanyFields("Tempus AI")).thenReturn(
                new CompanyResearchPort.ExtractionResult(
                        Map.of("name", "Tempus AI", "description", "Precision medicine",
                                "domain", "tempus.com", "sector", "Healthcare AI",
                                "subSector", "diagnostics"), List.of("https://tempus.com")));
        when(researchPort.extractCompanyFields("Viz.ai")).thenReturn(
                new CompanyResearchPort.ExtractionResult(
                        Map.of("name", "Viz.ai", "description", "Medical imaging AI",
                                "domain", "viz.ai", "sector", "Healthcare AI"),
                        List.of("https://viz.ai")));
        when(researchPort.crossValidate(anyString())).thenReturn(
                new CompanyResearchPort.ValidationResult(true, List.of("https://cb.com"), "YES found on list"));

        int result = service.runDiscoveryCycle();

        assertThat(result).isEqualTo(2);
        verify(companyPort, times(2)).save(any(HealthcareAiCompany.class));
    }

    @Test
    void runDiscoveryCycle_skipsExistingCompanies() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(researchPort.discoverCompanies(anyString())).thenReturn(
                new CompanyResearchPort.DiscoveryResult(
                        List.of("ExistingCo"), List.of(), "content"));
        when(companyPort.existsByNameOrDomain("existingco", null)).thenReturn(true);

        int result = service.runDiscoveryCycle();

        assertThat(result).isZero();
        verify(researchPort, never()).extractCompanyFields(anyString());
    }

    @Test
    void runDiscoveryCycle_limitsMaxCompaniesPerRun() {
        service = new PerplexityCompanyDiscoveryService(researchPort, companyPort, citationPort, new com.wgblackmon.aihealthcare.domain.service.HealthcareAiCompanyClassifier(), 1);
        when(researchPort.isAvailable()).thenReturn(true);
        when(researchPort.discoverCompanies(anyString())).thenReturn(
                new CompanyResearchPort.DiscoveryResult(
                        List.of("Company A", "Company B", "Company C"), List.of(), "content"));
        when(companyPort.existsByNameOrDomain(anyString(), any())).thenReturn(false);
        when(researchPort.extractCompanyFields(anyString())).thenReturn(
                new CompanyResearchPort.ExtractionResult(
                        Map.of("name", "Company A", "description", "desc", "sector", "AI"),
                        List.of()));
        when(researchPort.crossValidate(anyString())).thenReturn(
                new CompanyResearchPort.ValidationResult(false, List.of(), "NO"));

        service.runDiscoveryCycle();

        // Only 1 extraction call (max per run = 1)
        verify(researchPort, times(1)).extractCompanyFields(anyString());
    }

    @Test
    void runDiscoveryCycle_logsCitationsForEachPhase() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(researchPort.discoverCompanies(anyString())).thenReturn(
                new CompanyResearchPort.DiscoveryResult(
                        List.of("NewCo"), List.of("https://src1.com", "https://src2.com"), "content"));
        when(companyPort.existsByNameOrDomain(anyString(), any())).thenReturn(false);
        when(researchPort.extractCompanyFields("NewCo")).thenReturn(
                new CompanyResearchPort.ExtractionResult(
                        Map.of("name", "NewCo", "description", "desc", "sector", "AI"),
                        List.of("https://ext.com")));
        when(researchPort.crossValidate("NewCo")).thenReturn(
                new CompanyResearchPort.ValidationResult(true, List.of("https://val.com"), "YES"));

        service.runDiscoveryCycle();

        // 3 saveAll calls: discovery citations, extraction citations, validation citations
        verify(citationPort, times(3)).saveAll(any());
    }

    @Test
    void runDiscoveryCycle_candidateDroppedAfterExtraction_leavesNoOrphanCitations() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(researchPort.discoverCompanies(anyString())).thenReturn(
                new CompanyResearchPort.DiscoveryResult(List.of("DupCo"), List.of(), "content"));
        when(companyPort.existsByNameOrDomain("dupco", null)).thenReturn(false);
        when(companyPort.existsByNameOrDomain("dupco", "dupco.com")).thenReturn(true);
        when(researchPort.extractCompanyFields("DupCo")).thenReturn(
                new CompanyResearchPort.ExtractionResult(
                        Map.of("name", "DupCo", "domain", "dupco.com"), List.of("https://ext.com")));
        when(researchPort.crossValidate("DupCo")).thenReturn(
                new CompanyResearchPort.ValidationResult(true, List.of("https://val.com"), "YES"));

        service.runDiscoveryCycle();

        verify(companyPort, never()).save(any());
        verify(citationPort, never()).saveAll(any());
    }

    @Test
    void runDiscoveryCycle_saveFails_leavesNoOrphanCitations() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(researchPort.discoverCompanies(anyString())).thenReturn(
                new CompanyResearchPort.DiscoveryResult(List.of("NewCo"), List.of(), "content"));
        when(companyPort.existsByNameOrDomain(anyString(), any())).thenReturn(false);
        when(researchPort.extractCompanyFields("NewCo")).thenReturn(
                new CompanyResearchPort.ExtractionResult(
                        Map.of("name", "NewCo", "description", "desc"), List.of("https://ext.com")));
        when(researchPort.crossValidate("NewCo")).thenReturn(
                new CompanyResearchPort.ValidationResult(true, List.of("https://val.com"), "YES"));
        org.mockito.Mockito.doThrow(new RuntimeException("db down")).when(companyPort).save(any());

        service.runDiscoveryCycle();

        verify(citationPort, never()).saveAll(any());
    }

    @Test
    void revalidateStale_updatesEveryCheckedCompanyAndCountsFlips() {
        when(researchPort.isAvailable()).thenReturn(true);
        HealthcareAiCompany a = stale("id-a", "Alpha Co");
        HealthcareAiCompany b = stale("id-b", "Beta Co");
        when(companyPort.findUnvalidatedStalestFirst(any(), org.mockito.ArgumentMatchers.eq(25)))
                .thenReturn(List.of(a, b));
        when(researchPort.crossValidate("Alpha Co")).thenReturn(
                new CompanyResearchPort.ValidationResult(true, List.of("https://v.com"), "**YES**"));
        when(researchPort.crossValidate("Beta Co")).thenReturn(
                new CompanyResearchPort.ValidationResult(false, List.of(), "NO"));

        int flipped = service.revalidateStale(25, 30);

        assertThat(flipped).isEqualTo(1);
        verify(companyPort).updateValidation(org.mockito.ArgumentMatchers.eq("id-a"),
                org.mockito.ArgumentMatchers.eq(true), any(), any());
        verify(companyPort).updateValidation(org.mockito.ArgumentMatchers.eq("id-b"),
                org.mockito.ArgumentMatchers.eq(false), any(), any());
    }

    @Test
    void revalidateStale_apiNotAvailable_doesNothing() {
        when(researchPort.isAvailable()).thenReturn(false);

        assertThat(service.revalidateStale(25, 30)).isZero();
        verify(companyPort, never()).findUnvalidatedStalestFirst(any(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void revalidateStale_oneFailureDoesNotAbortBatch() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(companyPort.findUnvalidatedStalestFirst(any(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(List.of(stale("id-a", "Alpha Co"), stale("id-b", "Beta Co")));
        when(researchPort.crossValidate("Alpha Co")).thenThrow(new RuntimeException("timeout"));
        when(researchPort.crossValidate("Beta Co")).thenReturn(
                new CompanyResearchPort.ValidationResult(true, List.of(), "YES"));

        assertThat(service.revalidateStale(25, 30)).isEqualTo(1);
        verify(companyPort, never()).updateValidation(org.mockito.ArgumentMatchers.eq("id-a"),
                org.mockito.ArgumentMatchers.anyBoolean(), any(), any());
    }

    @Test
    void revalidateValidated_demotesOnlyWhenTwoChecksBothSayNo() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(companyPort.findValidatedStalestFirst(any(), org.mockito.ArgumentMatchers.eq(25)))
                .thenReturn(List.of(stale("id-ok", "Ok Co"), stale("id-noisy", "Noisy Co"), stale("id-gone", "Gone Co")));
        CompanyResearchPort.ValidationResult yes = new CompanyResearchPort.ValidationResult(true, List.of("https://v.com"), "YES");
        CompanyResearchPort.ValidationResult no = new CompanyResearchPort.ValidationResult(false, List.of(), "NO");
        when(researchPort.crossValidate("Ok Co")).thenReturn(yes);
        when(researchPort.crossValidate("Noisy Co")).thenReturn(no, yes);
        when(researchPort.crossValidate("Gone Co")).thenReturn(no, no);

        int demoted = service.revalidateValidated(25, 180);

        assertThat(demoted).isEqualTo(1);
        verify(companyPort).updateValidation(org.mockito.ArgumentMatchers.eq("id-ok"), org.mockito.ArgumentMatchers.eq(true), any(), any());
        verify(companyPort).updateValidation(org.mockito.ArgumentMatchers.eq("id-noisy"), org.mockito.ArgumentMatchers.eq(true), any(), any());
        verify(companyPort).updateValidation(org.mockito.ArgumentMatchers.eq("id-gone"), org.mockito.ArgumentMatchers.eq(false), any(), any());
        verify(researchPort, times(1)).crossValidate("Ok Co");
        verify(researchPort, times(2)).crossValidate("Gone Co");
    }

    @Test
    void revalidateValidated_apiNotAvailable_doesNothing() {
        when(researchPort.isAvailable()).thenReturn(false);

        assertThat(service.revalidateValidated(25, 180)).isZero();
        verify(companyPort, never()).findValidatedStalestFirst(any(), org.mockito.ArgumentMatchers.anyInt());
    }

    private HealthcareAiCompany stale(String id, String name) {
        return new HealthcareAiCompany(id, name, name.toLowerCase(), null, "desc", null, null,
                "Healthcare AI", null, null, null, null, null, List.of(), false, List.of(),
                java.time.Instant.now(), java.time.Instant.now(), null, null);
    }

    @Test
    void normalizeName_stripsIncSuffix() {
        assertThat(service.normalizeName("Tempus AI, Inc.")).isEqualTo("tempus ai");
    }

    @Test
    void normalizeName_stripsLlcSuffix() {
        assertThat(service.normalizeName("HealthTech LLC")).isEqualTo("healthtech");
    }

    @Test
    void normalizeName_handlesBlankInput() {
        assertThat(service.normalizeName("")).isEmpty();
        assertThat(service.normalizeName(null)).isEmpty();
    }

    @Test
    void normalizeName_resolvesAmazonAwsSurfaceFormVariantsToSameKey() {
        assertThat(service.normalizeName("AWS")).isEqualTo("amazon web services");
        assertThat(service.normalizeName("Amazon")).isEqualTo("amazon web services");
        assertThat(service.normalizeName("Amazon (aws)")).isEqualTo("amazon web services");
        assertThat(service.normalizeName("Amazon Web Services")).isEqualTo("amazon web services");
    }

    // -------------------------------------------------------------------------
    // runDiscoveryCycleForNames() — FDA manufacturer names
    // -------------------------------------------------------------------------

    @Test
    void runDiscoveryCycleForNames_apiNotAvailable_returnsZero() {
        when(researchPort.isAvailable()).thenReturn(false);

        int result = service.runDiscoveryCycleForNames(List.of("Acme Medical"));

        assertThat(result).isZero();
        verify(researchPort, never()).extractCompanyFields(anyString());
    }

    @Test
    void runDiscoveryCycleForNames_nullOrEmptyNames_returnsZero() {
        when(researchPort.isAvailable()).thenReturn(true);

        assertThat(service.runDiscoveryCycleForNames(null)).isZero();
        assertThat(service.runDiscoveryCycleForNames(List.of())).isZero();
        verify(researchPort, never()).discoverCompanies(anyString());
    }

    @Test
    void runDiscoveryCycleForNames_skipsTheDiscoveryCallAndPersistsNewCompanies() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(companyPort.existsByNameOrDomain(anyString(), any())).thenReturn(false);
        when(researchPort.extractCompanyFields("Acme Medical")).thenReturn(
                new CompanyResearchPort.ExtractionResult(
                        Map.of("name", "Acme Medical", "description", "AI device maker"),
                        List.of("https://acme.com")));
        when(researchPort.crossValidate("Acme Medical")).thenReturn(
                new CompanyResearchPort.ValidationResult(true, List.of("https://cb.com"), "YES"));

        int result = service.runDiscoveryCycleForNames(List.of("Acme Medical"));

        assertThat(result).isEqualTo(1);
        verify(researchPort, never()).discoverCompanies(anyString());
        verify(companyPort).save(any(HealthcareAiCompany.class));
    }

    @Test
    void runDiscoveryCycleForNames_skipsExistingCompanies() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(companyPort.existsByNameOrDomain("existingco", null)).thenReturn(true);

        int result = service.runDiscoveryCycleForNames(List.of("ExistingCo"));

        assertThat(result).isZero();
        verify(researchPort, never()).extractCompanyFields(anyString());
    }

    // -------------------------------------------------------------------------
    // runDiscoveryCycleFromArticleText() — Crunchbase News headlines
    // -------------------------------------------------------------------------

    @Test
    void runDiscoveryCycleFromArticleText_apiNotAvailable_returnsZero() {
        when(researchPort.isAvailable()).thenReturn(false);

        int result = service.runDiscoveryCycleFromArticleText(List.of("Acme Health raises $20M"));

        assertThat(result).isZero();
        verify(researchPort, never()).discoverCompanies(anyString());
    }

    @Test
    void runDiscoveryCycleFromArticleText_nullOrEmptyExcerpts_returnsZero() {
        when(researchPort.isAvailable()).thenReturn(true);

        assertThat(service.runDiscoveryCycleFromArticleText(null)).isZero();
        assertThat(service.runDiscoveryCycleFromArticleText(List.of())).isZero();
        verify(researchPort, never()).discoverCompanies(anyString());
    }

    @Test
    void runDiscoveryCycleFromArticleText_buildsGroundedPromptAndPersistsResults() {
        when(researchPort.isAvailable()).thenReturn(true);
        when(researchPort.discoverCompanies(anyString())).thenReturn(
                new CompanyResearchPort.DiscoveryResult(
                        List.of("Acme Health"), List.of("https://news.crunchbase.com/x"), "raw"));
        when(companyPort.existsByNameOrDomain(anyString(), any())).thenReturn(false);
        when(researchPort.extractCompanyFields("Acme Health")).thenReturn(
                new CompanyResearchPort.ExtractionResult(
                        Map.of("name", "Acme Health", "description", "desc"), List.of()));
        when(researchPort.crossValidate("Acme Health")).thenReturn(
                new CompanyResearchPort.ValidationResult(true, List.of(), "YES"));

        int result = service.runDiscoveryCycleFromArticleText(List.of("Acme Health raises $20M Series A"));

        assertThat(result).isEqualTo(1);
        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(researchPort).discoverCompanies(promptCaptor.capture());
        assertThat(promptCaptor.getValue()).contains("Acme Health raises $20M Series A");
    }

    @Test
    void processCompany_returnsNullForEmptyExtraction() {
        when(researchPort.extractCompanyFields("Unknown Co")).thenReturn(
                new CompanyResearchPort.ExtractionResult(Map.of(), List.of()));
        when(researchPort.crossValidate("Unknown Co")).thenReturn(
                new CompanyResearchPort.ValidationResult(false, List.of(), "NO"));

        HealthcareAiCompany result = service.processCompany("Unknown Co");

        assertThat(result).isNull();
    }
}
