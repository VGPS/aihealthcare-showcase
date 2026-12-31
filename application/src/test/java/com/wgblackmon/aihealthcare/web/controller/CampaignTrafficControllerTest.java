package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.CampaignHitCount;
import com.wgblackmon.aihealthcare.domain.model.CampaignTrafficReport;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.service.CampaignTrafficService;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for {@link CampaignTrafficController}.
 *
 * <p>The service is mocked. Tests verify routing, the page rendering both the empty state and a
 * populated table, the days parameter reaching the service, and that a non-admin is refused.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Import(SecurityConfig.class)
@WithMockUser(username = "admin@test.com", roles = "ADMIN")
@WebMvcTest(CampaignTrafficController.class)
class CampaignTrafficControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private CampaignTrafficService service;

    private CampaignTrafficReport empty(int days) {
        return new CampaignTrafficReport(days, List.of("2026-12-31"), Map.of(), List.of(), 0);
    }

    @Test
    void get_emptyReport_rendersEmptyStateHeaderAndFooter() throws Exception {
        when(service.report(30)).thenReturn(empty(30));

        mockMvc.perform(get("/admin/campaign-traffic"))
                .andExpect(status().isOk())
                .andExpect(view().name("campaign-traffic"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("How to use this page")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No tagged visits in this window yet")));
    }

    @Test
    void get_withRows_rendersTableAndTotal() throws Exception {
        CampaignHitCount row = new CampaignHitCount(LocalDate.of(2026, 12, 31), "/liability", "linkedin", "post-a", 3);
        CampaignTrafficReport report = new CampaignTrafficReport(
                7, List.of("2026-12-31"), Map.of("/liability", List.of(3L)), List.of(row), 3);
        when(service.report(7)).thenReturn(report);

        mockMvc.perform(get("/admin/campaign-traffic").param("days", "7"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("report", report))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("post-a")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/liability")));
        verify(service).report(7);
    }

    @Test
    @WithMockUser(username = "user@test.com", roles = "USER")
    void get_nonAdmin_isForbidden() throws Exception {
        mockMvc.perform(get("/admin/campaign-traffic"))
                .andExpect(status().isForbidden());
    }
}
