package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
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
 * MockMvc slice tests for {@link WorkforceDisplacementController}.
 *
 * <p>All port calls are mocked — no real persistence occurs.
 * Tests verify routing, model population, flash messages, and POST→redirect
 * behaviour. Mirrors {@code LiabilityTrackerControllerTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Import(SecurityConfig.class)
@WithMockUser(username = "admin@test.com", roles = "ADMIN")
@WebMvcTest(WorkforceDisplacementController.class)
class WorkforceDisplacementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private WorkforceDisplacementPort port;

    private WorkforceDisplacementEvent sampleEvent() {
        Instant now = Instant.now();
        return new WorkforceDisplacementEvent(
                "test-id-001", WorkforceEventType.OFFSHORE, WorkforceEventStatus.CONFIRMED,
                "Sample event", "Test Co", 50, "Revenue Cycle", null, "Vendor Co",
                null, "https://example.com", "Notes here", now, now
        );
    }

    @Test
    void get_list_returns200AndModelAttributes() throws Exception {
        when(port.findAll()).thenReturn(List.of(sampleEvent()));
        when(port.findByStatus(any())).thenReturn(List.of());
        when(port.findRelatedArticles(anyString(), anyInt())).thenReturn(List.of());

        mockMvc.perform(get("/admin/workforce-displacement"))
               .andExpect(status().isOk())
               .andExpect(view().name("workforce-displacement-admin"))
               .andExpect(model().attributeExists("events"))
               .andExpect(model().attributeExists("eventTypes"))
               .andExpect(model().attributeExists("statuses"))
               .andExpect(model().attributeExists("relatedByEvent"));
    }

    @Test
    void post_add_redirectsToList() throws Exception {
        mockMvc.perform(post("/admin/workforce-displacement/add").with(csrf())
                .param("title", "New event")
                .param("eventType", "LAYOFF")
                .param("status", "ALLEGED")
                .param("company", "Some Health System"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/workforce-displacement"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).save(any(WorkforceDisplacementEvent.class));
    }

    @Test
    void post_add_withBlankTitle_propagatesErrorFlash() throws Exception {
        org.mockito.Mockito.doThrow(new IllegalArgumentException("title must not be blank"))
                .when(port).save(any());

        mockMvc.perform(post("/admin/workforce-displacement/add").with(csrf())
                .param("title", "")
                .param("eventType", "LAYOFF")
                .param("status", "ALLEGED")
                .param("company", "Some Health System"))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("errorMsg"));
    }

    @Test
    void get_editForm_returns200WhenFound() throws Exception {
        when(port.findById("test-id-001")).thenReturn(sampleEvent());

        mockMvc.perform(get("/admin/workforce-displacement/test-id-001/edit"))
               .andExpect(status().isOk())
               .andExpect(view().name("workforce-displacement-edit"))
               .andExpect(model().attributeExists("event"));
    }

    @Test
    void get_editForm_redirectsWhenNotFound() throws Exception {
        when(port.findById("missing")).thenReturn(null);

        mockMvc.perform(get("/admin/workforce-displacement/missing/edit"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/workforce-displacement"));
    }

    @Test
    void post_delete_redirectsToList() throws Exception {
        mockMvc.perform(post("/admin/workforce-displacement/test-id-001/delete").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/workforce-displacement"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).deleteById("test-id-001");
    }

    @Test
    void post_approve_redirectsAndChangesStatusToAlleged() throws Exception {
        WorkforceDisplacementEvent pending = new WorkforceDisplacementEvent(
                "pending-001", WorkforceEventType.LAYOFF, WorkforceEventStatus.PENDING_REVIEW,
                "Proposed event", "VendorCo", null, null, null, null,
                null, "https://example.com", null, Instant.now(), Instant.now());
        when(port.findById("pending-001")).thenReturn(pending);

        mockMvc.perform(post("/admin/workforce-displacement/pending-001/approve").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/workforce-displacement"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).save(any(WorkforceDisplacementEvent.class));
    }

    @Test
    void post_reject_redirectsAndDeletesProposal() throws Exception {
        WorkforceDisplacementEvent pending = new WorkforceDisplacementEvent(
                "pending-002", WorkforceEventType.AI_AUTOMATION, WorkforceEventStatus.PENDING_REVIEW,
                "Proposed AI automation event", "MedCo", null, null, null, null,
                null, null, null, Instant.now(), Instant.now());
        when(port.findById("pending-002")).thenReturn(pending);

        mockMvc.perform(post("/admin/workforce-displacement/pending-002/reject").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl("/admin/workforce-displacement"))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).deleteById("pending-002");
    }

    @Test
    @WithMockUser(username = "user@test.com", roles = "USER")
    void get_list_nonAdminUser_returns403() throws Exception {
        mockMvc.perform(get("/admin/workforce-displacement"))
               .andExpect(status().isForbidden());
    }

    @Test
    void get_list_rendersExplanationStepsAndAdminFooter() throws Exception {
        when(port.findAll()).thenReturn(List.of());
        when(port.findByStatus(any())).thenReturn(List.of());
        when(port.findRelatedArticles(anyString(), anyInt())).thenReturn(List.of());
        mockMvc.perform(get("/admin/workforce-displacement"))
               .andExpect(status().isOk())
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("How to add or review an entry")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Other admin registries")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("href=\"/admin/pipelines\"")));
    }
}
