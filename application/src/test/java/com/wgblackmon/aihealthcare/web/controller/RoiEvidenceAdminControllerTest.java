package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.ConfidenceLevel;
import com.wgblackmon.aihealthcare.domain.model.EvidenceType;
import com.wgblackmon.aihealthcare.domain.model.ReliabilityTier;
import com.wgblackmon.aihealthcare.domain.model.ReviewStatus;
import com.wgblackmon.aihealthcare.domain.model.RoiClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiMeasurementType;
import com.wgblackmon.aihealthcare.domain.model.RoiSource;
import com.wgblackmon.aihealthcare.domain.model.RoiSourceType;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.domain.service.RoiEvidenceService;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for {@link RoiEvidenceAdminController}.
 *
 * <p>ADMIN-only page. All service calls are mocked.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
@Import(SecurityConfig.class)
@WithMockUser(username = "admin@test.com", roles = "ADMIN")
@WebMvcTest(RoiEvidenceAdminController.class)
class RoiEvidenceAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoiEvidenceService roiEvidenceService;

    @MockitoBean
    private AppUserPort appUserPort;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");

    @Test
    void list_rendersPageWithModelAttributes() throws Exception {
        RoiSource src = new RoiSource("S01", "Bain", "https://bain.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "annual", null, null, null);
        RoiClaim claim = buildClaim("C01", ReviewStatus.APPROVED);
        RoiClaim pending = buildClaim("C02", ReviewStatus.PENDING);

        when(roiEvidenceService.getAllSources()).thenReturn(List.of(src));
        when(roiEvidenceService.getAllClaims()).thenReturn(List.of(claim, pending));
        when(roiEvidenceService.getPendingClaims()).thenReturn(List.of(pending));
        when(roiEvidenceService.getDistinctSegments()).thenReturn(List.of("provider"));
        when(roiEvidenceService.getDistinctUseCases()).thenReturn(List.of("general"));

        mockMvc.perform(get("/admin/roi-evidence"))
                .andExpect(status().isOk())
                .andExpect(view().name("roi-evidence-admin"))
                .andExpect(model().attributeExists("sources", "claims", "pendingClaims",
                        "sourceTypes", "reliabilityTiers", "segments", "useCases"));
    }

    @Test
    void list_withFilters_passesSelections() throws Exception {
        when(roiEvidenceService.getAllSources()).thenReturn(List.of());
        when(roiEvidenceService.getAllClaims()).thenReturn(List.of());
        when(roiEvidenceService.getPendingClaims()).thenReturn(List.of());
        when(roiEvidenceService.getDistinctSegments()).thenReturn(List.of());
        when(roiEvidenceService.getDistinctUseCases()).thenReturn(List.of());

        mockMvc.perform(get("/admin/roi-evidence")
                        .param("selectedConfidence", "HIGH")
                        .param("selectedSegment", "provider"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedConfidence", "HIGH"))
                .andExpect(model().attribute("selectedSegment", "provider"));
    }

    @Test
    void addSource_redirectsWithFlash() throws Exception {
        mockMvc.perform(post("/admin/roi-evidence/sources/add")
                        .with(csrf())
                        .param("name", "Test Source")
                        .param("url", "https://test.com")
                        .param("sourceType", "SURVEY")
                        .param("reliabilityTier", "TIER_3")
                        .param("cadence", "annual"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/roi-evidence"))
                .andExpect(flash().attributeExists("successMsg"));
    }

    @Test
    void deleteSource_redirectsWithFlash() throws Exception {
        mockMvc.perform(post("/admin/roi-evidence/sources/S01/delete")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/roi-evidence"));
        verify(roiEvidenceService).deleteSource("S01");
    }

    @Test
    void addClaim_redirectsWithFlash() throws Exception {
        mockMvc.perform(post("/admin/roi-evidence/claims/add")
                        .with(csrf())
                        .param("sourceId", "S01")
                        .param("statement", "ROI is 3.5x")
                        .param("measurementType", "REALIZED")
                        .param("confidence", "HIGH"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/roi-evidence"))
                .andExpect(flash().attributeExists("successMsg"));
    }

    @Test
    void approveClaim_delegatesToService() throws Exception {
        mockMvc.perform(post("/admin/roi-evidence/claims/C01/approve")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/roi-evidence"));
        verify(roiEvidenceService).approveClaim("C01");
    }

    @Test
    void rejectClaim_delegatesToService() throws Exception {
        mockMvc.perform(post("/admin/roi-evidence/claims/C01/reject")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/roi-evidence"));
        verify(roiEvidenceService).rejectClaim("C01");
    }

    @Test
    void unauthenticated_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/admin/roi-evidence")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(status().is3xxRedirection());
    }

    private RoiClaim buildClaim(String claimId, ReviewStatus status) {
        return new RoiClaim(claimId, "S01", "ROI is 3.5x",
                "roi_multiple", new BigDecimal("3.5"), "x",
                RoiMeasurementType.REALIZED, "provider", "general",
                226, "2026", true, ConfidenceLevel.HIGH, EvidenceType.SURVEY,
                null, null, null, status, NOW, NOW);
    }
}
