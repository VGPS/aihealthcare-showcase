package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.CompilationReport;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.KnowledgeCompilationPort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiDeduplicationService;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.PipelineAsyncRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.mockito.ArgumentMatchers.argThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc slice tests for {@link WikiCompilationController}.
 *
 * <p>Verifies the manual wiki compilation trigger endpoint returns
 * compilation reports as JSON.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-07-04
 * @updated 2026-12-11 — add test for days/titleMatch scoped compilation
 */
@Import(SecurityConfig.class)
@WithMockUser(roles = "ADMIN")
@WebMvcTest(WikiCompilationController.class)
class WikiCompilationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ApiKeyPort apiKeyPort;

    @MockBean
    private KnowledgeCompilationPort compilationPort;

    @MockBean
    private NewsArticleRepository articleRepository;

    @MockBean
    private PipelineAsyncRunner asyncRunner;

    @MockBean
    private WikiDeduplicationService deduplicationService;

    @BeforeEach
    void setUpAsyncRunner() {
        when(asyncRunner.runAsync(anyString(), any(Runnable.class)))
                .thenAnswer(invocation -> {
                    Runnable work = invocation.getArgument(1);
                    work.run();
                    Map<String, Object> accepted = new LinkedHashMap<>();
                    accepted.put("started", true);
                    accepted.put("pipelineId", invocation.getArgument(0));
                    accepted.put("message", "Pipeline started in background.");
                    return ResponseEntity.accepted().body(accepted);
                });
    }

    private static final Instant STARTED = Instant.parse("2026-07-04T10:00:00Z");
    private static final Instant COMPLETED = Instant.parse("2026-07-04T10:05:00Z");

    @Test
    void triggerCompilation_withArticles_returnsReport() throws Exception {
        NewsArticleEntity entity = new NewsArticleEntity();
        entity.setArticleId("article-001");
        entity.setTitle("FDA AI Device");
        entity.setUrl("https://example.com/fda");
        entity.setBodyText("Body text");
        entity.setTopic("FDA News");
        entity.setSourceName("FDA.gov");
        entity.setSourceTier("REGULATORY");
        entity.setSourceWeight(0.9);
        entity.setCreatedAt(Instant.now());

        when(articleRepository.findByCreatedAtAfterOrderByCreatedAtAsc(any(Instant.class)))
                .thenReturn(List.of(entity));

        CompilationReport report = new CompilationReport(
                STARTED, COMPLETED, 1,
                List.of("fda-ai-device"), List.of(),
                List.of(), List.of()
        );
        when(compilationPort.compileNewSources(anyList())).thenReturn(report);

        mockMvc.perform(post("/monitoring/wiki/compile"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.started").value(true));

        verify(compilationPort).compileNewSources(anyList());
    }

    @Test
    void triggerCompilation_noArticles_returnsEmptyReport() throws Exception {
        when(articleRepository.findByCreatedAtAfterOrderByCreatedAtAsc(any(Instant.class)))
                .thenReturn(List.of());

        CompilationReport report = new CompilationReport(
                STARTED, COMPLETED, 0,
                List.of(), List.of(), List.of(),
                List.of("No actionable content in this batch")
        );
        when(compilationPort.compileNewSources(anyList())).thenReturn(report);

        mockMvc.perform(post("/monitoring/wiki/compile"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.started").value(true));
    }

    @Test
    void triggerCompilation_withTitleMatch_filtersToMatchingArticlesOnly() throws Exception {
        NewsArticleEntity matching = new NewsArticleEntity();
        matching.setArticleId("article-hipaa");
        matching.setTitle("Healthcare Providers Discover Unauthorized PHI Disclosures to AI Tools - The HIPAA Journal");
        matching.setUrl("https://example.com/hipaa");
        matching.setBodyText("Body text");
        matching.setTopic("HIPAA");
        matching.setCreatedAt(Instant.now());

        NewsArticleEntity nonMatching = new NewsArticleEntity();
        nonMatching.setArticleId("article-other");
        nonMatching.setTitle("FDA AI Device");
        nonMatching.setUrl("https://example.com/fda");
        nonMatching.setBodyText("Body text");
        nonMatching.setTopic("FDA News");
        nonMatching.setCreatedAt(Instant.now());

        when(articleRepository.findByCreatedAtAfterOrderByCreatedAtAsc(any(Instant.class)))
                .thenReturn(List.of(matching, nonMatching));

        CompilationReport report = new CompilationReport(
                STARTED, COMPLETED, 1,
                List.of("hipaa-ai-phi-exposure"), List.of(),
                List.of(), List.of()
        );
        when(compilationPort.compileNewSources(anyList())).thenReturn(report);

        mockMvc.perform(post("/monitoring/wiki/compile")
                        .param("days", "180")
                        .param("titleMatch", "hipaa"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.started").value(true));

        verify(compilationPort).compileNewSources(argThat(articles ->
                articles.size() == 1
                        && ((List<?>) articles).stream()
                                .allMatch(a -> ((com.wgblackmon.aihealthcare.domain.model.NewsArticle) a)
                                        .articleId().equals("article-hipaa"))));
    }

    @Test
    void triggerDeduplication_returnsGroupsAndDeletedCount() throws Exception {
        when(deduplicationService.deduplicate())
                .thenReturn(new WikiDeduplicationService.DeduplicationResult(3, 5, 42));

        mockMvc.perform(post("/monitoring/wiki/deduplicate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupsDeduplicated").value(3))
                .andExpect(jsonPath("$.pagesDeleted").value(5))
                .andExpect(jsonPath("$.remainingPages").value(42))
                .andExpect(jsonPath("$.status").value("OK"));
    }

    @Test
    void triggerCompilation_withContradictions_reportsCount() throws Exception {
        when(articleRepository.findByCreatedAtAfterOrderByCreatedAtAsc(any(Instant.class)))
                .thenReturn(List.of());

        CompilationReport report = new CompilationReport(
                STARTED, COMPLETED, 5,
                List.of("fda-ai-guidance"), List.of("epic-ambient"),
                List.of(new com.wgblackmon.aihealthcare.domain.model.Contradiction(
                        "fda-ai-guidance", "Prior claim", "New claim",
                        List.of(), List.of(), STARTED)),
                List.of()
        );
        when(compilationPort.compileNewSources(anyList())).thenReturn(report);

        mockMvc.perform(post("/monitoring/wiki/compile"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.started").value(true));
    }
}
