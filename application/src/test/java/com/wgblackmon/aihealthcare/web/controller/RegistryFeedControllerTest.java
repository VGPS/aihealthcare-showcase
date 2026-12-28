package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.HarmType;
import com.wgblackmon.aihealthcare.domain.model.IncidentStatus;
import com.wgblackmon.aihealthcare.domain.model.IncidentType;
import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.LiabilityIncidentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
import com.wgblackmon.aihealthcare.domain.service.RegistryFeedService;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import com.wgblackmon.aihealthcare.infrastructure.feed.RomeAtomFeedWriter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc slice tests for {@link RegistryFeedController} (RSS-1): Subscriber access, content type,
 * cache headers and 304 handling.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Import({SecurityConfig.class, RomeAtomFeedWriter.class, RegistryFeedControllerTest.Config.class})
@WebMvcTest(RegistryFeedController.class)
class RegistryFeedControllerTest {

    @TestConfiguration
    static class Config {
        @Bean
        RegistryFeedService registryFeedService(LiabilityIncidentPort l, PayerLitigationPort p,
                                                WorkforceDisplacementPort w) {
            return new RegistryFeedService(l, p, w, "https://example.test");
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;
    @MockitoBean
    private TierResolver tierResolver;
    @MockitoBean
    private com.wgblackmon.aihealthcare.domain.port.outbound.FeedTokenPort feedTokenPort;
    @MockitoBean
    private LiabilityIncidentPort liability;
    @MockitoBean
    private PayerLitigationPort payer;
    @MockitoBean
    private WorkforceDisplacementPort workforce;

    @org.junit.jupiter.api.BeforeEach
    void subscriberAccess() {
        when(tierResolver.hasFullAccess(any())).thenReturn(true);
    }

    private void stubOne() {
        Instant t = Instant.parse("2026-12-10T00:00:00Z");
        when(liability.findAll()).thenReturn(List.of(new LiabilityIncident("a", IncidentType.LAWSUIT,
                HarmType.OTHER, IncidentStatus.FILED, "Title", null, "Def", null, null, null, null, null, null,
                null, null, t, t, null, null)));
    }

    @Test
    void feedIsAtomWithCacheHeadersForSubscriber() throws Exception {
        stubOne();

        mockMvc.perform(get("/feed/liability.xml").with(user("sub@test.com")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/atom+xml"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("max-age=600")))
                .andExpect(header().exists("ETag"))
                .andExpect(header().exists("Last-Modified"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<title>Title</title>")));
    }

    @Test
    void matchingEtagGives304() throws Exception {
        stubOne();
        MvcResult first = mockMvc.perform(get("/feed/liability.xml").with(user("sub@test.com"))).andReturn();
        String etag = first.getResponse().getHeader(HttpHeaders.ETAG);

        mockMvc.perform(get("/feed/liability.xml").with(user("sub@test.com")).header(HttpHeaders.IF_NONE_MATCH, etag))
                .andExpect(status().isNotModified());
        assertThat(etag).isNotBlank();
    }

    @Test
    void otherTwoFeedsAreServed() throws Exception {
        mockMvc.perform(get("/feed/payer-litigation.xml").with(user("sub@test.com"))).andExpect(status().isOk());
        mockMvc.perform(get("/feed/workforce-displacement.xml").with(user("sub@test.com"))).andExpect(status().isOk());
    }

    @Test
    void anonymousWithoutTokenGets401() throws Exception {
        mockMvc.perform(get("/feed/liability.xml")).andExpect(status().isUnauthorized());
    }

    @Test
    void validTokenWorksWithoutSignIn() throws Exception {
        stubOne();
        String hash = com.wgblackmon.aihealthcare.domain.service.FeedTokenService.hash("good-token");
        when(feedTokenPort.findEmailByTokenHash(hash)).thenReturn(java.util.Optional.of("holder@test.com"));
        when(tierResolver.hasFullAccessByEmail("holder@test.com")).thenReturn(true);

        mockMvc.perform(get("/feed/liability.xml").param("token", "good-token"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("private")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<title>Title</title>")));
    }

    @Test
    void unknownTokenGets403() throws Exception {
        when(feedTokenPort.findEmailByTokenHash(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(java.util.Optional.empty());

        mockMvc.perform(get("/feed/liability.xml").param("token", "nope"))
                .andExpect(status().isForbidden());
    }

    @Test
    void tokenWhoseOwnerLostAccessGets403() throws Exception {
        String hash = com.wgblackmon.aihealthcare.domain.service.FeedTokenService.hash("old-token");
        when(feedTokenPort.findEmailByTokenHash(hash)).thenReturn(java.util.Optional.of("lapsed@test.com"));
        when(tierResolver.hasFullAccessByEmail("lapsed@test.com")).thenReturn(false);

        mockMvc.perform(get("/feed/liability.xml").param("token", "old-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void freeTierGets403() throws Exception {
        when(tierResolver.hasFullAccess(any())).thenReturn(false);

        mockMvc.perform(get("/feed/liability.xml").with(user("free@test.com")))
                .andExpect(status().isForbidden());
    }
}
