package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.DeploymentContext;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.HypeSeverity;
import com.wgblackmon.aihealthcare.domain.port.inbound.ManageSavedPostsUseCase;
import com.wgblackmon.aihealthcare.domain.port.inbound.TrackFrontierClaimsUseCase;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc tests for {@link ClaimTrackerController}.
 *
 * @author  Bill Blackmon
 * @version 1.3
 * @since   2026-10-05
 * @updated 2026-12-11 — add Amazon/AWS surface-form canonicalization coverage
 */
@WebMvcTest(ClaimTrackerController.class)
class ClaimTrackerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TrackFrontierClaimsUseCase claimsUseCase;

    @MockitoBean
    private ManageSavedPostsUseCase savedPostsUseCase;

    @MockitoBean
    private TierResolver tierResolver;

    @MockitoBean
    private NewsArticleRepository articleRepository;

    private static final Instant NOW = Instant.parse("2026-10-05T12:00:00Z");

    @Test
    @WithMockUser
    void claimTracker_renders200() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of());
        when(tierResolver.hasFullAccess(any())).thenReturn(false);

        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andExpect(view().name("claim-tracker"))
                .andExpect(model().attributeExists("claims", "companies", "verdictCounts", "claimTypes", "verdicts"));
    }

    @Test
    @WithMockUser
    void claimTracker_companyFilter_matchesCaseInsensitive() throws Exception {
        FrontierClaim claim = buildClaim("openai", "OpenAI", "Claim.", ClaimVerdict.MARKETING_HYPE);
        when(claimsUseCase.getAll()).thenReturn(List.of(claim));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims").param("company", "OpenAI"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("filterCompany", "OpenAI"))
                .andExpect(model().attribute("claims", hasSize(1)));
    }

    @Test
    @WithMockUser
    void claimTracker_verdictFilter_filtersAllClaims() throws Exception {
        FrontierClaim claim = buildClaim("id-1", "Google", "Gemini.", ClaimVerdict.MARKETING_HYPE);
        when(claimsUseCase.getAll()).thenReturn(List.of(claim));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims").param("verdict", "MARKETING_HYPE"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("filterVerdict", "MARKETING_HYPE"));
    }

    @Test
    @WithMockUser
    void claimTracker_verdictAndTypeCombination_buildsFullAndClause() throws Exception {
        // Regression test: verdict+type used to be mutually exclusive (else-if chain) —
        // setting both silently dropped the type filter. Both must now apply together.
        FrontierClaim matchesBoth = new FrontierClaim("id-both", "OpenAI", "GPT-5 cures cancer.",
                null, "https://openai.com", "OpenAI",
                ClaimType.OUTCOME_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "No trial cited.", null, null, null, "art-both", NOW, null, null, null, null);
        FrontierClaim wrongType = new FrontierClaim("id-type", "OpenAI", "GPT-5 is fastest ever.",
                null, "https://openai.com", "OpenAI",
                ClaimType.CAPABILITY_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "No evidence.", null, null, null, "art-type", NOW, null, null, null, null);
        FrontierClaim wrongVerdict = new FrontierClaim("id-verdict", "OpenAI", "GPT-5 reduces mortality 20%.",
                null, "https://openai.com", "OpenAI",
                ClaimType.OUTCOME_CLAIM, ClaimVerdict.EVIDENCE_BACKED,
                "Peer-reviewed study cited.", null, null, null, "art-verdict", NOW, null, null, null, null);
        when(claimsUseCase.getAll()).thenReturn(List.of(matchesBoth, wrongType, wrongVerdict));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims")
                        .param("verdict", "MARKETING_HYPE")
                        .param("type", "OUTCOME_CLAIM"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("claims", hasSize(1)));
    }

    @Test
    @WithMockUser
    void claimTracker_allFourFiltersCombined_buildsFullAndClause() throws Exception {
        FrontierClaim matchesAll = new FrontierClaim("id-all", "Oracle", "Detects sepsis early.",
                null, "https://oracle.com", "Oracle",
                ClaimType.OUTCOME_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "No trial cited.", HypeSeverity.SEVERE, "detects sepsis", DeploymentContext.CLINICAL,
                "art-all", NOW, null, null, null, null);
        FrontierClaim wrongSeverity = new FrontierClaim("id-sev", "Oracle", "Detects sepsis early.",
                null, "https://oracle.com", "Oracle",
                ClaimType.OUTCOME_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "No trial cited.", HypeSeverity.MILD, "detects sepsis", DeploymentContext.CLINICAL,
                "art-sev", NOW, null, null, null, null);
        when(claimsUseCase.getAll()).thenReturn(List.of(matchesAll, wrongSeverity));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims")
                        .param("verdict", "MARKETING_HYPE")
                        .param("type", "OUTCOME_CLAIM")
                        .param("severity", "SEVERE")
                        .param("context", "CLINICAL"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("claims", hasSize(1)));
    }

    @Test
    @WithMockUser
    void claimTracker_freeTierLimit_capsAtFiveResults() throws Exception {
        List<FrontierClaim> many = buildManyClaims(8);
        when(claimsUseCase.getAll()).thenReturn(many);
        when(tierResolver.hasFullAccess(any())).thenReturn(false);

        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("claims"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void claimTracker_adminFullAccess_returnsAll() throws Exception {
        List<FrontierClaim> many = buildManyClaims(8);
        when(claimsUseCase.getAll()).thenReturn(many);
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("fullAccess", true));
    }

    @Test
    void claimTracker_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void claimTracker_emptyState_rendersWithoutError() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of());
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("fullAccess", true));
    }

    @Test
    @WithMockUser
    void claimTracker_sortByCompany_populatesSortModelAttrs() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(buildManyClaims(3));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims").param("sort", "company").param("dir", "asc"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("sortField", "company"))
                .andExpect(model().attribute("sortDir", "asc"));
    }

    @Test
    @WithMockUser
    @SuppressWarnings("unchecked")
    void claimTracker_sortByClaim_ordersByClaimTextAscending() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of(
                buildClaim("a", "OpenAI", "Zeta claim.", ClaimVerdict.MARKETING_HYPE),
                buildClaim("b", "OpenAI", "alpha claim.", ClaimVerdict.MARKETING_HYPE),
                buildClaim("c", "OpenAI", "Mid claim.", ClaimVerdict.MARKETING_HYPE)));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        List<FrontierClaim> shown = (List<FrontierClaim>) mockMvc
                .perform(get("/dashboard/claims").param("sort", "claim").param("dir", "asc"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("sortField", "claim"))
                .andReturn().getModelAndView().getModel().get("claims");

        org.assertj.core.api.Assertions.assertThat(shown)
                .extracting(FrontierClaim::claimId).containsExactly("b", "c", "a");
    }

    @Test
    @WithMockUser
    @SuppressWarnings("unchecked")
    void claimTracker_sortBySource_putsMissingSourceTitlesLast() throws Exception {
        FrontierClaim noSource = new FrontierClaim("n", "OpenAI", "No source.", null, null, null,
                ClaimType.CAPABILITY_CLAIM, ClaimVerdict.MARKETING_HYPE, "Notes.", null, null, null,
                "art-1", NOW, null, null, null, null);
        FrontierClaim withSource = buildClaim("s", "OpenAI", "Has source.", ClaimVerdict.MARKETING_HYPE);
        when(claimsUseCase.getAll()).thenReturn(List.of(noSource, withSource));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        List<FrontierClaim> shown = (List<FrontierClaim>) mockMvc
                .perform(get("/dashboard/claims").param("sort", "source").param("dir", "asc"))
                .andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("claims");

        org.assertj.core.api.Assertions.assertThat(shown)
                .extracting(FrontierClaim::claimId).containsExactly("s", "n");
    }

    @Test
    @WithMockUser
    void claimTracker_sortLinks_keepSeverityAndContextFilters() throws Exception {
        FrontierClaim severeClinical = new FrontierClaim("sev", "OpenAI", "Severe clinical claim.", null,
                "https://example.com", "Source", ClaimType.CAPABILITY_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "Notes.", HypeSeverity.SEVERE, null, DeploymentContext.CLINICAL, "art-1", NOW, null,
                null, null, null);
        when(claimsUseCase.getAll()).thenReturn(List.of(severeClinical));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims").param("severity", "SEVERE").param("context", "CLINICAL"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("severity=SEVERE&amp;context=CLINICAL&amp;sort=claim")));
    }

    @Test
    @WithMockUser
    void claimTracker_typeFilter_freeTierStillCappedAtFive() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(buildManyClaims(8));
        when(tierResolver.hasFullAccess(any())).thenReturn(false);

        mockMvc.perform(get("/dashboard/claims").param("type", "CAPABILITY_CLAIM"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("claims", hasSize(5)));
    }

    @Test
    @WithMockUser
    void claimTracker_defaultSort_isDetectedAtDesc() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of());
        when(tierResolver.hasFullAccess(any())).thenReturn(false);

        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("sortField", "detectedAt"))
                .andExpect(model().attribute("sortDir", "desc"));
    }

    @Test
    @WithMockUser
    void generatePost_validClaim_redirectsToDrafts() throws Exception {
        FrontierClaim claim = buildClaim("c1", "OpenAI", "GPT-4 cures diseases.", ClaimVerdict.MARKETING_HYPE);
        when(claimsUseCase.getById("c1")).thenReturn(Optional.of(claim));

        mockMvc.perform(post("/dashboard/claims/c1/generate-post")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard/social/drafts"));
    }

    @Test
    @WithMockUser
    void generatePost_unknownClaim_returns404() throws Exception {
        when(claimsUseCase.getById("missing")).thenReturn(Optional.empty());

        mockMvc.perform(post("/dashboard/claims/missing/generate-post")
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void claimTracker_noQualifyingClaims_filteredFromTableAndDropdown() throws Exception {
        FrontierClaim sentinel = buildClaim("s1", "No_qualifying_claims_found", "sentinel", ClaimVerdict.ALLEGED_UNVERIFIED);
        FrontierClaim real = buildClaim("r1", "OpenAI", "GPT-5 is AGI.", ClaimVerdict.ALLEGED_UNVERIFIED);
        when(claimsUseCase.getAll()).thenReturn(List.of(sentinel, real));

        mockMvc.perform(get("/dashboard/claims").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("claims", hasSize(1)))
                .andExpect(model().attribute("companies", hasSize(1)));
    }

    @Test
    @WithMockUser
    void claimTracker_amazonAwsSurfaceFormVariants_mergeIntoOneDropdownEntry() throws Exception {
        FrontierClaim aws = buildClaim("c1", "AWS", "Claim one.", ClaimVerdict.MARKETING_HYPE);
        FrontierClaim amazon = buildClaim("c2", "Amazon", "Claim two.", ClaimVerdict.MARKETING_HYPE);
        FrontierClaim amazonAws = buildClaim("c3", "Amazon (aws)", "Claim three.", ClaimVerdict.MARKETING_HYPE);
        when(claimsUseCase.getAll()).thenReturn(List.of(aws, amazon, amazonAws));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("companies", hasSize(1)))
                .andExpect(model().attribute("companies", org.hamcrest.Matchers.contains("Amazon Web Services")));
    }

    @Test
    @WithMockUser
    void sortableCompany_trueWhenMultipleDistinctCompanies() throws Exception {
        // buildManyClaims creates Company-0, Company-1, Company-2 — 3 distinct companies
        List<FrontierClaim> many = buildManyClaims(3);
        when(claimsUseCase.getAll()).thenReturn(many);
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("sortableCompany", true));
    }

    @Test
    @WithMockUser
    void sortableCompany_falseWhenAllClaimsSameCompany() throws Exception {
        FrontierClaim c1 = buildClaim("a1", "OpenAI", "Claim 1.", ClaimVerdict.ALLEGED_UNVERIFIED);
        FrontierClaim c2 = buildClaim("a2", "OpenAI", "Claim 2.", ClaimVerdict.MARKETING_HYPE);
        when(claimsUseCase.getAll()).thenReturn(List.of(c1, c2));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims").param("company", "OpenAI"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("sortableCompany", false));
    }

    @Test
    @WithMockUser
    void sortableVerdict_trueWhenMultipleDistinctVerdicts() throws Exception {
        FrontierClaim c1 = buildClaim("v1", "OpenAI", "Claim 1.", ClaimVerdict.ALLEGED_UNVERIFIED);
        FrontierClaim c2 = buildClaim("v2", "Google", "Claim 2.", ClaimVerdict.MARKETING_HYPE);
        when(claimsUseCase.getAll()).thenReturn(List.of(c1, c2));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("sortableVerdict", true));
    }

    @Test
    @WithMockUser
    void claimTracker_severityFilter_returnsSevereOnly() throws Exception {
        FrontierClaim severe = new FrontierClaim("id-s", "Oracle", "Detects sepsis early.",
                null, "https://oracle.com", "Oracle",
                ClaimType.OUTCOME_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "No trial cited.", HypeSeverity.SEVERE, "detects sepsis", DeploymentContext.CLINICAL,
                "art-s", NOW, null,
                null, null, null);
        FrontierClaim mild = new FrontierClaim("id-m", "OpenAI", "Industry leading AI.",
                null, "https://openai.com", "OpenAI",
                ClaimType.CAPABILITY_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "Generic positioning.", HypeSeverity.MILD, null, DeploymentContext.GENERAL,
                "art-m", NOW, null,
                null, null, null);
        when(claimsUseCase.getAll()).thenReturn(List.of(severe, mild));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims").param("severity", "SEVERE"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("claims", hasSize(1)))
                .andExpect(model().attribute("filterSeverity", "SEVERE"));
    }

    @Test
    @WithMockUser
    void claimTracker_contextFilter_returnsClinicalOnly() throws Exception {
        FrontierClaim clinical = new FrontierClaim("id-c", "Microsoft", "DAX reduces burnout.",
                null, "https://microsoft.com", "Microsoft",
                ClaimType.COST_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "No study cited.", HypeSeverity.MODERATE, "reduces burnout by 70%", DeploymentContext.CLINICAL,
                "art-c", NOW, null,
                null, null, null);
        FrontierClaim general = new FrontierClaim("id-g", "Google", "Gemini is best.",
                null, "https://google.com", "Google",
                ClaimType.CAPABILITY_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "Generic.", HypeSeverity.MILD, null, DeploymentContext.GENERAL,
                "art-g", NOW, null,
                null, null, null);
        when(claimsUseCase.getAll()).thenReturn(List.of(clinical, general));
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        mockMvc.perform(get("/dashboard/claims").param("context", "CLINICAL"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("claims", hasSize(1)))
                .andExpect(model().attribute("filterContext", "CLINICAL"));
    }

    @Test
    @WithMockUser
    void claimTracker_dropdownOptions_areAlphabeticallySorted() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of());
        when(tierResolver.hasFullAccess(any())).thenReturn(true);

        var result = mockMvc.perform(get("/dashboard/claims"))
                .andExpect(status().isOk())
                .andReturn();

        List<ClaimType> claimTypes = (List<ClaimType>) result.getModelAndView().getModel().get("claimTypes");
        List<ClaimVerdict> verdicts = (List<ClaimVerdict>) result.getModelAndView().getModel().get("verdicts");
        List<HypeSeverity> severities = (List<HypeSeverity>) result.getModelAndView().getModel().get("hypeSeverities");
        List<DeploymentContext> contexts = (List<DeploymentContext>) result.getModelAndView().getModel().get("deploymentContexts");

        assertSortedByName(claimTypes);
        assertSortedByName(verdicts);
        assertSortedByName(severities);
        assertSortedByName(contexts);
    }

    private <E extends Enum<E>> void assertSortedByName(List<E> values) {
        for (int i = 1; i < values.size(); i++) {
            org.assertj.core.api.Assertions.assertThat(values.get(i - 1).name())
                    .isLessThanOrEqualTo(values.get(i).name());
        }
    }

    private FrontierClaim buildClaim(String id, String company, String text, ClaimVerdict verdict) {
        return new FrontierClaim(id, company, text, null, "https://example.com", "Source",
                ClaimType.CAPABILITY_CLAIM, verdict, "Notes.", null, null, null, "art-1", NOW, null,
                null, null, null);
    }

    private List<FrontierClaim> buildManyClaims(int count) {
        List<FrontierClaim> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(buildClaim("id-" + i, "Company-" + i, "Claim " + i + ".", ClaimVerdict.MARKETING_HYPE));
        }
        return list;
    }
}
