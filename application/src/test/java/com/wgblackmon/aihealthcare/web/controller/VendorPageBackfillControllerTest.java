package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.web.VendorPageBackfillService;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.PipelineAsyncRunner;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc slice tests for {@link VendorPageBackfillController}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@Import(SecurityConfig.class)
@WebMvcTest(VendorPageBackfillController.class)
class VendorPageBackfillControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private VendorPageBackfillService backfillService;

    @MockitoBean
    private PipelineAsyncRunner asyncRunner;

    @Test
    @WithMockUser(roles = "ADMIN")
    void post_asAdmin_startsBackfillAndReturns202() throws Exception {
        when(asyncRunner.runAsync(eq("vendor-page-backfill"), org.mockito.ArgumentMatchers.any(Runnable.class)))
                .thenReturn(ResponseEntity.accepted().body(Map.of("started", true, "pipelineId", "vendor-page-backfill")));

        mockMvc.perform(post("/admin/pipelines/vendor-page-backfill").with(csrf()))
               .andExpect(status().isAccepted())
               .andExpect(jsonPath("$.pipelineId").value("vendor-page-backfill"));

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(asyncRunner).runAsync(eq("vendor-page-backfill"), captor.capture());
        captor.getValue().run();
        verify(backfillService).run();
    }

    @Test
    @WithMockUser(roles = "USER")
    void post_asNonAdmin_isForbidden() throws Exception {
        mockMvc.perform(post("/admin/pipelines/vendor-page-backfill").with(csrf()))
               .andExpect(status().isForbidden());
    }
}
