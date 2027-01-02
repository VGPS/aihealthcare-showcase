package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for the public {@link PatientGuideController}.
 *
 * <p>The route is permitAll(), so no authentication is needed. The tests check that the page
 * renders, carries its not-advice disclaimer, and keeps the official reporting links and the
 * links into the live registries, so a template edit cannot silently drop them.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-02
 * @updated 2027-01-02
 */
@Import(SecurityConfig.class)
@WebMvcTest(PatientGuideController.class)
class PatientGuideControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @Test
    void get_guide_isPublicAndRendersView() throws Exception {
        mockMvc.perform(get("/patient-guide"))
               .andExpect(status().isOk())
               .andExpect(view().name("patient-guide"))
               .andExpect(model().attributeExists("pageDescription"));
    }

    @Test
    void get_guide_showsDisclaimerAndCheckedDates() throws Exception {
        mockMvc.perform(get("/patient-guide"))
               .andExpect(content().string(containsString("This is a reference, not advice.")))
               .andExpect(content().string(containsString("Laws last checked December 26, 2026")))
               .andExpect(content().string(containsString("Reporting channels last checked January 2, 2027")));
    }

    @Test
    void get_guide_keepsOfficialReportingChannels() throws Exception {
        mockMvc.perform(get("/patient-guide"))
               .andExpect(content().string(containsString("https://www.accessdata.fda.gov/scripts/medwatch/")))
               .andExpect(content().string(containsString("https://www.hhs.gov/hipaa/filing-a-complaint/complaint-process/index.html")))
               .andExpect(content().string(containsString("https://oci.georgia.gov/file-consumer-insurance-complaint")))
               .andExpect(content().string(containsString("https://insurance.utah.gov/complaints/")))
               .andExpect(content().string(containsString("https://aldoi.gov/consumers/filecomplaint.aspx")))
               .andExpect(content().string(containsString("https://doi.colorado.gov/for-consumers/file-a-complaint")))
               .andExpect(content().string(containsString("https://justice.oregon.gov/consumercomplaints/")))
               .andExpect(content().string(containsString("https://www.atg.wa.gov/file-complaint")))
               .andExpect(content().string(containsString("https://riag.ri.gov/forms/consumer-complaint")))
               .andExpect(content().string(containsString("https://coag.gov/file-complaint/")));
    }

    @Test
    void get_guide_linksToLiveRegistries() throws Exception {
        mockMvc.perform(get("/patient-guide"))
               .andExpect(content().string(containsString("/legislation")))
               .andExpect(content().string(containsString("/liability")))
               .andExpect(content().string(containsString("/payer-litigation")))
               .andExpect(content().string(containsString("/claims/methodology")));
    }
}
