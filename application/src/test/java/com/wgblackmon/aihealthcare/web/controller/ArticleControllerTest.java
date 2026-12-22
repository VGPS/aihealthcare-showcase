package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SubscriberPort;
import com.wgblackmon.aihealthcare.domain.service.TierGatingService;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc slice tests for {@link ArticleController}.
 *
 * <p>Covers {@code GET /api/v1/articles} with archive depth gating based on
 * the authenticated {@link java.security.Principal} resolved by
 * {@link TierResolver}.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-05-30
 * @updated 2026-12-21 — tier is resolved from the authenticated Principal, not
 *          a client-supplied X-Subscriber-Email header (header let any caller
 *          claim another subscriber's tier); tests updated accordingly
 */
@Import(SecurityConfig.class)
@WithMockUser
@WebMvcTest(ArticleController.class)
class ArticleControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private ArticleIngestionPort ingestionPort;

    @MockitoBean
    private SubscriberPort subscriberPort;

    @MockitoBean
    private TierGatingService tierGatingService;

    @MockitoBean
    private TierResolver tierResolver;

    private NewsArticle sampleArticle(String id, String title) {
        return new NewsArticle(
                id, title, URI.create("https://example.com/" + id),
                "body", "AI Healthcare", "Author",
                1L, "PubMed", "ACADEMIC", 0.9, Instant.now());
    }

    @Test
    void listArticles_freeTier_usesArchiveLimit() throws Exception {
        when(tierResolver.resolveTier(any(java.security.Principal.class))).thenReturn(SubscriptionTier.FREE);
        when(tierGatingService.archiveDaysFor(SubscriptionTier.FREE)).thenReturn(7);
        when(ingestionPort.fetchByTopicWithArchiveLimit(eq("AI Healthcare"), eq(7)))
                .thenReturn(List.of(sampleArticle("a1", "Article 1")));

        mockMvc.perform(get("/api/v1/articles").param("topic", "AI Healthcare"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Article 1"));

        verify(ingestionPort).fetchByTopicWithArchiveLimit("AI Healthcare", 7);
    }

    @Test
    void listArticles_subscriberTier_usesUnlimitedArchive() throws Exception {
        when(tierResolver.resolveTier(any(java.security.Principal.class))).thenReturn(SubscriptionTier.SUBSCRIBER);
        when(tierGatingService.archiveDaysFor(SubscriptionTier.SUBSCRIBER)).thenReturn(0);
        when(ingestionPort.fetchArticles(eq("AI Healthcare"), eq(20)))
                .thenReturn(List.of(sampleArticle("a1", "All Articles")));

        mockMvc.perform(get("/api/v1/articles").param("topic", "AI Healthcare"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        verify(ingestionPort).fetchArticles("AI Healthcare", 20);
    }

    @Test
    void listArticles_freeTier_respectsLimitParam() throws Exception {
        when(tierResolver.resolveTier(any(java.security.Principal.class))).thenReturn(SubscriptionTier.FREE);
        when(tierGatingService.archiveDaysFor(SubscriptionTier.FREE)).thenReturn(7);
        when(ingestionPort.fetchByTopicWithArchiveLimit(eq("AI Healthcare"), eq(7)))
                .thenReturn(List.of(
                        sampleArticle("a1", "Article 1"),
                        sampleArticle("a2", "Article 2"),
                        sampleArticle("a3", "Article 3")));

        mockMvc.perform(get("/api/v1/articles")
                        .param("topic", "AI Healthcare")
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void listArticles_headerIsIgnored_tierComesFromPrincipalOnly() throws Exception {
        // Regression test for the 2026-12-21 fix: a caller cannot widen their own
        // archive access by sending an X-Subscriber-Email header naming a
        // higher-tier subscriber. The header must have no effect at all.
        when(tierResolver.resolveTier(any(java.security.Principal.class))).thenReturn(SubscriptionTier.FREE);
        when(tierGatingService.archiveDaysFor(SubscriptionTier.FREE)).thenReturn(7);
        when(ingestionPort.fetchByTopicWithArchiveLimit(eq("AI Healthcare"), eq(7)))
                .thenReturn(List.of(sampleArticle("a1", "Article 1")));

        mockMvc.perform(get("/api/v1/articles")
                        .param("topic", "AI Healthcare")
                        .header("X-Subscriber-Email", "some-other-subscriber@test.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Still called with the FREE-tier archive window, never the unlimited one
        verify(ingestionPort).fetchByTopicWithArchiveLimit("AI Healthcare", 7);
        verify(ingestionPort, org.mockito.Mockito.never()).fetchArticles(any(), org.mockito.ArgumentMatchers.anyInt());
    }
}
