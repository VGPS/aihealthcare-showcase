package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.inbound.TrackFrontierClaimsUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc tests for {@link ClaimTrackerRestController}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-10-05
 * @updated 2026-11-29
 */
@WebMvcTest(ClaimTrackerRestController.class)
class ClaimTrackerRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TrackFrontierClaimsUseCase claimsUseCase;

    @MockitoBean
    private ArticleIngestionPort ingestionPort;

    @MockitoBean
    private NewsArticleRepository articleRepository;

    private static final Instant NOW = Instant.parse("2026-10-05T12:00:00Z");

    @Test
    @WithMockUser
    void getAll_returns200WithClaimsList() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of(buildClaim("id-1", "OpenAI")));

        mockMvc.perform(get("/api/v1/claims"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].company").value("OpenAI"));
    }

    @Test
    @WithMockUser
    void getAll_companyParam_filtersResults() throws Exception {
        when(claimsUseCase.getByCompany("Meta")).thenReturn(List.of(buildClaim("id-2", "Meta")));

        mockMvc.perform(get("/api/v1/claims").param("company", "Meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].company").value("Meta"));
    }

    @Test
    @WithMockUser
    void getById_existingId_returns200() throws Exception {
        when(claimsUseCase.getById("id-1")).thenReturn(Optional.of(buildClaim("id-1", "Google")));

        mockMvc.perform(get("/api/v1/claims/id-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimId").value("id-1"));
    }

    @Test
    @WithMockUser
    void getById_missingId_returns404() throws Exception {
        when(claimsUseCase.getById("missing")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/claims/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void getAll_emptyResults_returns200EmptyArray() throws Exception {
        when(claimsUseCase.getAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/claims"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @WithMockUser
    void detect_noDaysParam_defaultsToOneDayWindow() throws Exception {
        when(ingestionPort.fetchRecentArticles(1)).thenReturn(List.of());
        when(claimsUseCase.detectClaims(any())).thenReturn(List.of());

        mockMvc.perform(post("/api/v1/claims/detect").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(ingestionPort).fetchRecentArticles(1);
    }

    @Test
    @WithMockUser
    void detect_daysParam_usesBackfillWindow() throws Exception {
        when(ingestionPort.fetchRecentArticles(190)).thenReturn(List.of());
        when(claimsUseCase.detectClaims(any())).thenReturn(List.of(buildClaim("id-3", "NVIDIA")));

        mockMvc.perform(post("/api/v1/claims/detect").with(csrf()).param("days", "190"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].company").value("NVIDIA"));

        verify(ingestionPort).fetchRecentArticles(eq(190));
    }

    @Test
    @WithMockUser
    void detect_titleMatchParam_scopesArticlesByCompanyKeyword() throws Exception {
        NewsArticle openAiArticle = buildArticle("art-openai", "OpenAI launches new health tool");
        NewsArticle oracleArticle = buildArticle("art-oracle", "Oracle Health expands EHR suite");
        NewsArticle unrelatedArticle = buildArticle("art-academic", "A systematic review of ultrasound imaging");

        when(ingestionPort.fetchRecentArticles(190))
                .thenReturn(List.of(openAiArticle, oracleArticle, unrelatedArticle));
        when(claimsUseCase.detectClaims(any())).thenReturn(List.of());

        mockMvc.perform(post("/api/v1/claims/detect").with(csrf())
                        .param("days", "190")
                        .param("titleMatch", "openai, oracle health"))
                .andExpect(status().isOk());

        ArgumentCaptor<List<NewsArticle>> captor = ArgumentCaptor.forClass(List.class);
        verify(claimsUseCase).detectClaims(captor.capture());
        assertThat(captor.getValue()).containsExactly(openAiArticle, oracleArticle);
    }

    private NewsArticle buildArticle(String id, String title) {
        return new NewsArticle(id, title, URI.create("https://example.com/" + id),
                "Body text", "Topic", null, null, null, null, 0.5, null);
    }

    private FrontierClaim buildClaim(String id, String company) {
        return new FrontierClaim(id, company, "Claim text here.",
                null, "https://example.com", "Source",
                ClaimType.CAPABILITY_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "No evidence cited.", null, null, null, "art-1", NOW, null,
                null, null, null);
    }
}
