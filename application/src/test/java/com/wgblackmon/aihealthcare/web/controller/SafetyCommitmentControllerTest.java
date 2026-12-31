package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.CommitmentEnforcement;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitment;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitmentType;
import com.wgblackmon.aihealthcare.domain.model.SafetyVerification;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SafetyCommitmentPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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
 * MockMvc slice tests for the admin {@link SafetyCommitmentController}.
 *
 * <p>All port calls are mocked. Tests verify routing, model population, flash messages,
 * POST-to-redirect behavior, the rule that approval publishes only as SELF_REPORTED, and
 * that a non-admin user is refused. Mirrors {@code WorkforceDisplacementControllerTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Import(SecurityConfig.class)
@WithMockUser(username = "admin@test.com", roles = "ADMIN")
@WebMvcTest(SafetyCommitmentController.class)
class SafetyCommitmentControllerTest {

    private static final String BASE = "/admin/safety-commitments";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private SafetyCommitmentPort port;

    private SafetyCommitment sample(String id, SafetyVerification verification) {
        Instant now = Instant.now();
        return new SafetyCommitment(id, SafetyCommitmentType.THIRD_PARTY_EVALUATION, verification,
                CommitmentEnforcement.VOLUNTARY, "Sample", "Test Lab", null,
                "Reviewer", "terms", "https://example.com", "notes", now, now);
    }

    @Test
    void get_list_rendersExplanationStepsAndAdminFooter() throws Exception {
        when(port.findAll()).thenReturn(List.of());
        when(port.findByVerification(SafetyVerification.PENDING_REVIEW)).thenReturn(List.of());

        mockMvc.perform(get(BASE))
               .andExpect(status().isOk())
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("How to add or review an entry")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Other admin registries")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("href=\"/admin/pipelines\"")));
    }

    @Test
    void get_list_returns200AndModelAttributes() throws Exception {
        when(port.findAll()).thenReturn(List.of(sample("a", SafetyVerification.SELF_REPORTED)));
        when(port.findByVerification(SafetyVerification.PENDING_REVIEW)).thenReturn(List.of());

        mockMvc.perform(get(BASE))
               .andExpect(status().isOk())
               .andExpect(view().name("safety-commitments-admin"))
               .andExpect(model().attributeExists("commitments"))
               .andExpect(model().attributeExists("pending"))
               .andExpect(model().attributeExists("types"))
               .andExpect(model().attributeExists("verifications"))
               .andExpect(model().attributeExists("enforcements"));
    }

    @Test
    void post_add_redirectsToList() throws Exception {
        mockMvc.perform(post(BASE + "/add").with(csrf())
                .param("title", "New commitment")
                .param("commitmentType", "LIMITS_PROPOSAL")
                .param("verification", "SELF_REPORTED")
                .param("enforcement", "NONE_STATED")
                .param("organization", "Some Lab"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl(BASE))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).save(any(SafetyCommitment.class));
    }

    @Test
    void post_add_withInvalidEnum_setsErrorFlashAndDoesNotSave() throws Exception {
        mockMvc.perform(post(BASE + "/add").with(csrf())
                .param("title", "Bad")
                .param("commitmentType", "NOT_A_TYPE")
                .param("verification", "SELF_REPORTED")
                .param("enforcement", "NONE_STATED")
                .param("organization", "Some Lab"))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("errorMsg"));

        verify(port, never()).save(any());
    }

    @Test
    void post_add_withBlankTitle_setsErrorFlash() throws Exception {
        mockMvc.perform(post(BASE + "/add").with(csrf())
                .param("title", "")
                .param("commitmentType", "LIMITS_PROPOSAL")
                .param("verification", "SELF_REPORTED")
                .param("enforcement", "NONE_STATED")
                .param("organization", "Some Lab"))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("errorMsg"));
    }

    @Test
    void get_editForm_returns200WhenFound() throws Exception {
        when(port.findById("a")).thenReturn(sample("a", SafetyVerification.SELF_REPORTED));

        mockMvc.perform(get(BASE + "/a/edit"))
               .andExpect(status().isOk())
               .andExpect(view().name("safety-commitments-edit"))
               .andExpect(model().attributeExists("commitment"));
    }

    @Test
    void get_editForm_redirectsWhenNotFound() throws Exception {
        when(port.findById("missing")).thenReturn(null);

        mockMvc.perform(get(BASE + "/missing/edit"))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl(BASE));
    }

    @Test
    void post_update_keepsCreatedAtAndSaves() throws Exception {
        SafetyCommitment existing = sample("a", SafetyVerification.SELF_REPORTED);
        when(port.findById("a")).thenReturn(existing);

        mockMvc.perform(post(BASE + "/a/update").with(csrf())
                .param("title", "Edited")
                .param("commitmentType", "THIRD_PARTY_EVALUATION")
                .param("verification", "PARTIALLY_VERIFIED")
                .param("enforcement", "CONTRACTUAL")
                .param("organization", "Test Lab"))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("successMsg"));

        ArgumentCaptor<SafetyCommitment> captor = ArgumentCaptor.forClass(SafetyCommitment.class);
        verify(port).save(captor.capture());
        assertThat(captor.getValue().createdAt()).isEqualTo(existing.createdAt());
        assertThat(captor.getValue().verification()).isEqualTo(SafetyVerification.PARTIALLY_VERIFIED);
    }

    @Test
    void post_delete_redirectsToList() throws Exception {
        mockMvc.perform(post(BASE + "/a/delete").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(redirectedUrl(BASE))
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).deleteById("a");
    }

    @Test
    void post_approve_publishesAsSelfReportedNeverStronger() throws Exception {
        when(port.findById("p")).thenReturn(sample("p", SafetyVerification.PENDING_REVIEW));

        mockMvc.perform(post(BASE + "/p/approve").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("successMsg"));

        ArgumentCaptor<SafetyCommitment> captor = ArgumentCaptor.forClass(SafetyCommitment.class);
        verify(port).save(captor.capture());
        assertThat(captor.getValue().verification()).isEqualTo(SafetyVerification.SELF_REPORTED);
    }

    @Test
    void post_approve_ignoresAlreadyPublishedEntry() throws Exception {
        when(port.findById("a")).thenReturn(sample("a", SafetyVerification.PARTIALLY_VERIFIED));

        mockMvc.perform(post(BASE + "/a/approve").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("errorMsg"));

        verify(port, never()).save(any());
    }

    @Test
    void post_reject_deletesPendingDraft() throws Exception {
        when(port.findById("p")).thenReturn(sample("p", SafetyVerification.PENDING_REVIEW));

        mockMvc.perform(post(BASE + "/p/reject").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("successMsg"));

        verify(port).deleteById("p");
    }

    @Test
    void post_reject_refusesToDeletePublishedEntry() throws Exception {
        when(port.findById("a")).thenReturn(sample("a", SafetyVerification.SELF_REPORTED));

        mockMvc.perform(post(BASE + "/a/reject").with(csrf()))
               .andExpect(status().is3xxRedirection())
               .andExpect(flash().attributeExists("errorMsg"));

        verify(port, never()).deleteById(any());
    }

    @Test
    @WithMockUser(username = "user@test.com", roles = "USER")
    void get_list_nonAdminUser_returns403() throws Exception {
        mockMvc.perform(get(BASE))
               .andExpect(status().isForbidden());
    }
}
