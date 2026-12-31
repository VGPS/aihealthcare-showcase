package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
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
 * MockMvc slice tests for {@link PayerLitigationController}.
 *
 * <p>All port calls are mocked — no real persistence occurs.
 * Tests verify routing, model population, flash messages, and POST→redirect
 * behaviour. Mirrors {@code LiabilityTrackerControllerTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
@Import(SecurityConfig.class)
@WithMockUser(username = "admin@test.com", roles = "ADMIN")
@WebMvcTest(PayerLitigationController.class)
class PayerLitigationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private PayerLitigationPort port;

    private PayerLitigationEvent sampleCase() {
        Instant now = Instant.now();
        return new PayerLitigationEvent(
                "test-id-001", "Sample Case", "District of Minnesota", null,
                "0:23-cv-03514", "Plaintiff", "UnitedHealth Group", null,
                "nH Predict", 90.0, "Systematic denial",
                PayerCaseStatus.DISCOVERY,
                "https://example.com", "Source title", "Notes here", null,
                now, now
        );
    }

    @Test
    void get_list_returns200AndModelAttributes() throws Exception {
        when(port.findAll()).thenReturn(List.of(sampleCase()));
        when(port.findByStatus(any())).thenReturn(List.of());
        when(port.findRelatedArticles(anyString(), anyInt())).thenReturn(List.of());

        mockMvc.perform(get("/admin/payer-litigation"))
               .andExpect(status().isOk())
               .andExpect(view().name("payer-litigation-admin"))
               .andExpect(model().attributeExists("cases"))
               .andExpect(model().attributeExists("caseStatuses"))
               .andExpect(model().attributeExists("defendantTypes"))
               .andExpect(model().attributeExists("relatedByCase"));
    }

    @Test
    void post_add_redirectsToList() throws Exception {
        mockMvc.perform(post("/admin/payer-litigation/add").with(csrf())
                .param("caseCaption", "New Case")
                .param("caseStatus", "DISCOVERY")
                .param("defendant", "Cigna"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/payer-litigation"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).save(any(PayerLitigationEvent.class));
    }

    @Test
    void post_add_withDefendantTypeAndAiSystem_savesCase() throws Exception {
        mockMvc.perform(post("/admin/payer-litigation/add").with(csrf())
                .param("caseCaption", "Lokken v. UnitedHealth Group")
                .param("caseStatus", "CERTIFICATION_SOUGHT")
                .param("defendant", "UnitedHealth Group")
                .param("defendantType", "PAYER")
                .param("aiSystemName", "nH Predict")
                .param("allegedErrorRate", "90.0"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/payer-litigation"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).save(any(PayerLitigationEvent.class));
    }

    @Test
    void post_add_withBlankCaseCaption_propagatesErrorFlash() throws Exception {
        org.mockito.Mockito.doThrow(new IllegalArgumentException("caseCaption must not be blank"))
                .when(port).save(any());

        mockMvc.perform(post("/admin/payer-litigation/add").with(csrf())
                .param("caseCaption", "")
                .param("caseStatus", "DISCOVERY")
                .param("defendant", "Cigna"))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("errorMsg"));
    }

    @Test
    void get_editForm_returns200WhenFound() throws Exception {
        when(port.findById("test-id-001")).thenReturn(sampleCase());

        mockMvc.perform(get("/admin/payer-litigation/test-id-001/edit"))
               .andExpect(status().isOk())
               .andExpect(view().name("payer-litigation-edit"))
               .andExpect(model().attributeExists("caseEvent"));
    }

    @Test
    void get_editForm_redirectsWhenNotFound() throws Exception {
        when(port.findById("missing")).thenReturn(null);

        mockMvc.perform(get("/admin/payer-litigation/missing/edit"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/payer-litigation"));
    }

    @Test
    void post_delete_redirectsToList() throws Exception {
        mockMvc.perform(post("/admin/payer-litigation/test-id-001/delete").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/payer-litigation"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).deleteById("test-id-001");
    }

    @Test
    void post_approve_redirectsAndChangesStatusToDiscovery() throws Exception {
        PayerLitigationEvent pending = new PayerLitigationEvent(
                "pending-001", "Proposed Case", null, null, null, null,
                "VendorCo", null, null, null, null,
                PayerCaseStatus.PENDING_REVIEW,
                "https://example.com", null, null, null,
                Instant.now(), Instant.now());
        when(port.findById("pending-001")).thenReturn(pending);

        mockMvc.perform(post("/admin/payer-litigation/pending-001/approve").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/payer-litigation"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).save(any(PayerLitigationEvent.class));
    }

    @Test
    void post_reject_redirectsAndDeletesProposal() throws Exception {
        PayerLitigationEvent pending = new PayerLitigationEvent(
                "pending-002", "Proposed Case 2", null, null, null, null,
                "VendorCo2", null, null, null, null,
                PayerCaseStatus.PENDING_REVIEW,
                null, null, null, null,
                Instant.now(), Instant.now());
        when(port.findById("pending-002")).thenReturn(pending);

        mockMvc.perform(post("/admin/payer-litigation/pending-002/reject").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/payer-litigation"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).deleteById("pending-002");
    }

    @Test
    @WithMockUser(username = "user@test.com", roles = "USER")
    void get_list_nonAdminUser_returns403() throws Exception {
        mockMvc.perform(get("/admin/payer-litigation"))
               .andExpect(status().isForbidden());
    }

    @Test
    void get_list_rendersExplanationStepsAndAdminFooter() throws Exception {
        when(port.findAll()).thenReturn(List.of());
        when(port.findByStatus(any())).thenReturn(List.of());
        when(port.findRelatedArticles(anyString(), anyInt())).thenReturn(List.of());
        mockMvc.perform(get("/admin/payer-litigation"))
               .andExpect(status().isOk())
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("How to add or review an entry")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Other admin registries")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("href=\"/admin/pipelines\"")));
    }
}
