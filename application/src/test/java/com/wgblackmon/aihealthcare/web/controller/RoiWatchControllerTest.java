package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiCompanyTimeline;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.service.RoiClaimService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * MockMvc tests for {@link RoiWatchController}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
@WebMvcTest(RoiWatchController.class)
class RoiWatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoiClaimService roiClaimService;

    @MockitoBean
    private AppUserPort appUserPort;

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    @Test
    @WithMockUser
    void roiWatch_renders200WithEmptyTimelines() throws Exception {
        when(roiClaimService.getRoiEvolution()).thenReturn(List.of());

        mockMvc.perform(get("/dashboard/roi"))
                .andExpect(status().isOk())
                .andExpect(view().name("roi-watch"))
                .andExpect(model().attributeExists("timelines", "totalCompanies",
                        "totalClaims", "fullAccess", "chartData"))
                .andExpect(model().attribute("totalCompanies", 0))
                .andExpect(model().attribute("totalClaims", 0));
    }

    @Test
    @WithMockUser
    void roiWatch_populatesModelWithTimelines() throws Exception {
        RoiCompanyTimeline oracle = buildTimeline("Oracle", 3, 1, 2, 0, false);
        RoiCompanyTimeline ms = buildTimeline("Microsoft", 2, 2, 0, 0, true);
        when(roiClaimService.getRoiEvolution()).thenReturn(List.of(oracle, ms));

        mockMvc.perform(get("/dashboard/roi"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalCompanies", 2))
                .andExpect(model().attribute("totalClaims", 5))
                .andExpect(model().attribute("totalEvidenceBacked", 3))
                .andExpect(model().attribute("totalHype", 2))
                .andExpect(model().attribute("escalationCount", 1));
    }

    @Test
    @WithMockUser
    void roiCompanyDetail_redirectsWhenNoClaimsFound() throws Exception {
        when(roiClaimService.getRoiClaimsByCompany("Unknown")).thenReturn(List.of());

        mockMvc.perform(get("/dashboard/roi/Unknown"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard/roi"));
    }

    @Test
    @WithMockUser
    void roiCompanyDetail_rendersWithClaims() throws Exception {
        FrontierClaim claim = buildClaim("c1", "Oracle", ClaimType.COST_CLAIM,
                ClaimVerdict.EVIDENCE_BACKED, "cost savings", "40%", "percent");
        when(roiClaimService.getRoiClaimsByCompany("Oracle")).thenReturn(List.of(claim));

        mockMvc.perform(get("/dashboard/roi/Oracle"))
                .andExpect(status().isOk())
                .andExpect(view().name("roi-company-detail"))
                .andExpect(model().attribute("company", "Oracle"))
                .andExpect(model().attribute("claimCount", 1))
                .andExpect(model().attributeExists("claims"));
    }

    @Test
    void unauthenticated_requiresLogin() throws Exception {
        mockMvc.perform(get("/dashboard/roi"))
                .andExpect(status().isUnauthorized());
    }

    private RoiCompanyTimeline buildTimeline(String company, int total,
                                              int evidence, int hype,
                                              int contradicted, boolean escalation) {
        FrontierClaim latest = buildClaim("latest-" + company, company,
                ClaimType.COST_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "cost savings", "30%", "percent");
        return new RoiCompanyTimeline(company, List.of(latest), total,
                evidence, hype, contradicted, latest, escalation);
    }

    private FrontierClaim buildClaim(String id, String company, ClaimType type,
                                      ClaimVerdict verdict, String metric,
                                      String value, String unit) {
        return new FrontierClaim(id, company, "Claim " + id + ".",
                null, null, null, type, verdict,
                null, null, null, null, null, NOW, null,
                metric, value, unit);
    }
}
