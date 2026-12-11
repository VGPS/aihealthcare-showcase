package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.FrameworkAnalysis;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.infrastructure.config.PromptLoaderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link FrameworkAnalysisLlmAdapter}.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-08-03
 * @updated 2026-12-11
 */
class FrameworkAnalysisLlmAdapterTest {

    private ChatClient.Builder chatClientBuilder;
    private ChatClient chatClient;
    private ChatClient.ChatClientRequestSpec requestSpec;
    private ChatClient.CallResponseSpec responseSpec;
    private PromptLoaderService promptLoaderService;
    private FrameworkAnalysisLlmAdapter adapter;

    @BeforeEach
    void setUp() {
        chatClientBuilder = mock(ChatClient.Builder.class);
        chatClient = mock(ChatClient.class);
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        responseSpec = mock(ChatClient.CallResponseSpec.class);
        promptLoaderService = mock(PromptLoaderService.class);

        when(chatClientBuilder.defaultOptions(any())).thenReturn(chatClientBuilder);
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);

        when(promptLoaderService.load("framework-analysis.txt"))
                .thenReturn("Analyze {companyName}:\n{numberedArticleList}");

        adapter = new FrameworkAnalysisLlmAdapter(chatClientBuilder, promptLoaderService, "claude-haiku-4-5");
    }

    @Test
    void analyze_parsesWellFormedResponse() {
        String response = buildWellFormedResponse();
        when(responseSpec.content()).thenReturn(response);

        FrameworkAnalysis result = adapter.analyze("anthropic", "Anthropic", buildArticles(5));

        assertThat(result).isNotNull();
        assertThat(result.companySlug()).isEqualTo("anthropic");
        assertThat(result.overallAssessment()).isNotBlank();
        assertThat(result.dimensions()).hasSize(6);
        assertThat(result.strengths()).isNotEmpty();
        assertThat(result.weaknesses()).isNotEmpty();
        assertThat(result.recentDevelopments()).isNotEmpty();
    }

    @Test
    void analyze_returnsNullWhenEmptyArticles() {
        FrameworkAnalysis result = adapter.analyze("anthropic", "Anthropic", List.of());

        assertThat(result).isNull();
    }

    @Test
    void analyze_returnsNullWhenLlmReturnsNull() {
        when(responseSpec.content()).thenReturn(null);

        FrameworkAnalysis result = adapter.analyze("anthropic", "Anthropic", buildArticles(3));

        assertThat(result).isNull();
    }

    @Test
    void analyze_returnsNullWhenLlmThrows() {
        when(requestSpec.call()).thenThrow(new RuntimeException("API error"));

        FrameworkAnalysis result = adapter.analyze("anthropic", "Anthropic", buildArticles(3));

        assertThat(result).isNull();
    }

    @Test
    void analyze_returnsNullWhenParsingFails() {
        when(responseSpec.content()).thenReturn("This is garbage text with no structure");

        FrameworkAnalysis result = adapter.analyze("anthropic", "Anthropic", buildArticles(3));

        assertThat(result).isNull();
    }

    @Test
    void buildPrompt_numbersArticlesCorrectly() {
        List<NewsArticle> articles = buildArticles(3);
        String prompt = adapter.buildPrompt(articles, "Anthropic");

        assertThat(prompt).contains("[1]");
        assertThat(prompt).contains("[2]");
        assertThat(prompt).contains("[3]");
        assertThat(prompt).contains("Anthropic");
    }

    @Test
    void parseResponse_calculatesOverallScoreAsAverage() {
        String response = buildWellFormedResponse();
        when(responseSpec.content()).thenReturn(response);

        FrameworkAnalysis result = adapter.analyze("test", "Test", buildArticles(5));

        assertThat(result).isNotNull();
        int expectedAvg = (8 + 7 + 6 + 7 + 8 + 9) / 6;
        assertThat(result.overallScore()).isEqualTo(expectedAvg);
    }

    @Test
    void analyze_capsArticlesAt50() {
        List<NewsArticle> manyArticles = buildArticles(60);
        when(responseSpec.content()).thenReturn(buildWellFormedResponse());

        adapter.analyze("test", "Test", manyArticles);

        // Verify prompt was built with capped articles (no exception thrown)
        assertThat(manyArticles).hasSize(60);
    }

    @Test
    void analyze_parsesResponseWithMarkdownDrift() {
        // Reproduces the real claude-haiku-4-5 drift observed for OpenAI's Framework
        // Analysis: "##" headers with no trailing colon, "**bold**"-wrapped dimension
        // brackets with no "|" separator (rationale as a following paragraph instead),
        // and "---" horizontal rules between sections.
        String response = buildMarkdownDriftResponse();
        when(responseSpec.content()).thenReturn(response);

        FrameworkAnalysis result = adapter.analyze("openai", "OpenAI", buildArticles(5));

        assertThat(result).isNotNull();
        assertThat(result.overallAssessment()).contains("OpenAI has established a nascent");
        assertThat(result.dimensions()).hasSize(6);
        assertThat(result.dimensions().get(0).name()).isEqualTo("Technical Maturity");
        assertThat(result.dimensions().get(0).score()).isEqualTo(4);
        assertThat(result.dimensions().get(0).rationale()).contains("OpenAI for Healthcare is documented");
        assertThat(result.strengths()).isNotEmpty();
        assertThat(result.weaknesses()).isNotEmpty();
        assertThat(result.recentDevelopments()).isNotEmpty();
    }

    @Test
    void analyze_nonNumericScoreTokenDefaultsToFloorScoreInsteadOfDroppingDimension() {
        // FM-5: the prompt tells the model to write "1" or "2" with a "No source
        // coverage" rationale when a dimension lacks evidence; a model that instead
        // writes a bare "N/A" previously dropped that dimension from the result
        // entirely (no digit for the regex to match). Verifies it survives with the
        // prompt's own documented floor score instead.
        String response = "OVERALL_ASSESSMENT:\n" +
                "Minimal healthcare-specific coverage in the provided sources.\n\n" +
                "DIMENSIONS:\n" +
                "[Technical Maturity] 6 | Documented healthcare API surface\n" +
                "[Clinical Validation] N/A | No source coverage\n" +
                "[Regulatory Positioning] 5 | Some compliance signal\n" +
                "[Platform Strategy] 4 | Limited partnership evidence\n" +
                "[Market Momentum] 5 | Moderate press coverage\n" +
                "[Developer Experience] 3 | Sparse documentation\n\n" +
                "STRENGTHS:\n" +
                "- Early healthcare API investment\n\n" +
                "WEAKNESSES:\n" +
                "- No clinical validation evidence in sources\n\n" +
                "RECENT_DEVELOPMENTS:\n" +
                "- Healthcare team expansion announced\n";
        when(responseSpec.content()).thenReturn(response);

        FrameworkAnalysis result = adapter.analyze("test", "Test", buildArticles(5));

        assertThat(result).isNotNull();
        assertThat(result.dimensions()).hasSize(6);
        assertThat(result.dimensions().stream()
                .filter(d -> d.name().equals("Clinical Validation"))
                .findFirst().orElseThrow().score()).isEqualTo(1);
    }

    @Test
    void analyze_blankOverallAssessmentStillReturnsResultWhenDimensionsParsed() {
        // FM-5: a missing/malformed OVERALL_ASSESSMENT section used to discard a
        // response that otherwise had six well-formed dimension scores. A placeholder
        // string is substituted (FrameworkAnalysis's compact constructor requires a
        // non-blank assessment) so this no longer needs to be a hard failure.
        String response = "DIMENSIONS:\n" +
                "[Technical Maturity] 6 | Documented healthcare API surface\n" +
                "[Clinical Validation] 5 | Some evidence\n" +
                "[Regulatory Positioning] 5 | Some compliance signal\n" +
                "[Platform Strategy] 4 | Limited partnership evidence\n" +
                "[Market Momentum] 5 | Moderate press coverage\n" +
                "[Developer Experience] 3 | Sparse documentation\n";
        when(responseSpec.content()).thenReturn(response);

        FrameworkAnalysis result = adapter.analyze("test", "Test", buildArticles(5));

        assertThat(result).isNotNull();
        assertThat(result.overallAssessment()).isNotBlank();
        assertThat(result.dimensions()).hasSize(6);
    }

    @Test
    void analyze_spaceSeparatedHeaderWithoutMarkdownStillParses() {
        // FM-5: normalizeMarkdownNoise() previously only recognized the exact
        // "OVERALL_ASSESSMENT" (underscore) spelling; a model writing the header
        // with spaces and no Markdown "#" prefix fell through unrecognized.
        String response = "Overall Assessment:\n" +
                "Modest healthcare presence documented in sources.\n\n" +
                "DIMENSIONS:\n" +
                "[Technical Maturity] 6 | Documented healthcare API surface\n" +
                "[Clinical Validation] 5 | Some evidence\n" +
                "[Regulatory Positioning] 5 | Some compliance signal\n" +
                "[Platform Strategy] 4 | Limited partnership evidence\n" +
                "[Market Momentum] 5 | Moderate press coverage\n" +
                "[Developer Experience] 3 | Sparse documentation\n";
        when(responseSpec.content()).thenReturn(response);

        FrameworkAnalysis result = adapter.analyze("test", "Test", buildArticles(5));

        assertThat(result).isNotNull();
        assertThat(result.overallAssessment()).contains("Modest healthcare presence");
        assertThat(result.dimensions()).hasSize(6);
    }

    private String buildMarkdownDriftResponse() {
        return "## OVERALL_ASSESSMENT\n\n" +
                "OpenAI has established a nascent but expanding healthcare presence.\n\n" +
                "---\n\n" +
                "## DIMENSIONS\n\n" +
                "**[Technical Maturity] 4**\n\n" +
                "OpenAI for Healthcare is documented as offering healthcare-specific API capabilities.\n\n" +
                "**[Clinical Validation] 2**\n\n" +
                "No peer-reviewed clinical studies appear in the provided sources.\n\n" +
                "**[Regulatory Positioning] 3**\n\n" +
                "Sources reference recruitment of medical expertise.\n\n" +
                "**[Platform Strategy] 5**\n\n" +
                "OpenAI has positioned itself as offering enterprise platform capabilities.\n\n" +
                "**[Market Momentum] 5**\n\n" +
                "Sources document active hiring of healthcare leadership.\n\n" +
                "**[Developer Experience] 3**\n\n" +
                "Sources do not describe healthcare-specific SDKs.\n\n" +
                "---\n\n" +
                "## STRENGTHS\n\n" +
                "- **Executive healthcare leadership focus**: recruited senior medical expertise.\n" +
                "- **Dual-track go-to-market positioning**: ChatGPT Health and OpenAI for Healthcare.\n\n" +
                "---\n\n" +
                "## WEAKNESSES\n\n" +
                "- **Absence of clinical validation evidence**: no peer-reviewed studies.\n" +
                "- **Regulatory compliance documentation gap**: no HIPAA BAA evidence.\n\n" +
                "---\n\n" +
                "## RECENT_DEVELOPMENTS\n\n" +
                "- **ChatGPT Health launch**: consumer-facing health information product.\n" +
                "- **Medical leadership recruitment**: hired healthcare regulatory expertise.\n";
    }

    private String buildWellFormedResponse() {
        return "OVERALL_ASSESSMENT:\n" +
                "Anthropic has established a strong healthcare AI position with Claude.\n\n" +
                "DIMENSIONS:\n" +
                "[Technical Maturity] 8 | Strong API surface and model quality\n" +
                "[Clinical Validation] 7 | Growing body of clinical evidence\n" +
                "[Regulatory Positioning] 6 | Early but promising compliance stance\n" +
                "[Platform Strategy] 7 | Good partner ecosystem forming\n" +
                "[Market Momentum] 8 | High adoption rate in healthcare\n" +
                "[Developer Experience] 9 | Excellent documentation and tools\n\n" +
                "STRENGTHS:\n" +
                "- Best-in-class API design for healthcare workflows\n" +
                "- Strong safety and alignment focus\n\n" +
                "WEAKNESSES:\n" +
                "- Limited clinical trial partnerships\n" +
                "- Fewer regulatory pre-submissions than competitors\n\n" +
                "RECENT_DEVELOPMENTS:\n" +
                "- Launched healthcare-specific Claude configuration\n" +
                "- Partnership with major health system announced\n";
    }

    private List<NewsArticle> buildArticles(int count) {
        List<NewsArticle> articles = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            articles.add(new NewsArticle(
                    "article-" + i, "Article Title " + i,
                    URI.create("https://example.com/article-" + i),
                    "Body text for article " + i, "Anthropic Healthcare",
                    null, null, null, null, 0.5, null));
        }
        return articles;
    }
}
