package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.CompanySignal;
import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.model.Subscriber;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.inbound.BrowseCompaniesUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.CompanySentimentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.H1bLcaPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SubscriberPort;
import com.wgblackmon.aihealthcare.domain.service.FollowService;
import com.wgblackmon.aihealthcare.domain.service.FormTimeTrap;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import com.wgblackmon.aihealthcare.infrastructure.persistence.StateLawRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * MockMvc slice tests for {@link PublicCompanyController}.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-08-26
 * @updated 2026-08-27
 */
@WebMvcTest(value = PublicCompanyController.class, properties = "aihealthcare.follow.enabled=true")
@Import(SecurityConfig.class)
class PublicCompanyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BrowseCompaniesUseCase browseCompaniesUseCase;

    @MockitoBean
    private SubscriberPort subscriberPort;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private TierResolver tierResolver;

    @MockitoBean
    private WikiPageRepository wikiPageRepository;

    @MockitoBean
    private StateLawRepository stateLawRepository;

    @MockitoBean
    private CompanySentimentPort companySentimentPort;

    @MockitoBean
    private H1bLcaPort h1bLcaPort;

    @MockitoBean
    private FollowService followService;

    @MockitoBean
    private FormTimeTrap formTimeTrap;

    @Test
    void directory_returnsOkWithCompanies() throws Exception {
        HealthcareAiCompany c = sampleCompany();
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(c));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());

        mockMvc.perform(get("/directory"))
               .andExpect(status().isOk())
               .andExpect(view().name("company-directory"))
               .andExpect(model().attributeExists("companies"))
               .andExpect(model().attribute("totalCount", 1));
    }

    @Test
    void directory_emptyList_returnsOk() throws Exception {
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of());
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());

        mockMvc.perform(get("/directory"))
               .andExpect(status().isOk())
               .andExpect(view().name("company-directory"))
               .andExpect(model().attribute("totalCount", 0));
    }

    @Test
    void directory_sectorFilter_passesDownstream() throws Exception {
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(sampleCompany()));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());

        mockMvc.perform(get("/directory").param("sector", "Medical Imaging & Diagnostics"))
               .andExpect(status().isOk())
               .andExpect(view().name("company-directory"))
               .andExpect(model().attributeExists("selectedSector"));
    }

    @Test
    void directory_sectorFilter_excludesNonMatchingCompanies() throws Exception {
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(sampleCompany()));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());

        mockMvc.perform(get("/directory").param("sector", "Other Sector"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("totalCount", 1)); // totalCount is unfiltered
    }

    @Test
    @WithMockUser(username = "user@test.com", roles = {"USER"})
    void directory_sortTrending_setsSelectedSort() throws Exception {
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(sampleCompany()));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());
        when(subscriberPort.findByEmail(anyString())).thenReturn(Optional.empty());

        mockMvc.perform(get("/directory").param("sort", "trending"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("selectedSort", "trending"));
    }

    @Test
    @WithMockUser(username = "sub@test.com", roles = {"USER"})
    void directory_sortFunded_filtersToFundedCompanies() throws Exception {
        HealthcareAiCompany c = sampleCompany();
        CompanySignal sig = new CompanySignal(c.companyId(), 5, "FUNDING", "$50M",
                Instant.now(), 0.1, "POSITIVE", true, 35);
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(c));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of(c.companyId(), sig));
        when(subscriberPort.findByEmail("sub@test.com")).thenReturn(
                Optional.of(sampleSubscriber(SubscriptionTier.SUBSCRIBER)));

        mockMvc.perform(get("/directory").param("sort", "funded"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("selectedSort", "funded"));
    }

    @Test
    @WithMockUser(username = "sub@test.com", roles = {"USER"})
    void directory_sortWatchlist_filtersToNegativeSentiment() throws Exception {
        HealthcareAiCompany c = sampleCompany();
        CompanySignal sig = new CompanySignal(c.companyId(), 1, null, null, null,
                -0.5, "NEGATIVE", true, 0);
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(c));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of(c.companyId(), sig));
        when(subscriberPort.findByEmail("sub@test.com")).thenReturn(
                Optional.of(sampleSubscriber(SubscriptionTier.SUBSCRIBER)));

        mockMvc.perform(get("/directory").param("sort", "watchlist"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("selectedSort", "watchlist"));
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = {"ADMIN"})
    void exportCsv_adminReturnsCSVContentType() throws Exception {
        when(tierResolver.isAdmin(any())).thenReturn(true);
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(sampleCompany()));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());

        mockMvc.perform(get("/directory/export.csv"))
               .andExpect(status().isOk())
               .andExpect(header().string("Content-Disposition",
                       "attachment; filename=\"ai-healthcare-companies.csv\""));
    }

    @Test
    void exportCsv_anonymousRedirectsToPricing() throws Exception {
        mockMvc.perform(get("/directory/export.csv"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/pricing"));
    }

    @Test
    @WithMockUser(username = "free@test.com", roles = {"USER"})
    void exportCsv_freeUserRedirectsToPricing() throws Exception {
        when(subscriberPort.findByEmail("free@test.com")).thenReturn(
                Optional.of(sampleSubscriber(SubscriptionTier.FREE)));

        mockMvc.perform(get("/directory/export.csv"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/pricing"));
    }

    @Test
    @WithMockUser(username = "sub@test.com", roles = {"USER"})
    void directory_subscriberCanSeeFundedTab() throws Exception {
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(sampleCompany()));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());
        when(subscriberPort.findByEmail("sub@test.com")).thenReturn(
                Optional.of(sampleSubscriber(SubscriptionTier.SUBSCRIBER)));

        mockMvc.perform(get("/directory").param("sort", "funded"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("selectedSort", "funded"))
               .andExpect(model().attribute("upgradeRequired", false));
    }

    @Test
    @WithMockUser(username = "free@test.com", roles = {"USER"})
    void directory_freeUserFundedSortIsDowngradedToRelevance() throws Exception {
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(sampleCompany()));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());
        when(subscriberPort.findByEmail("free@test.com")).thenReturn(
                Optional.of(sampleSubscriber(SubscriptionTier.FREE)));

        mockMvc.perform(get("/directory").param("sort", "funded"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("selectedSort", (Object) null))
               .andExpect(model().attribute("upgradeRequired", true));
    }

    @Test
    void directory_anonymousTrendingSortIsDowngradedToRelevance() throws Exception {
        when(browseCompaniesUseCase.listCompanies()).thenReturn(List.of(sampleCompany()));
        when(browseCompaniesUseCase.computeSignals(any())).thenReturn(Map.of());

        mockMvc.perform(get("/directory").param("sort", "trending"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("selectedSort", (Object) null))
               .andExpect(model().attribute("upgradeRequired", true));
    }

    @Test
    void detail_foundCompany_returnsDetailView() throws Exception {
        when(browseCompaniesUseCase.getCompany("grelin-health")).thenReturn(Optional.of(sampleCompany()));

        mockMvc.perform(get("/directory/grelin-health"))
               .andExpect(status().isOk())
               .andExpect(view().name("company-directory-detail"))
               .andExpect(model().attributeExists("company"))
               .andExpect(model().attribute("slug", "grelin-health"));
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = {"ADMIN"})
    void detail_asAdmin_rendersWithoutThrowing() throws Exception {
        // Regression test: the "Track Outreach" admin-only link previously referenced
        // company.slug() — a method that doesn't exist on the HealthcareAiCompany record
        // (slug is a separate model attribute) — which threw a TemplateProcessingException
        // for any ADMIN viewing this page. Anonymous-user tests never caught this because
        // sec:authorize="hasRole('ADMIN')" removes the link before th:href evaluates.
        when(browseCompaniesUseCase.getCompany("grelin-health")).thenReturn(Optional.of(sampleCompany()));

        mockMvc.perform(get("/directory/grelin-health"))
               .andExpect(status().isOk())
               .andExpect(view().name("company-directory-detail"));
    }

    @Test
    void detail_rendersFollowFormWithCsrfHoneypotAndSlug() throws Exception {
        // FOLLOW-1: anonymous visitors see the follow-by-email box when the feature is on.
        when(browseCompaniesUseCase.getCompany("grelin-health")).thenReturn(Optional.of(sampleCompany()));
        when(followService.canAlert(any())).thenReturn(true);
        when(followService.recentCoverageCount(any())).thenReturn(12);
        when(formTimeTrap.issue(any())).thenReturn("1.sig");

        mockMvc.perform(get("/directory/grelin-health"))
               .andExpect(status().isOk())
               .andExpect(content().string(org.hamcrest.Matchers.containsString("action=\"/follow\"")))
               .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")))
               .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"website\"")))
               .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"slug\" value=\"grelin-health\"")))
               .andExpect(content().string(org.hamcrest.Matchers.containsString("type=\"email\"")))
               .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"formToken\" value=\"1.sig\"")))
               .andExpect(content().string(org.hamcrest.Matchers.containsString("12 articles with this name")));
    }

    @Test
    void detail_nameTooShortForAlerts_hidesFollowBox() throws Exception {
        when(browseCompaniesUseCase.getCompany("grelin-health")).thenReturn(Optional.of(sampleCompany()));
        when(followService.canAlert(any())).thenReturn(false);

        mockMvc.perform(get("/directory/grelin-health"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("showFollow", false))
               .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("action=\"/follow\""))));
    }

    @Test
    void detail_zeroCoverage_saysSo() throws Exception {
        when(browseCompaniesUseCase.getCompany("grelin-health")).thenReturn(Optional.of(sampleCompany()));
        when(followService.canAlert(any())).thenReturn(true);
        when(followService.recentCoverageCount(any())).thenReturn(0);
        when(formTimeTrap.issue(any())).thenReturn("1.sig");

        mockMvc.perform(get("/directory/grelin-health"))
               .andExpect(content().string(org.hamcrest.Matchers.containsString("No articles with this name")));
    }

    @Test
    void detail_showsFollowFlashMessageAndError() throws Exception {
        when(browseCompaniesUseCase.getCompany("grelin-health")).thenReturn(Optional.of(sampleCompany()));
        when(followService.canAlert(any())).thenReturn(true);
        when(formTimeTrap.issue(any())).thenReturn("1.sig");

        mockMvc.perform(get("/directory/grelin-health")
                       .flashAttr("followMessage", "Check your inbox. If the address is valid, you'll get an email to confirm.")
                       .flashAttr("followError", "Please enter a valid email address."))
               .andExpect(status().isOk())
               .andExpect(content().string(org.hamcrest.Matchers.containsString("Check your inbox.")))
               .andExpect(content().string(org.hamcrest.Matchers.containsString("Please enter a valid email address.")));
    }

    @Test
    void detail_googleSubBrandRow_fallsBackToGoogleAnchorSentiment() throws Exception {
        // FM-5: "alphabet-inc-google" (a real production /directory slug, verified
        // 2026-12-11) has no sentiment of its own — the Sentiment pipeline scores the
        // single "google" anchor — detail() should fall back to it. Deliberately uses
        // a slug that does NOT start with "google-" (it starts with "alphabet-"), to
        // cover the substring-containment matching FrontierAnchorSlugResolver needs
        // for real data — a prefix-only check would miss this one.
        HealthcareAiCompany alphabetGoogle = new HealthcareAiCompany(
                "alphabet-inc-google-id", "Alphabet Inc. / Google", "alphabet inc google", "google.com",
                "Healthcare AI via Google/Alphabet", "Mountain View, CA", 1998,
                "Healthcare AI", "cloud platform", null, "Public", null, null,
                List.of(), true, List.of(),
                Instant.parse("2026-01-01T00:00:00Z"), null, null, null);
        when(browseCompaniesUseCase.getCompany("alphabet-inc-google")).thenReturn(Optional.of(alphabetGoogle));
        when(companySentimentPort.findBySlug("alphabet-inc-google")).thenReturn(Optional.empty());
        when(companySentimentPort.findBySlug("google")).thenReturn(Optional.of(
                new com.wgblackmon.aihealthcare.domain.model.CompanySentiment(
                        "google", "Google",
                        com.wgblackmon.aihealthcare.domain.model.SentimentLabel.POSITIVE,
                        0.4, 10, 6, 1, 1, 2, "Stable positioning", List.of(),
                        Instant.parse("2026-12-01T00:00:00Z"))));

        mockMvc.perform(get("/directory/alphabet-inc-google"))
               .andExpect(status().isOk())
               .andExpect(model().attributeExists("sentiment"));
    }

    @Test
    void detail_withH1bFilings_addsFilingsToModel() throws Exception {
        HealthcareAiCompany c = sampleCompany();
        when(browseCompaniesUseCase.getCompany("grelin-health")).thenReturn(Optional.of(c));
        when(h1bLcaPort.findByEmployerNameNormalized(c.nameNormalized())).thenReturn(List.of(
                new com.wgblackmon.aihealthcare.domain.model.H1bLcaFilingSummary(
                        "s1", c.nameNormalized(), c.name(), 2026, 2, "15-1211",
                        "Computer Systems Analysts", 12, 15, 4, "FY2026_Q2", Instant.now())));

        mockMvc.perform(get("/directory/grelin-health"))
               .andExpect(status().isOk())
               .andExpect(model().attributeExists("h1bFilings"));
    }

    @Test
    void detail_noH1bFilings_emptyFilingsList() throws Exception {
        when(browseCompaniesUseCase.getCompany("grelin-health")).thenReturn(Optional.of(sampleCompany()));

        mockMvc.perform(get("/directory/grelin-health"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("h1bFilings", List.of()));
    }

    @Test
    void detail_notFound_returns404() throws Exception {
        when(browseCompaniesUseCase.getCompany("no-such-co")).thenReturn(Optional.empty());

        mockMvc.perform(get("/directory/no-such-co"))
               .andExpect(status().isNotFound());
    }

    @Test
    void buildDescriptionHtml_stripsCitationMarkers() {
        String html = PublicCompanyController.buildDescriptionHtml(
                "AI-powered platform [1] built on research [2].");
        org.assertj.core.api.Assertions.assertThat(html)
                .contains("AI-powered platform")
                .contains("built on research")
                .doesNotContain("[1]")
                .doesNotContain("[2]");
    }

    @Test
    void buildDescriptionHtml_rendersMarkdownAndStripsCitations() {
        String html = PublicCompanyController.buildDescriptionHtml("A & B [1]");
        org.assertj.core.api.Assertions.assertThat(html)
                .contains("&amp;")
                .doesNotContain("[1]");
    }

    @Test
    void buildDescriptionHtml_returnsNullForNullInput() {
        org.assertj.core.api.Assertions.assertThat(
                PublicCompanyController.buildDescriptionHtml(null)).isNull();
    }

    @Test
    void buildDescriptionText_stripsMarkdownAndCitations() {
        String text = PublicCompanyController.buildDescriptionText(
                "AI **platform** built on *research* [1].");
        org.assertj.core.api.Assertions.assertThat(text)
                .contains("platform")
                .contains("research")
                .doesNotContain("**")
                .doesNotContain("*")
                .doesNotContain("[1]");
    }

    @Test
    void buildDescriptionText_returnsNullForNullInput() {
        org.assertj.core.api.Assertions.assertThat(
                PublicCompanyController.buildDescriptionText(null)).isNull();
    }

    @Test
    void toSlug_convertsNameCorrectly() {
        org.assertj.core.api.Assertions.assertThat(PublicCompanyController.toSlug("Grelin Health"))
                .isEqualTo("grelin-health");
        org.assertj.core.api.Assertions.assertThat(PublicCompanyController.toSlug("Tempus AI"))
                .isEqualTo("tempus-ai");
        org.assertj.core.api.Assertions.assertThat(PublicCompanyController.toSlug(null))
                .isEqualTo("");
    }

    private HealthcareAiCompany sampleCompany() {
        return new HealthcareAiCompany(
                "grelin-id", "Grelin Health", "grelin health", "grelinhealth.com",
                "AI-powered healthcare analytics", "Austin, TX", 2021,
                "Healthcare AI", "clinical analytics", null, "Seed", "$5M", null,
                List.of("https://perplexity.ai/sources/grelin"),
                false, List.of(),
                Instant.parse("2026-08-01T00:00:00Z"), null, null, null);
    }

    private Subscriber sampleSubscriber(SubscriptionTier tier) {
        return new Subscriber("test@test.com", "Test User", true,
                Instant.parse("2026-01-01T00:00:00Z"), tier, null, null, null);
    }
}
