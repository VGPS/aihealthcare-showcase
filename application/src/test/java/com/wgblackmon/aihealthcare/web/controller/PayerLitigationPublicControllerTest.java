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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for the public {@link PayerLitigationPublicController}.
 *
 * <p>No authentication required — the route is permitAll(). Verifies that the
 * registry page renders correctly and that PENDING_REVIEW cases are excluded
 * from the public view. Mirrors {@code LiabilityControllerTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
@Import(SecurityConfig.class)
@WebMvcTest(PayerLitigationPublicController.class)
class PayerLitigationPublicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private PayerLitigationPort port;

    private PayerLitigationEvent caseEvent(String id, PayerCaseStatus status) {
        Instant now = Instant.now();
        return new PayerLitigationEvent(id, "Test Case " + id, null, null, null, null,
                "UnitedHealth Group", null, null, null, null, status,
                "https://example.com/" + id, null, null, null, now, now);
    }

    @Test
    void get_registry_returns200WithModelAttributes() throws Exception {
        when(port.findAll()).thenReturn(List.of(
                caseEvent("pub-001", PayerCaseStatus.DISCOVERY),
                caseEvent("pub-002", PayerCaseStatus.CERTIFICATION_SOUGHT)));

        mockMvc.perform(get("/payer-litigation"))
               .andExpect(status().isOk())
               .andExpect(view().name("payer-litigation-public"))
               .andExpect(model().attributeExists("cases"))
               .andExpect(model().attributeExists("totalCount"))
               .andExpect(model().attributeExists("caseStatuses"))
               .andExpect(model().attributeExists("defendantTypes"))
               .andExpect(model().attribute("sort", "dateDesc"));
    }

    @Test
    void get_registry_excludesPendingReviewFromPublicView() throws Exception {
        when(port.findAll()).thenReturn(List.of(
                caseEvent("pub-001", PayerCaseStatus.DISCOVERY),
                caseEvent("pending-001", PayerCaseStatus.PENDING_REVIEW)));

        mockMvc.perform(get("/payer-litigation"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("totalCount", 1));
    }

    @Test
    void get_registry_withStatusFilter_passesFilterToModel() throws Exception {
        when(port.findAll()).thenReturn(List.of(caseEvent("pub-001", PayerCaseStatus.DISCOVERY)));

        mockMvc.perform(get("/payer-litigation").param("status", "DISCOVERY"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("activeStatus", "DISCOVERY"));
    }

    @Test
    void get_registry_noAuth_returns200() throws Exception {
        when(port.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/payer-litigation"))
               .andExpect(status().isOk());
    }

    @Test
    void get_registry_withDefendantTypeFilter_passesFilterToModel() throws Exception {
        when(port.findAll()).thenReturn(List.of(caseEvent("pub-001", PayerCaseStatus.DISCOVERY)));

        mockMvc.perform(get("/payer-litigation").param("defendantType", "PAYER"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("activeDefendantType", "PAYER"));
    }

    @Test
    void get_registry_rendersRegistryFooterWithoutLinkingItself() throws Exception {
        when(port.findAll()).thenReturn(List.of());
        mockMvc.perform(get("/payer-litigation"))
               .andExpect(status().isOk())
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Related registries")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("href=\"/liability\"")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Send a correction or a source")));
    }
}
