package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.FaithfulnessCheckResult;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessVerdict;
import com.wgblackmon.aihealthcare.domain.model.SourceRef;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.model.WikiPageType;
import com.wgblackmon.aihealthcare.infrastructure.config.PromptLoaderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.ai.chat.client.ChatClient;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WikiFaithfulnessAdapter} response parsing and fail-open behavior.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WikiFaithfulnessAdapterTest {

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private PromptLoaderService promptLoaderService;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec callSpec;

    private WikiFaithfulnessAdapter adapter;

    private static final WikiPage PAGE = new WikiPage(
            "fda-ai-device", "FDA AI Device", WikiPageType.ENTITY,
            List.of("fda"), "The FDA cleared a new AI device.",
            List.of(new SourceRef("art-1", "FDA.gov", LocalDate.of(2026, 7, 1), "The FDA cleared a device.")),
            List.of(), Instant.parse("2026-07-01T00:00:00Z"), null, 1
    );

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.defaultOptions(any())).thenReturn(chatClientBuilder);
        when(chatClientBuilder.build()).thenReturn(chatClient);
        adapter = new WikiFaithfulnessAdapter(chatClientBuilder, promptLoaderService, "claude-sonnet-4-6");
        when(promptLoaderService.load("wiki-faithfulness-check.txt"))
                .thenReturn("Check faithfulness. {pagesBlock}");
        when(chatClient.prompt(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
    }

    @Test
    void parsesGroundedVerdict() {
        when(callSpec.content()).thenReturn(
                "FAITHFULNESS_RESULTS:\n"
                + "PAGE_SLUG|VERDICT|RATIONALE\n"
                + "fda-ai-device|GROUNDED|All claims trace to the FDA excerpt.\n");

        List<FaithfulnessCheckResult> results = adapter.checkFaithfulness(List.of(PAGE), Map.of());

        assertThat(results).hasSize(1);
        assertThat(results.get(0).pageSlug()).isEqualTo("fda-ai-device");
        assertThat(results.get(0).verdict()).isEqualTo(FaithfulnessVerdict.GROUNDED);
        assertThat(results.get(0).rationale()).isEqualTo("All claims trace to the FDA excerpt.");
    }

    @Test
    void parsesUnsupportedVerdict() {
        when(callSpec.content()).thenReturn(
                "FAITHFULNESS_RESULTS:\n"
                + "PAGE_SLUG|VERDICT|RATIONALE\n"
                + "fda-ai-device|UNSUPPORTED|Adds a clearance date not in the excerpt.\n");

        List<FaithfulnessCheckResult> results = adapter.checkFaithfulness(List.of(PAGE), Map.of());

        assertThat(results.get(0).verdict()).isEqualTo(FaithfulnessVerdict.UNSUPPORTED);
    }

    @Test
    void malformedResponse_defaultsToUnchecked() {
        when(callSpec.content()).thenReturn("not a structured response at all");

        List<FaithfulnessCheckResult> results = adapter.checkFaithfulness(List.of(PAGE), Map.of());

        assertThat(results).hasSize(1);
        assertThat(results.get(0).verdict()).isEqualTo(FaithfulnessVerdict.UNCHECKED);
    }

    @Test
    void missingResultLineForPage_defaultsToUnchecked() {
        when(callSpec.content()).thenReturn(
                "FAITHFULNESS_RESULTS:\n"
                + "PAGE_SLUG|VERDICT|RATIONALE\n");

        List<FaithfulnessCheckResult> results = adapter.checkFaithfulness(List.of(PAGE), Map.of());

        assertThat(results.get(0).verdict()).isEqualTo(FaithfulnessVerdict.UNCHECKED);
    }

    @Test
    void llmCallFails_defaultsBatchToUnchecked_doesNotThrow() {
        when(chatClient.prompt(anyString())).thenThrow(new RuntimeException("LLM unavailable"));

        List<FaithfulnessCheckResult> results = adapter.checkFaithfulness(List.of(PAGE), Map.of());

        assertThat(results).hasSize(1);
        assertThat(results.get(0).verdict()).isEqualTo(FaithfulnessVerdict.UNCHECKED);
    }

    @Test
    void unknownVerdictToken_defaultsToUnchecked() {
        when(callSpec.content()).thenReturn(
                "FAITHFULNESS_RESULTS:\n"
                + "PAGE_SLUG|VERDICT|RATIONALE\n"
                + "fda-ai-device|NOT_A_REAL_VERDICT|garbage\n");

        List<FaithfulnessCheckResult> results = adapter.checkFaithfulness(List.of(PAGE), Map.of());

        assertThat(results.get(0).verdict()).isEqualTo(FaithfulnessVerdict.UNCHECKED);
    }
}
