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
 * MockMvc slice tests for the public {@link WorkforceDisplacementPublicController}.
 *
 * <p>No authentication required — the route is permitAll(). Verifies that the
 * registry page renders correctly and that PENDING_REVIEW events are excluded
 * from the public view. Mirrors {@code LiabilityControllerTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Import(SecurityConfig.class)
@WebMvcTest(WorkforceDisplacementPublicController.class)
class WorkforceDisplacementPublicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private WorkforceDisplacementPort port;

    private WorkforceDisplacementEvent event(String id, WorkforceEventStatus status) {
        Instant now = Instant.now();
        return new WorkforceDisplacementEvent(id, WorkforceEventType.LAYOFF, status,
                "Test event " + id, "Test Co", null, null, null, null,
                null, "https://example.com/" + id, null, now, now);
    }

    @Test
    void get_registry_returns200WithModelAttributes() throws Exception {
        when(port.findAll()).thenReturn(List.of(
                event("pub-001", WorkforceEventStatus.CONFIRMED),
                event("pub-002", WorkforceEventStatus.ALLEGED)));

        mockMvc.perform(get("/workforce-displacement"))
               .andExpect(status().isOk())
               .andExpect(view().name("workforce-displacement-public"))
               .andExpect(model().attributeExists("events"))
               .andExpect(model().attributeExists("totalCount"))
               .andExpect(model().attributeExists("eventTypes"))
               .andExpect(model().attributeExists("statuses"))
               .andExpect(model().attribute("sort", "dateDesc"));
    }

    @Test
    void get_registry_excludesPendingReviewFromPublicView() throws Exception {
        when(port.findAll()).thenReturn(List.of(
                event("pub-001", WorkforceEventStatus.CONFIRMED),
                event("pending-001", WorkforceEventStatus.PENDING_REVIEW)));

        mockMvc.perform(get("/workforce-displacement"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("totalCount", 1));
    }

    @Test
    void get_registry_withTypeFilter_passesFilterToModel() throws Exception {
        when(port.findAll()).thenReturn(List.of(event("pub-001", WorkforceEventStatus.CONFIRMED)));

        mockMvc.perform(get("/workforce-displacement").param("type", "OFFSHORE"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("activeType", "OFFSHORE"));
    }

    @Test
    void get_registry_noAuth_returns200() throws Exception {
        when(port.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/workforce-displacement"))
               .andExpect(status().isOk());
    }

    @Test
    void get_registry_rendersRegistryFooterWithoutLinkingItself() throws Exception {
        when(port.findAll()).thenReturn(List.of());
        mockMvc.perform(get("/workforce-displacement"))
               .andExpect(status().isOk())
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Related registries")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("href=\"/liability\"")))
               .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                       .string(org.hamcrest.Matchers.containsString("Send a correction or a source")));
    }
}
