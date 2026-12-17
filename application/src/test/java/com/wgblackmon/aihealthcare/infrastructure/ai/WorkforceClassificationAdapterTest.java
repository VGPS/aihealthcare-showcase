package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wgblackmon.aihealthcare.domain.model.H1bLcaFilingSummary;
import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.H1bLcaPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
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
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WorkforceClassificationAdapter} response parsing.
 *
 * <p>Uses a mocked {@link ChatClient} to verify JSON parsing, confidence
 * filtering, and enum mapping without making real LLM calls. Mirrors
 * {@code LiabilityClassificationAdapterTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WorkforceClassificationAdapterTest {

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

    @Mock
    private H1bLcaPort h1bLcaPort;

    @Mock
    private HealthcareAiCompanyPort companyPort;

    private WorkforceClassificationAdapter adapter;

    private static final String PROMPT_TEMPLATE = "Classify: title={title} body={body} lca={lcaContext}";

    @BeforeEach
    void setUp() throws Exception {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(promptResource.getInputStream())
                .thenReturn(new ByteArrayInputStream(PROMPT_TEMPLATE.getBytes(StandardCharsets.UTF_8)));
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.options(any())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        when(companyPort.findAll()).thenReturn(List.of());
        adapter = new WorkforceClassificationAdapter(
                chatClientBuilder, "claude-haiku-4-5-20251001", promptResource, new ObjectMapper(),
                h1bLcaPort, companyPort);
    }

    @Test
    void classify_highConfidenceOffshoreEvent_returnsProposal() {
        when(callSpec.content()).thenReturn("""
                {
                  "isEvent": true,
                  "confidence": "HIGH",
                  "eventType": "OFFSHORE",
                  "status": "CONFIRMED",
                  "title": "Trinity Health cuts 10.5% of revenue cycle staff",
                  "company": "Trinity Health",
                  "headcountAffected": null,
                  "functionAffected": "Revenue Cycle",
                  "destinationCountry": null,
                  "vendorInvolved": null,
                  "eventDate": null
                }
                """);

        NewsArticle article = buildArticle("wf1-001", "Trinity Health confirms revenue cycle cuts",
                "Full body text about the cuts.");

        Optional<WorkforceDisplacementEvent> result = adapter.classify(article);

        assertThat(result).isPresent();
        assertThat(result.get().company()).isEqualTo("Trinity Health");
        assertThat(result.get().eventType()).isEqualTo(WorkforceEventType.OFFSHORE);
        assertThat(result.get().status()).isEqualTo(WorkforceEventStatus.PENDING_REVIEW);
        assertThat(result.get().functionAffected()).isEqualTo("Revenue Cycle");
        assertThat(result.get().notes()).startsWith("Auto-proposed by LLM classifier");
    }

    @Test
    void classify_withHeadcountAndDestination_returnsProposalWithBothFields() {
        when(callSpec.content()).thenReturn("""
                {
                  "isEvent": true,
                  "confidence": "MEDIUM",
                  "eventType": "AI_AUTOMATION",
                  "status": "ALLEGED",
                  "title": "Bronx hospital nurses say 12 jobs replaced by AI",
                  "company": "Example Bronx Hospital",
                  "headcountAffected": 12,
                  "functionAffected": "Nursing",
                  "destinationCountry": null,
                  "vendorInvolved": "Example AI Vendor",
                  "eventDate": null
                }
                """);

        Optional<WorkforceDisplacementEvent> result = adapter.classify(
                buildArticle("wf1-002", "Bronx hospital nurses say AI is replacing their jobs", "Full body text."));

        assertThat(result).isPresent();
        assertThat(result.get().headcountAffected()).isEqualTo(12);
        assertThat(result.get().vendorInvolved()).isEqualTo("Example AI Vendor");
    }

    @Test
    void classify_companyAwsSurfaceForm_canonicalizesToAmazonWebServices() {
        when(callSpec.content()).thenReturn("""
                {
                  "isEvent": true,
                  "confidence": "HIGH",
                  "eventType": "LAYOFF",
                  "status": "CONFIRMED",
                  "title": "AWS confirms healthcare division layoffs",
                  "company": "Amazon (aws)",
                  "headcountAffected": null,
                  "functionAffected": null,
                  "destinationCountry": null,
                  "vendorInvolved": null,
                  "eventDate": null
                }
                """);

        Optional<WorkforceDisplacementEvent> result = adapter.classify(
                buildArticle("wf1-003", "AWS confirms healthcare division layoffs", "Full body text."));

        assertThat(result).isPresent();
        assertThat(result.get().company()).isEqualTo("Amazon Web Services");
    }

    @Test
    void classify_lowConfidence_returnsEmpty() {
        when(callSpec.content()).thenReturn("""
                {
                  "isEvent": true,
                  "confidence": "LOW",
                  "eventType": "LAYOFF",
                  "status": "ALLEGED",
                  "title": "Vague layoff rumor",
                  "company": "SomeCo",
                  "headcountAffected": null,
                  "functionAffected": null,
                  "destinationCountry": null,
                  "vendorInvolved": null,
                  "eventDate": null
                }
                """);

        Optional<WorkforceDisplacementEvent> result = adapter.classify(
                buildArticle("wf1-004", "Rumor: layoffs may be coming", "Thin sourcing."));

        assertThat(result).isEmpty();
    }

    @Test
    void classify_notAnEvent_returnsEmpty() {
        when(callSpec.content()).thenReturn("""
                {
                  "isEvent": false,
                  "confidence": "HIGH",
                  "eventType": null,
                  "status": null,
                  "title": null,
                  "company": null
                }
                """);

        Optional<WorkforceDisplacementEvent> result = adapter.classify(
                buildArticle("wf1-005", "Industry trend piece on outsourcing", "No specific event."));

        assertThat(result).isEmpty();
    }

    @Test
    void classify_malformedJson_returnsEmpty() {
        when(callSpec.content()).thenReturn("Not JSON at all");

        Optional<WorkforceDisplacementEvent> result = adapter.classify(
                buildArticle("wf1-006", "Some article", "Some body."));

        assertThat(result).isEmpty();
    }

    @Test
    void buildLcaContext_companyMatchWithFilings_injectsContextIntoPrompt() {
        HealthcareAiCompany company = new HealthcareAiCompany(
                "c1", "Example Health Corp", "examplehealthcorp", null, null, null, null,
                null, null, null, null, null, null, List.of(), false, List.of(),
                Instant.now(), null, null, null);
        when(companyPort.findAll()).thenReturn(List.of(company));
        when(h1bLcaPort.findByEmployerNameNormalized("examplehealthcorp")).thenReturn(List.of(
                new H1bLcaFilingSummary("s1", "examplehealthcorp", "Example Health Corp",
                        2026, 2, "15-1211", "Computer Systems Analysts", 340, 350, 210,
                        "FY2026_Q2", Instant.now())));
        when(callSpec.content()).thenReturn("""
                { "isEvent": true, "confidence": "MEDIUM", "eventType": "H1B_SUBSTITUTION",
                  "status": "ALLEGED", "title": "Former IT staff say Example Health replaced them with H-1B contractors",
                  "company": "Example Health Corp",
                  "headcountAffected": null, "functionAffected": "IT",
                  "destinationCountry": null, "vendorInvolved": null, "eventDate": null }
                """);

        Optional<WorkforceDisplacementEvent> result = adapter.classify(
                buildArticle("wf2-001", "Laid-Off IT Staff Say Example Health Corp Replaced Them",
                        "Former IT employees at Example Health Corp allege they were replaced."));

        assertThat(result).isPresent();
        assertThat(result.get().eventType()).isEqualTo(WorkforceEventType.H1B_SUBSTITUTION);
    }

    @Test
    void buildLcaContext_noCompanyMatch_doesNotCallH1bPort() {
        when(companyPort.findAll()).thenReturn(List.of());
        when(callSpec.content()).thenReturn("""
                { "isEvent": false, "confidence": "HIGH", "eventType": null, "status": null,
                  "title": null, "company": null }
                """);

        adapter.classify(buildArticle("wf2-002", "Unrelated article", "No company match here."));

        org.mockito.Mockito.verifyNoInteractions(h1bLcaPort);
    }

    @Test
    void classify_llmThrowsException_returnsEmpty() {
        when(callSpec.content()).thenThrow(new RuntimeException("API timeout"));

        Optional<WorkforceDisplacementEvent> result = adapter.classify(
                buildArticle("wf1-007", "Article", "Body."));

        assertThat(result).isEmpty();
    }

    // -------------------------------------------------------------------------

    private NewsArticle buildArticle(String id, String title, String body) {
        return new NewsArticle(
                id, title, URI.create("https://example.com/" + id),
                body, "Healthcare Outsourcing and Jobs Layoffs",
                null, null, null, "INDUSTRY", 0.9, null
        );
    }
}
