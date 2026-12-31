package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.CommitmentEnforcement;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitment;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitmentType;
import com.wgblackmon.aihealthcare.domain.model.SafetyVerification;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SafetyCommitmentPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for the public {@link SafetyCommitmentPublicController}.
 *
 * <p>No authentication is required because the route is permitAll(). Verifies that the page
 * renders, that PENDING_REVIEW drafts never reach the public view, and that filters reach
 * the model. Mirrors {@code WorkforceDisplacementPublicControllerTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Import(SecurityConfig.class)
@WebMvcTest(SafetyCommitmentPublicController.class)
class SafetyCommitmentPublicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private SafetyCommitmentPort port;

    private SafetyCommitment commitment(String id, SafetyVerification verification, LocalDate date) {
        Instant now = Instant.now();
        return new SafetyCommitment(id, SafetyCommitmentType.LIMITS_PROPOSAL, verification,
                CommitmentEnforcement.NONE_STATED, "Test " + id, "Test Lab", date,
                null, null, "https://example.com/" + id, null, now, now);
    }

    @Test
    void get_registry_returns200WithModelAttributes() throws Exception {
        when(port.findAll()).thenReturn(List.of(
                commitment("a", SafetyVerification.SELF_REPORTED, LocalDate.of(2026, 11, 30)),
                commitment("b", SafetyVerification.PARTIALLY_VERIFIED, LocalDate.of(2026, 10, 15))));

        mockMvc.perform(get("/safety-commitments"))
               .andExpect(status().isOk())
               .andExpect(view().name("safety-commitments-public"))
               .andExpect(model().attributeExists("commitments"))
               .andExpect(model().attributeExists("totalCount"))
               .andExpect(model().attributeExists("types"))
               .andExpect(model().attributeExists("verifications"))
               .andExpect(model().attributeExists("enforcements"))
               .andExpect(model().attribute("sort", "dateDesc"));
    }

    @Test
    void get_registry_excludesPendingReviewFromPublicView() throws Exception {
        when(port.findAll()).thenReturn(List.of(
                commitment("pub", SafetyVerification.SELF_REPORTED, null),
                commitment("draft", SafetyVerification.PENDING_REVIEW, null)));

        mockMvc.perform(get("/safety-commitments"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("totalCount", 1));
    }

    @Test
    void get_registry_filtersListOnVerification() throws Exception {
        when(port.findAll()).thenReturn(List.of(
                commitment("self", SafetyVerification.SELF_REPORTED, null),
                commitment("part", SafetyVerification.PARTIALLY_VERIFIED, null)));

        mockMvc.perform(get("/safety-commitments").param("verification", "PARTIALLY_VERIFIED"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("activeVerification", "PARTIALLY_VERIFIED"))
               .andExpect(model().attribute("totalCount", 2))
               .andExpect(model().attribute("commitments",
                       org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    void get_registry_publicVerificationFilterOmitsPendingReview() throws Exception {
        when(port.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/safety-commitments"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("verifications",
                       org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(SafetyVerification.PENDING_REVIEW))));
    }

    @Test
    void get_registry_rendersDedicatedFooterWithRelatedRegistryLinks() throws Exception {
        when(port.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/safety-commitments"))
               .andExpect(status().isOk())
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Related registries")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("href=\"/liability\"")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("href=\"/workforce-displacement\"")));
    }

    @Test
    void get_registry_showsMethodologyAndDisputeProcess() throws Exception {
        when(port.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/safety-commitments"))
               .andExpect(status().isOk())
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("id=\"methodology\"")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("within 5 business days")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Safety%20Commitment%20Dispute")));
    }

    @Test
    void get_registry_noAuth_returns200() throws Exception {
        when(port.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/safety-commitments"))
               .andExpect(status().isOk());
    }
}
