package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.CompilationReport;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessCheckResult;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessVerdict;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.SearchEngineNotificationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiFaithfulnessPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiContradictionRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRevisionRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefRepository;
import com.wgblackmon.aihealthcare.infrastructure.summary.SlopLinter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.ai.chat.client.ChatClient;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WikiCompilationAdapter}.
 *
 * <p>Uses a mocked {@link ChatClient} to verify prompt construction,
 * response parsing, and persistence calls without making real LLM calls.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-07-04
 * @updated 2026-09-29
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WikiCompilationAdapterTest {

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private WikiPageRepository pageRepository;

    @Mock
    private WikiSourceRefRepository sourceRefRepository;

    @Mock
    private WikiContradictionRepository contradictionRepository;

    @Mock
    private WikiPageRevisionRepository revisionRepository;

    @Mock
    private SearchEngineNotificationPort searchEngineNotificationPort;

    @Mock
    private NewsArticleRepository newsArticleRepository;

    @Mock
    private WikiFaithfulnessPort faithfulnessPort;

    @Mock
    private com.wgblackmon.aihealthcare.domain.port.outbound.CompilationReportPort compilationReportPort;

    private WikiCompilationAdapter adapter;

    private static final String PROMPT_TEMPLATE =
            "Compile {articleCount} articles and {existingPageCount} pages.\n"
            + "{articleList}\n{existingPageSummaries}";

    private static final NewsArticle ARTICLE = new NewsArticle(
            "article-001", "FDA Clears New AI Device",
            URI.create("https://example.com/fda-ai"),
            "The FDA has cleared a new AI diagnostic device for radiology. " + "The agency said the device analyses chest images and flags suspected findings for a radiologist to review. "
            + "It is intended as a second reader, not a replacement, and the maker must report performance data after launch. "
            + "Hospitals can begin deploying it this quarter.",
            "FDA News", "Jane Doe", null, "FDA.gov", "REGULATORY", 0.9,
            Instant.parse("2026-07-01T00:00:00Z"));

    private static final String LLM_RESPONSE_WITH_PAGE =
            "### PAGE: fda-ai-device\n"
            + "TITLE: FDA AI Device Clearance\n"
            + "TYPE: ENTITY\n"
            + "TAGS: fda, ai-device, clearance\n"
            + "STATUS: CREATED\n"
            + "SOURCES: article-001\n"
            + "RELATED:\n"
            + "CONTENT:\n"
            + "# FDA AI Device\n"
            + "The FDA has cleared a new AI device.\n";

    private static final String LLM_RESPONSE_WITH_CONTRADICTION =
            "### PAGE: fda-ai-guidance\n"
            + "TITLE: FDA AI Guidance\n"
            + "TYPE: ENTITY\n"
            + "TAGS: fda\n"
            + "STATUS: UPDATED\n"
            + "SOURCES: article-001\n"
            + "RELATED:\n"
            + "CONTENT:\n"
            + "Updated content.\n"
            + "\n"
            + "### CONTRADICTION: fda-ai-guidance\n"
            + "PRIOR_CLAIM: All AI devices require premarket review\n"
            + "NEW_CLAIM: Low-risk AI devices are now exempt\n"
            + "PRIOR_SOURCES: article-old\n"
            + "NEW_SOURCES: article-001\n";

    private static final String LLM_RESPONSE_WARNING_ONLY =
            "### WARNING: No actionable content in this batch\n";

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        // Default: every page the adapter compiles is treated as GROUNDED unless a test
        // overrides it via mockFaithfulness() — matches real behavior for well-sourced
        // content and keeps tests unrelated to the faithfulness gate unaffected by it.
        when(faithfulnessPort.checkFaithfulness(any(), any())).thenAnswer(invocation -> {
            List<com.wgblackmon.aihealthcare.domain.model.WikiPage> compiledPages = invocation.getArgument(0);
            // Mockito replays this answer with null matcher placeholders when a test
            // re-stubs the same any()/any() invocation via mockFaithfulness() below.
            if (compiledPages == null) {
                return List.of();
            }
            return compiledPages.stream()
                    .map(p -> new FaithfulnessCheckResult(p.slug(), FaithfulnessVerdict.GROUNDED, null, Instant.now()))
                    .toList();
        });
        SlopLinter slopLinter = new SlopLinter(SlopLinter.DEFAULT_BANNED_PHRASES);
        adapter = new WikiCompilationAdapter(
                chatClientBuilder,
                pageRepository,
                sourceRefRepository,
                contradictionRepository,
                revisionRepository,
                new WikiResponseParser(),
                PROMPT_TEMPLATE,
                "claude-haiku-4-5",
                slopLinter,
                searchEngineNotificationPort,
                newsArticleRepository,
                "https://app.bigskylabs.ai",
                faithfulnessPort,
                compilationReportPort
        );
    }

    private void mockFaithfulness(String slug, FaithfulnessVerdict verdict) {
        when(faithfulnessPort.checkFaithfulness(any(), any())).thenReturn(
                List.of(new FaithfulnessCheckResult(slug, verdict, "test rationale", Instant.now())));
    }

    private void mockChatResponse(String response) {
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.ChatClientRequestSpec userSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.ChatClientRequestSpec optionsSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec callSpec = mock(ChatClient.CallResponseSpec.class);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(userSpec);
        when(userSpec.options(any())).thenReturn(optionsSpec);
        when(optionsSpec.call()).thenReturn(callSpec);
        when(callSpec.content()).thenReturn(response);
    }

    @Test
    void compileNewSources_createsNewPage_reportsCreated() {
        mockChatResponse(LLM_RESPONSE_WITH_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        when(pageRepository.existsById("fda-ai-device")).thenReturn(false);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.articlesProcessed()).isEqualTo(1);
        assertThat(report.pagesCreated()).containsExactly("fda-ai-device");
        assertThat(report.pagesUpdated()).isEmpty();
        assertThat(report.contradictionsFlagged()).isEmpty();
        verify(pageRepository).save(any(WikiPageEntity.class));
        verify(revisionRepository).save(any());
    }

    @Test
    void compileNewSources_updatesExistingPage_reportsUpdated() {
        mockChatResponse(LLM_RESPONSE_WITH_CONTRADICTION);

        WikiPageEntity existing = new WikiPageEntity();
        existing.setSlug("fda-ai-guidance");
        existing.setRevision(1);
        existing.setCreatedAt(Instant.parse("2026-06-01T00:00:00Z"));

        when(pageRepository.findAll()).thenReturn(List.of(existing));
        when(pageRepository.existsById("fda-ai-guidance")).thenReturn(true);
        when(pageRepository.findById("fda-ai-guidance")).thenReturn(java.util.Optional.of(existing));

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.pagesUpdated()).containsExactly("fda-ai-guidance");
        assertThat(report.contradictionsFlagged()).hasSize(1);
        assertThat(report.contradictionsFlagged().get(0).priorClaim())
                .isEqualTo("All AI devices require premarket review");
        verify(contradictionRepository).save(any());
    }

    private static String pageResponse(String slug, String sources) {
        return "### PAGE: " + slug + "\n"
                + "TITLE: Some Title " + slug + "\n"
                + "TYPE: ENTITY\n"
                + "TAGS: fda\n"
                + "STATUS: CREATED\n"
                + "SOURCES: " + sources + "\n"
                + "RELATED:\n"
                + "CONTENT:\n"
                + "The FDA has cleared a new AI device.\n";
    }

    @Test
    void compileNewSources_resolvesBatchPositionsAndDropsInventedSourceIds() {
        // "1" and "[1]" are batch positions of ARTICLE; "made-up" matches nothing in news_articles
        mockChatResponse(pageResponse("fda-ai-device", "1|[1]|article-001|made-up"));
        when(pageRepository.findAll()).thenReturn(List.of());
        when(newsArticleRepository.existsById(anyString())).thenReturn(false);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        ArgumentCaptor<WikiSourceRefEntity> saved = ArgumentCaptor.forClass(WikiSourceRefEntity.class);
        verify(sourceRefRepository, times(1)).save(saved.capture());
        assertThat(saved.getValue().getArticleId()).isEqualTo("article-001");
        assertThat(report.warnings()).anyMatch(w -> w.contains("[SOURCES]") && w.contains("dropped 1"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void compileNewSources_passesRealArticleBodyAsExcerptToFaithfulnessCheck() {
        mockChatResponse(pageResponse("fda-ai-device", "article-001"));
        when(pageRepository.findAll()).thenReturn(List.of());

        adapter.compileNewSources(List.of(ARTICLE));

        ArgumentCaptor<java.util.Map<String, List<com.wgblackmon.aihealthcare.domain.model.SourceRef>>> captor =
                ArgumentCaptor.forClass(java.util.Map.class);
        verify(faithfulnessPort).checkFaithfulness(any(), captor.capture());
        assertThat(captor.getValue().get("fda-ai-device")).singleElement()
                .satisfies(ref -> assertThat(ref.excerpt()).contains("cleared a new AI diagnostic device"));
    }

    @Test
    void compileNewSources_skipsPageWhoseOnlySourceIsHeadlineOnly() {
        NewsArticle headline = new NewsArticle("article-002", "Some Headline",
                URI.create("https://example.com/h"), "Short teaser.",
                "FDA News", "Jane Doe", null, "FDA.gov", "REGULATORY", 0.9,
                Instant.parse("2026-07-01T00:00:00Z"));
        mockChatResponse(pageResponse("fda-ai-device", "article-002"));
        when(pageRepository.findAll()).thenReturn(List.of());

        CompilationReport report = adapter.compileNewSources(List.of(headline));

        assertThat(report.pagesCreated()).isEmpty();
        assertThat(report.warnings()).anyMatch(w -> w.contains("headline-only"));
        verify(pageRepository, never()).save(any(WikiPageEntity.class));
        verify(faithfulnessPort, never()).checkFaithfulness(any(), any());
    }

    @Test
    void compileNewSources_neverPersistsPageWhoseSourcesAllFailToResolve() {
        mockChatResponse(pageResponse("fda-ai-device", "made-up-1|made-up-2"));
        when(pageRepository.findAll()).thenReturn(List.of());
        when(newsArticleRepository.existsById(anyString())).thenReturn(false);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.pagesCreated()).isEmpty();
        assertThat(report.warnings()).anyMatch(w -> w.contains("no cited source resolves to a real article"));
        verify(pageRepository, never()).save(any(WikiPageEntity.class));
        verify(sourceRefRepository, never()).save(any(WikiSourceRefEntity.class));
    }

    @Test
    void compileNewSources_keepsOlderArticleIdsThatExistInNewsArticles() {
        mockChatResponse(pageResponse("fda-ai-device", "older-real-article"));
        when(pageRepository.findAll()).thenReturn(List.of());
        when(newsArticleRepository.existsById("older-real-article")).thenReturn(true);
        com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity older =
                new com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity();
        older.setBodyText("x".repeat(400));
        when(newsArticleRepository.findById("older-real-article")).thenReturn(java.util.Optional.of(older));

        adapter.compileNewSources(List.of(ARTICLE));

        ArgumentCaptor<WikiSourceRefEntity> saved = ArgumentCaptor.forClass(WikiSourceRefEntity.class);
        verify(sourceRefRepository).save(saved.capture());
        assertThat(saved.getValue().getArticleId()).isEqualTo("older-real-article");
    }

    @Test
    void compileNewSources_update_keepsExistingRefsAndNeverDeletesThem() {
        mockChatResponse(pageResponse("fda-ai-device", "made-up"));
        WikiPageEntity existing = new WikiPageEntity();
        existing.setSlug("fda-ai-device");
        existing.setRevision(1);
        existing.setCreatedAt(Instant.parse("2026-06-01T00:00:00Z"));
        when(pageRepository.findAll()).thenReturn(List.of(existing));
        when(pageRepository.existsById("fda-ai-device")).thenReturn(true);
        when(pageRepository.findById("fda-ai-device")).thenReturn(java.util.Optional.of(existing));
        when(newsArticleRepository.existsById(anyString())).thenReturn(false);

        adapter.compileNewSources(List.of(ARTICLE));

        verify(sourceRefRepository, never()).deleteByPageSlug(anyString());
        verify(sourceRefRepository, never()).save(any(WikiSourceRefEntity.class));
    }

    @Test
    void compileNewSources_dropsContradictionForPageThatDoesNotExist() {
        mockChatResponse("### CONTRADICTION: ghost-page\n"
                + "PRIOR_CLAIM: a\nNEW_CLAIM: b\nPRIOR_SOURCES: article-001\nNEW_SOURCES: article-001\n");
        when(pageRepository.findAll()).thenReturn(List.of());
        when(pageRepository.existsById("ghost-page")).thenReturn(false);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        verify(contradictionRepository, never()).save(any());
        assertThat(report.contradictionsFlagged()).isEmpty();
        assertThat(report.warnings()).anyMatch(w -> w.contains("ghost-page"));
    }

    @Test
    void compileNewSources_warningOnly_returnsEmptyReport() {
        mockChatResponse(LLM_RESPONSE_WARNING_ONLY);
        when(pageRepository.findAll()).thenReturn(List.of());

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.pagesCreated()).isEmpty();
        assertThat(report.pagesUpdated()).isEmpty();
        assertThat(report.warnings()).hasSize(1);
        assertThat(report.warnings().get(0)).contains("No actionable content");
        verify(pageRepository, never()).save(any(WikiPageEntity.class));
    }

    @Test
    void compileNewSources_emptyArticleList_stillCallsLlm() {
        mockChatResponse(LLM_RESPONSE_WARNING_ONLY);
        when(pageRepository.findAll()).thenReturn(List.of());

        CompilationReport report = adapter.compileNewSources(List.of());

        assertThat(report.articlesProcessed()).isEqualTo(0);
        verify(chatClient).prompt();
    }

    @Test
    void buildPrompt_includesArticleDetails() {
        WikiPageEntity existing = new WikiPageEntity();
        existing.setSlug("existing-page");
        existing.setTitle("Existing Page");
        existing.setPageType("ENTITY");
        existing.setRevision(2);

        String prompt = adapter.buildPrompt(List.of(ARTICLE), List.of(existing));

        assertThat(prompt).contains("article-001");
        assertThat(prompt).contains("FDA Clears New AI Device");
        assertThat(prompt).contains("existing-page");
        assertThat(prompt).contains("rev 2");
    }

    @Test
    void buildPrompt_noExistingPages_showsFirstRunMessage() {
        String prompt = adapter.buildPrompt(List.of(ARTICLE), List.of());

        assertThat(prompt).contains("first compilation run");
    }

    // -------------------------------------------------------------------------
    // W-SLOP: slop lint gate on compiled wiki pages
    // -------------------------------------------------------------------------

    private static final String LLM_RESPONSE_SLOP_PAGE =
            "### PAGE: ai-paradigm-shift\n"
            + "TITLE: AI Paradigm Shift\n"
            + "TYPE: CONCEPT\n"
            + "TAGS: ai\n"
            + "STATUS: CREATED\n"
            + "SOURCES: article-001\n"
            + "RELATED:\n"
            + "CONTENT:\n"
            + "# AI Paradigm Shift\n"
            + "This paradigm shift will revolutionize healthcare delivery across the ecosystem.\n";

    private static final String LLM_RESPONSE_CLEAN_PAGE =
            "### PAGE: fda-510k-process\n"
            + "TITLE: FDA 510k Process\n"
            + "TYPE: ENTITY\n"
            + "TAGS: fda, regulatory\n"
            + "STATUS: CREATED\n"
            + "SOURCES: article-001\n"
            + "RELATED:\n"
            + "CONTENT:\n"
            + "# FDA 510k Process\n"
            + "The FDA 510k pathway requires substantial equivalence to a predicate device.\n";

    @Test
    void slopPage_addsBlockFindingsToWarnings() {
        mockChatResponse(LLM_RESPONSE_SLOP_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        when(pageRepository.existsById("ai-paradigm-shift")).thenReturn(false);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.warnings()).anyMatch(w -> w.startsWith("[SLOP]") && w.contains("banned-phrase"));
    }

    @Test
    void cleanPage_noSlopWarnings() {
        mockChatResponse(LLM_RESPONSE_CLEAN_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        when(pageRepository.existsById("fda-510k-process")).thenReturn(false);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.warnings()).noneMatch(w -> w.startsWith("[SLOP]"));
    }

    // -------------------------------------------------------------------------
    // W-FAITH: faithfulness gate on compiled wiki pages
    // -------------------------------------------------------------------------

    @Test
    void unsupportedVerdict_skipsPersist_addsFaithfulnessWarning() {
        mockChatResponse(LLM_RESPONSE_WITH_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        mockFaithfulness("fda-ai-device", FaithfulnessVerdict.UNSUPPORTED);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.pagesCreated()).isEmpty();
        assertThat(report.warnings()).anyMatch(w -> w.startsWith("[FAITHFULNESS]")
                && w.contains("UNSUPPORTED") && w.contains("test rationale"));
        verify(pageRepository, never()).save(any(WikiPageEntity.class));
    }

    @Test
    void uncheckedVerdict_skipsPersist_addsFaithfulnessWarning() {
        mockChatResponse(LLM_RESPONSE_WITH_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        mockFaithfulness("fda-ai-device", FaithfulnessVerdict.UNCHECKED);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.pagesCreated()).isEmpty();
        assertThat(report.warnings()).anyMatch(w -> w.startsWith("[FAITHFULNESS]") && w.contains("UNCHECKED"));
        verify(pageRepository, never()).save(any(WikiPageEntity.class));
    }

    @Test
    void groundedVerdict_persistsNormally_withStatusSet() {
        mockChatResponse(LLM_RESPONSE_WITH_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        when(pageRepository.existsById("fda-ai-device")).thenReturn(false);
        mockFaithfulness("fda-ai-device", FaithfulnessVerdict.GROUNDED);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.pagesCreated()).containsExactly("fda-ai-device");
        ArgumentCaptor<WikiPageEntity> saved = ArgumentCaptor.forClass(WikiPageEntity.class);
        verify(pageRepository).save(saved.capture());
        assertThat(saved.getValue().getFaithfulnessStatus()).isEqualTo("GROUNDED");
    }

    @Test
    void minorExpansionVerdict_skipsPersist_addsFaithfulnessWarning() {
        // 2026-12-27: behaviour change on purpose. MINOR_EXPANSION used to persist with a warning;
        // only GROUNDED pages are published now.
        mockChatResponse(LLM_RESPONSE_WITH_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        when(pageRepository.existsById("fda-ai-device")).thenReturn(false);
        mockFaithfulness("fda-ai-device", FaithfulnessVerdict.MINOR_EXPANSION);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.pagesCreated()).isEmpty();
        assertThat(report.warnings()).anyMatch(w -> w.startsWith("[FAITHFULNESS]") && w.contains("MINOR_EXPANSION"));
        verify(pageRepository, never()).save(any(WikiPageEntity.class));
    }

    @Test
    void buildPrompt_includesFullExistingPageContent() {
        WikiPageEntity existing = new WikiPageEntity();
        existing.setSlug("existing-page");
        existing.setTitle("Existing Page");
        existing.setPageType("ENTITY");
        existing.setContentMarkdown("This is the full prior content that must be preserved.");
        existing.setRevision(2);
        existing.setUpdatedAt(Instant.parse("2026-12-01T00:00:00Z"));

        String prompt = adapter.buildPrompt(List.of(ARTICLE), List.of(existing));

        assertThat(prompt).contains("CURRENT CONTENT:");
        assertThat(prompt).contains("This is the full prior content that must be preserved.");
    }

    @Test
    void compileNewSources_persistsTheReport() {
        mockChatResponse(LLM_RESPONSE_WITH_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        when(pageRepository.existsById("fda-ai-device")).thenReturn(false);

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        org.mockito.Mockito.verify(compilationReportPort).save(report);
    }

    @Test
    void compileNewSources_reportSaveFailureDoesNotFailTheCompile() {
        mockChatResponse(LLM_RESPONSE_WITH_PAGE);
        when(pageRepository.findAll()).thenReturn(List.of());
        when(pageRepository.existsById("fda-ai-device")).thenReturn(false);
        org.mockito.Mockito.doThrow(new RuntimeException("db down"))
                .when(compilationReportPort).save(any());

        CompilationReport report = adapter.compileNewSources(List.of(ARTICLE));

        assertThat(report.pagesCreated()).containsExactly("fda-ai-device");
    }

    @Test
    void hasUsableText_googleNewsAnchorWrapperIsHeadlineOnly() {
        String wrapper = "<a href=\"https://news.google.com/rss/articles/" + "X".repeat(400)
                + "?oc=5\" target=\"_blank\">Short headline</a>&nbsp;&nbsp;<font color=\"#6f6f6f\">Outlet</font>";
        assertThat(wrapper.length()).isGreaterThan(WikiCompilationAdapter.MIN_SOURCE_BODY_CHARS);
        assertThat(WikiCompilationAdapter.hasUsableText(wrapper)).isFalse();
    }

    @Test
    void hasUsableText_realBodyWithMarkupCounts() {
        String body = "<p>" + "A real sentence about a real event. ".repeat(12) + "</p>";
        assertThat(WikiCompilationAdapter.hasUsableText(body)).isTrue();
        assertThat(WikiCompilationAdapter.hasUsableText(null)).isFalse();
    }
}
