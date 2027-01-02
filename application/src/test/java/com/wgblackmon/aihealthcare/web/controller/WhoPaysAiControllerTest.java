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
 * MockMvc slice tests for the public {@link WhoPaysAiController}.
 *
 * <p>The route is permitAll(), so no authentication is needed. The tests check that the page
 * renders, keeps its not-advice disclaimer and checked date, keeps each source link, and keeps the
 * labels that mark secondhand and unconfirmed items, so a template edit cannot silently drop them.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-02
 * @updated 2027-01-02
 */
@Import(SecurityConfig.class)
@WebMvcTest(WhoPaysAiController.class)
class WhoPaysAiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @Test
    void get_page_isPublicAndRendersView() throws Exception {
        mockMvc.perform(get("/who-pays-ai"))
               .andExpect(status().isOk())
               .andExpect(view().name("who-pays-ai"))
               .andExpect(model().attributeExists("pageDescription"));
    }

    @Test
    void get_page_showsDisclaimerAndCheckedDate() throws Exception {
        mockMvc.perform(get("/who-pays-ai"))
               .andExpect(content().string(containsString("This is a reference, not advice.")))
               .andExpect(content().string(containsString("Sources last checked January 2, 2027")));
    }

    @Test
    void get_page_keepsSourceLinks() throws Exception {
        mockMvc.perform(get("/who-pays-ai"))
               .andExpect(content().string(containsString("https://www.cavalierdaily.com/article/2026/12/uva-health-continues-to-implement-ai-tools-as-usage-based-pricing-models-evolve")))
               .andExpect(content().string(containsString("https://hitdoc.substack.com/p/epics-ai-bill-could-be-10-or-10k")))
               .andExpect(content().string(containsString("https://healthsystemcio.com/2026/09/30/ai-token-cost-governance/")));
    }

    @Test
    void get_page_keepsSecondhandAndUnconfirmedLabels() throws Exception {
        mockMvc.perform(get("/who-pays-ai"))
               .andExpect(content().string(containsString("Secondhand: the Becker's original was not readable")))
               .andExpect(content().string(containsString("Patients can drive usage too (unconfirmed)")))
               .andExpect(content().string(containsString("It is not an average.")))
               .andExpect(content().string(containsString("This is a gap in the search, not evidence that none exists.")))
               .andExpect(content().string(containsString("Epic's customer-only documentation was not checked.")))
               .andExpect(content().string(containsString("does not mention generative AI or tokens")))
               .andExpect(content().string(containsString("does not prove it.")));
    }

    @Test
    void get_page_keepsBillingCodesAndCaveats() throws Exception {
        mockMvc.perform(get("/who-pays-ai"))
               .andExpect(content().string(containsString("0510U")))
               .andExpect(content().string(containsString("1063T and 1064T")))
               .andExpect(content().string(containsString("The exact list was not confirmed.")))
               .andExpect(content().string(containsString("No separate scribe code was found.")))
               .andExpect(content().string(containsString("Unverified: this comes from vendor and billing-company blogs")));
    }

    @Test
    void get_page_keepsTokenFigures() throws Exception {
        mockMvc.perform(get("/who-pays-ai"))
               .andExpect(content().string(containsString("250,000 input tokens")))
               .andExpect(content().string(containsString("20,000")))
               .andExpect(content().string(containsString("/claims/methodology")));
    }
}
