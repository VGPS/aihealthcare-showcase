package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.FdaAiDevicePort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for {@link FdaAiDevicePublicController} (FDA-1): the pages are public
 * (no login), filters narrow the list, an unknown submission number is a 404, and the FDA
 * record link is built per pathway.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Import(SecurityConfig.class)
@WebMvcTest(FdaAiDevicePublicController.class)
class FdaAiDevicePublicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private FdaAiDevicePort devicePort;

    @MockitoBean
    private HealthcareAiCompanyPort companyPort;

    private static FdaAiDevice dev(String number, String company, String panel) {
        return new FdaAiDevice(number, "Device " + number, company, LocalDate.of(2026, 9, 30),
                panel, "QYE", Instant.parse("2026-12-28T06:30:00Z"));
    }

    @Test
    void listIsPublicAndRendersModel() throws Exception {
        when(devicePort.findAll()).thenReturn(List.of(dev("K1", "Acme", "Radiology"), dev("DEN2", "Beta", "Neurology")));

        mockMvc.perform(get("/fda-ai"))
               .andExpect(status().isOk())
               .andExpect(view().name("fda-ai-devices"))
               .andExpect(model().attribute("totalCount", 2))
               .andExpect(model().attribute("totalMatches", 2))
               .andExpect(model().attribute("sort", "newest"));
    }

    @Test
    void panelFilterNarrowsResults() throws Exception {
        when(devicePort.findAll()).thenReturn(List.of(dev("K1", "Acme", "Radiology"), dev("DEN2", "Beta", "Neurology")));

        mockMvc.perform(get("/fda-ai").param("panel", "Neurology"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("totalMatches", 1))
               .andExpect(model().attribute("activePanel", "Neurology"));
    }

    @Test
    void detailShowsDeviceWithFdaRecordLink() throws Exception {
        when(devicePort.findBySubmissionNumber("K254302")).thenReturn(Optional.of(dev("K254302", "Acme", "Radiology")));
        when(companyPort.findBySlug("acme")).thenReturn(Optional.empty());

        mockMvc.perform(get("/fda-ai/K254302"))
               .andExpect(status().isOk())
               .andExpect(view().name("fda-ai-device-detail"))
               .andExpect(model().attribute("lastSeen", "2026-12-28"))
               .andExpect(model().attributeExists("fdaRecordUrl"))
               .andExpect(model().attribute("directorySlug", (Object) null));
    }

    @Test
    void unknownSubmissionNumberIs404() throws Exception {
        when(devicePort.findBySubmissionNumber("NOPE")).thenReturn(Optional.empty());

        mockMvc.perform(get("/fda-ai/NOPE")).andExpect(status().isNotFound());
    }

    @Test
    void fdaRecordUrlDependsOnPathway() {
        assertThat(FdaAiDevicePublicController.fdaRecordUrl(dev("K1", "a", null))).contains("cfpmn/pmn.cfm?ID=K1");
        assertThat(FdaAiDevicePublicController.fdaRecordUrl(dev("DEN2", "a", null))).contains("denovo.cfm?ID=DEN2");
        assertThat(FdaAiDevicePublicController.fdaRecordUrl(dev("P3", "a", null))).contains("cfpma/pma.cfm?ID=P3");
        assertThat(FdaAiDevicePublicController.fdaRecordUrl(dev("X9", "a", null))).isNull();
    }
}
