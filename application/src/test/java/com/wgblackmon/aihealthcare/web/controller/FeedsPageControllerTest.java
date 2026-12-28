package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AppUser;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.AppUserPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for {@link FeedsPageController}: Subscriber-level access, login required.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Import(SecurityConfig.class)
@WebMvcTest(FeedsPageController.class)
class FeedsPageControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ApiKeyPort apiKeyPort;
    @MockitoBean
    private AppUserPort appUserPort;
    @MockitoBean
    private com.wgblackmon.aihealthcare.domain.port.outbound.FeedTokenPort feedTokenPort;

    @BeforeEach
    void users() {
        when(appUserPort.findByEmail("sub@test.com")).thenReturn(Optional.of(
                new AppUser("sub@test.com", "h", "Sub", "USER", true, SubscriptionTier.SUBSCRIBER, null)));
        when(appUserPort.findByEmail("free@test.com")).thenReturn(Optional.of(
                new AppUser("free@test.com", "h", "Free", "USER", true, SubscriptionTier.FREE, null)));
    }

    @Test
    void subscriberSeesThreeFeeds() throws Exception {
        mockMvc.perform(get("/feeds").with(user("sub@test.com")))
                .andExpect(status().isOk())
                .andExpect(view().name("feeds"))
                .andExpect(model().attributeExists("feeds"));
    }

    @Test
    void freeTierIsSentToPricing() throws Exception {
        mockMvc.perform(get("/feeds").with(user("free@test.com")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/pricing"));
    }

    @Test
    void anonymousIsSentToLogin() throws Exception {
        mockMvc.perform(get("/feeds")).andExpect(status().is3xxRedirection());
    }

    @Test
    void createTokenShowsItOnceAndStoresOnlyTheHash() throws Exception {
        String body = mockMvc.perform(post("/feeds/token").with(user("sub@test.com")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("feeds"))
                .andExpect(model().attributeExists("newToken"))
                .andReturn().getResponse().getContentAsString();

        org.mockito.ArgumentCaptor<String> hash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(feedTokenPort).replace(org.mockito.ArgumentMatchers.eq("sub@test.com"), hash.capture());
        org.assertj.core.api.Assertions.assertThat(hash.getValue()).hasSize(64);
        org.assertj.core.api.Assertions.assertThat(body).contains("?token=").doesNotContain(hash.getValue());
    }

    @Test
    void createTokenNeedsCsrf() throws Exception {
        mockMvc.perform(post("/feeds/token").with(user("sub@test.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void freeTierCannotCreateToken() throws Exception {
        mockMvc.perform(post("/feeds/token").with(user("free@test.com")).with(csrf()))
                .andExpect(redirectedUrl("/pricing"));
        org.mockito.Mockito.verify(feedTokenPort, org.mockito.Mockito.never()).replace(anyString(), anyString());
    }

    @Test
    void revokeRemovesTheToken() throws Exception {
        mockMvc.perform(post("/feeds/token/revoke").with(user("sub@test.com")).with(csrf()))
                .andExpect(redirectedUrl("/feeds"));
        verify(feedTokenPort).revoke("sub@test.com");
    }
}
