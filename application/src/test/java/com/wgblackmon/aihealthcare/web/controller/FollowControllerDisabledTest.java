package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.port.inbound.BrowseCompaniesUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.service.FollowService;
import com.wgblackmon.aihealthcare.domain.service.FormTimeTrap;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests that {@code POST /follow} answers 404 while the feature switch is off (the default).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@Import(SecurityConfig.class)
@WebMvcTest(FollowController.class)
class FollowControllerDisabledTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private FollowService followService;
    @MockitoBean private BrowseCompaniesUseCase browseCompaniesUseCase;
    @MockitoBean private ApiKeyPort apiKeyPort;
    @MockitoBean private FormTimeTrap formTimeTrap;

    @Test
    void follow_whenSwitchedOff_isNotFoundAndSendsNothing() throws Exception {
        mockMvc.perform(post("/follow").with(csrf()).param("email", "a@b.com").param("slug", "acme"))
                .andExpect(status().isNotFound());
        verify(followService, never()).requestFollow(any(), any(), any());
    }
}
