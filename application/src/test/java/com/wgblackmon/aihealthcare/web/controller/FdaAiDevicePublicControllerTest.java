package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.Fda510kDetail;
import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.Fda510kDetailPort;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for {@link FdaAiDevicePublicController} (FDA-1): the pages are Subscriber-level
 * (Subscriber+, login required), filters narrow the list, an unknown submission number is a 404, and the FDA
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
    private com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort appUserPort;

    private static final String SUB = "sub@test.com";

    @org.junit.jupiter.api.BeforeEach
    void subscriberUser() {
        when(appUserPort.findByEmail(SUB)).thenReturn(java.util.Optional.of(new com.wgblackmon.aihealthcare.domain.model.AppUser(
                SUB, "h", "Sub", "USER", true, com.wgblackmon.aihealthcare.domain.model.SubscriptionTier.SUBSCRIBER, null)));
        when(appUserPort.findByEmail("free@test.com")).thenReturn(java.util.Optional.of(new com.wgblackmon.aihealthcare.domain.model.AppUser(
                "free@test.com", "h", "Free", "USER", true, com.wgblackmon.aihealthcare.domain.model.SubscriptionTier.FREE, null)));
    }

    @MockitoBean
    private FdaAiDevicePort devicePort;

    @MockitoBean
    private Fda510kDetailPort detailPort;

    @MockitoBean
    private HealthcareAiCompanyPort companyPort;

    private static FdaAiDevice dev(String number, String company, String panel) {
        return new FdaAiDevice(number, "Device " + number, company, LocalDate.of(2026, 9, 30),
                panel, "QYE", Instant.parse("2026-12-28T06:30:00Z"));
    }

    @Test
    void listRendersModelForSubscriber() throws Exception {
        when(devicePort.findAll()).thenReturn(List.of(dev("K1", "Acme", "Radiology"), dev("DEN2", "Beta", "Neurology")));

        mockMvc.perform(get("/fda-ai").with(user(SUB)))
               .andExpect(status().isOk())
               .andExpect(view().name("fda-ai-devices"))
               .andExpect(model().attribute("totalCount", 2))
               .andExpect(model().attribute("totalMatches", 2))
               .andExpect(model().attribute("sort", "newest"));
    }

    @Test
    void panelFilterNarrowsResults() throws Exception {
        when(devicePort.findAll()).thenReturn(List.of(dev("K1", "Acme", "Radiology"), dev("DEN2", "Beta", "Neurology")));

        mockMvc.perform(get("/fda-ai").with(user(SUB)).param("panel", "Neurology"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("totalMatches", 1))
               .andExpect(model().attribute("activePanel", "Neurology"));
    }

    @Test
    void detailShowsDeviceWithFdaRecordLink() throws Exception {
        when(devicePort.findBySubmissionNumber("K254302")).thenReturn(Optional.of(dev("K254302", "Acme", "Radiology")));
        when(companyPort.findBySlug("acme")).thenReturn(Optional.empty());

        mockMvc.perform(get("/fda-ai/K254302").with(user(SUB)))
               .andExpect(status().isOk())
               .andExpect(view().name("fda-ai-device-detail"))
               .andExpect(model().attribute("lastSeen", "2026-12-28"))
               .andExpect(model().attributeExists("fdaRecordUrl"))
               .andExpect(model().attribute("directorySlug", (Object) null));
    }

    @Test
    void detailShowsTheFdaRecordSectionWhenALookupIsStored() throws Exception {
        when(devicePort.findBySubmissionNumber("K260140")).thenReturn(Optional.of(dev("K260140", "Aevice", "Anesthesiology")));
        when(detailPort.findByKNumber("K260140")).thenReturn(Optional.of(new Fda510kDetail("K260140",
                "Aevice Health Pte. , Ltd.", "Singapore", null, "SG", LocalDate.of(2026, 1, 20),
                LocalDate.of(2026, 9, 25), "SESE", "Substantially Equivalent", "Traditional", false,
                "Summary", Instant.parse("2026-12-28T12:00:00Z"))));

        String html = mockMvc.perform(get("/fda-ai/K260140").with(user(SUB)))
               .andExpect(status().isOk())
               .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Calendar days to decision", "Substantially Equivalent", "248",
                "https://www.accessdata.fda.gov/cdrh_docs/pdf26/K260140.pdf", "Singapore (SG)");
    }

    @Test
    void detailOmitsTheFdaRecordSectionWhenNoLookupIsStored() throws Exception {
        when(devicePort.findBySubmissionNumber("DEN9")).thenReturn(Optional.of(dev("DEN9", "Acme", "Radiology")));
        when(detailPort.findByKNumber("DEN9")).thenReturn(Optional.empty());

        String html = mockMvc.perform(get("/fda-ai/DEN9").with(user(SUB))).andExpect(status().isOk())
               .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("Calendar days to decision");
    }

    @Test
    void unknownSubmissionNumberIs404() throws Exception {
        when(devicePort.findBySubmissionNumber("NOPE")).thenReturn(Optional.empty());

        mockMvc.perform(get("/fda-ai/NOPE").with(user(SUB))).andExpect(status().isNotFound());
    }

    @Test
    void fdaRecordUrlDependsOnPathway() {
        assertThat(FdaAiDevicePublicController.fdaRecordUrl(dev("K1", "a", null))).contains("cfpmn/pmn.cfm?ID=K1");
        assertThat(FdaAiDevicePublicController.fdaRecordUrl(dev("DEN2", "a", null))).contains("denovo.cfm?ID=DEN2");
        assertThat(FdaAiDevicePublicController.fdaRecordUrl(dev("P3", "a", null))).contains("cfpma/pma.cfm?ID=P3");
        assertThat(FdaAiDevicePublicController.fdaRecordUrl(dev("X9", "a", null))).isNull();
    }

    @Test
    void anonymousIsSentToLogin() throws Exception {
        mockMvc.perform(get("/fda-ai")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/fda-ai/K1")).andExpect(status().is3xxRedirection());
    }

    @Test
    void freeTierIsSentToPricing() throws Exception {
        mockMvc.perform(get("/fda-ai").with(user("free@test.com")))
               .andExpect(status().is3xxRedirection())
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/pricing"));
        mockMvc.perform(get("/fda-ai/K1").with(user("free@test.com")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/pricing"));
    }
}
