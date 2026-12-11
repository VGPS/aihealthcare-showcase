package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link PayerLitigationClassificationAdapter} response parsing.
 *
 * <p>Uses a mocked {@link ChatClient} to verify JSON parsing, confidence
 * filtering, and enum mapping without making real LLM calls. Mirrors
 * {@code LiabilityClassificationAdapterTest}.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-05
 * @updated 2026-12-11
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PayerLitigationClassificationAdapterTest {

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec callSpec;

    @Mock
    private Resource promptResource;

    private PayerLitigationClassificationAdapter adapter;

    private static final String PROMPT_TEMPLATE = "Classify: title={title} body={body}";

    @BeforeEach
    void setUp() throws Exception {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(promptResource.getInputStream())
                .thenReturn(new ByteArrayInputStream(PROMPT_TEMPLATE.getBytes(StandardCharsets.UTF_8)));
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.options(any())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        adapter = new PayerLitigationClassificationAdapter(
                chatClientBuilder, "claude-haiku-4-5-20251001", promptResource, new ObjectMapper());
    }

    @Test
    void classify_defendantAwsSurfaceForm_canonicalizesToAmazonWebServices() {
        when(callSpec.content()).thenReturn("""
                {
                  "isCase": true,
                  "confidence": "HIGH",
                  "caseCaption": "Doe v. AWS",
                  "defendant": "Amazon (aws)",
                  "defendantType": "VENDOR",
                  "plaintiff": "Jane Doe",
                  "court": "W.D. Wash.",
                  "caseNumber": "26-cv-1111",
                  "filingDate": "2026-11-01",
                  "aiSystemName": "Amazon Connect Health",
                  "allegedErrorRate": null,
                  "claimsAtIssue": "Automated denial without clinician review"
                }
                """);

        Optional<PayerLitigationEvent> result = adapter.classify(
                buildArticle("pl1-010", "Doe v. AWS filed over automated denial", "Full body text."));

        assertThat(result).isPresent();
        assertThat(result.get().defendant()).isEqualTo("Amazon Web Services");
    }

    @Test
    void classify_highConfidenceCase_returnsProposal() {
        when(callSpec.content()).thenReturn("""
                {
                  "isCase": true,
                  "confidence": "HIGH",
                  "caseCaption": "Lokken v. UnitedHealth Group",
                  "defendant": "UnitedHealth Group",
                  "defendantType": "PAYER",
                  "plaintiff": "Estate of a deceased Medicare Advantage patient",
                  "court": "District of Minnesota",
                  "caseNumber": "0:23-cv-03514",
                  "filingDate": "2023-11-14",
                  "aiSystemName": "nH Predict",
                  "allegedErrorRate": 90.0,
                  "claimsAtIssue": "Systematic denial of post-acute care coverage"
                }
                """);

        NewsArticle article = buildArticle("pl1-001", "Judge Allows Class Certification in UnitedHealth AI Suit",
                "Full body text about the lawsuit.");

        Optional<PayerLitigationEvent> result = adapter.classify(article);

        assertThat(result).isPresent();
        assertThat(result.get().defendant()).isEqualTo("UnitedHealth Group");
        assertThat(result.get().defendantType()).isEqualTo(DefendantType.PAYER);
        assertThat(result.get().aiSystemName()).isEqualTo("nH Predict");
        assertThat(result.get().allegedErrorRate()).isEqualTo(90.0);
        assertThat(result.get().caseStatus()).isEqualTo(PayerCaseStatus.PENDING_REVIEW);
        assertThat(result.get().notes()).startsWith("Auto-proposed by LLM classifier");
        assertThat(result.get().articleId()).isEqualTo("pl1-001");
    }

    @Test
    void classify_withoutDefendantType_leavesNull() {
        when(callSpec.content()).thenReturn("""
                {
                  "isCase": true,
                  "confidence": "MEDIUM",
                  "caseCaption": "Snyder v. Cigna",
                  "defendant": "Cigna",
                  "plaintiff": "Snyder",
                  "court": "D. Conn.",
                  "caseNumber": null,
                  "filingDate": null,
                  "aiSystemName": "PxDx",
                  "allegedErrorRate": null,
                  "claimsAtIssue": null
                }
                """);

        Optional<PayerLitigationEvent> result = adapter.classify(
                buildArticle("pl1-002", "Cigna PxDx lawsuit update", "Full body text."));

        assertThat(result).isPresent();
        assertThat(result.get().defendantType()).isNull();
        assertThat(result.get().aiSystemName()).isEqualTo("PxDx");
    }

    @Test
    void classify_lowConfidence_returnsEmpty() {
        when(callSpec.content()).thenReturn("""
                {
                  "isCase": true,
                  "confidence": "LOW",
                  "caseCaption": "Vague mention",
                  "defendant": "SomePayer",
                  "defendantType": null,
                  "plaintiff": null,
                  "court": null,
                  "caseNumber": null,
                  "filingDate": null,
                  "aiSystemName": null,
                  "allegedErrorRate": null,
                  "claimsAtIssue": null
                }
                """);

        Optional<PayerLitigationEvent> result = adapter.classify(
                buildArticle("pl1-003", "Opinion: payer AI might face lawsuits", "Commentary only."));

        assertThat(result).isEmpty();
    }

    @Test
    void classify_notACase_returnsEmpty() {
        when(callSpec.content()).thenReturn("""
                {
                  "isCase": false,
                  "confidence": "HIGH",
                  "caseCaption": null,
                  "defendant": null
                }
                """);

        Optional<PayerLitigationEvent> result = adapter.classify(
                buildArticle("pl1-004", "Lawmakers propose prior-auth reform bill", "No litigation."));

        assertThat(result).isEmpty();
    }

    @Test
    void classify_malformedJson_returnsEmpty() {
        when(callSpec.content()).thenReturn("Not JSON at all");

        Optional<PayerLitigationEvent> result = adapter.classify(
                buildArticle("pl1-005", "Some article", "Some body."));

        assertThat(result).isEmpty();
    }

    @Test
    void classify_llmThrowsException_returnsEmpty() {
        when(callSpec.content()).thenThrow(new RuntimeException("API timeout"));

        Optional<PayerLitigationEvent> result = adapter.classify(
                buildArticle("pl1-006", "Article", "Body."));

        assertThat(result).isEmpty();
    }

    @Test
    void classify_missingDefendant_returnsEmpty() {
        when(callSpec.content()).thenReturn("""
                {
                  "isCase": true,
                  "confidence": "HIGH",
                  "caseCaption": "Some Case",
                  "defendant": null,
                  "plaintiff": null
                }
                """);

        Optional<PayerLitigationEvent> result = adapter.classify(
                buildArticle("pl1-007", "Article", "Body."));

        assertThat(result).isEmpty();
    }

    // -------------------------------------------------------------------------

    private NewsArticle buildArticle(String id, String title, String body) {
        return new NewsArticle(
                id, title, URI.create("https://example.com/" + id),
                body, "AI Healthcare Legal",
                null, null, null, "LEGAL", 0.9, null
        );
    }
}
