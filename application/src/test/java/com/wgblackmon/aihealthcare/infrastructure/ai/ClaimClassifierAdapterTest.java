package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.DeploymentContext;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.HypeSeverity;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.infrastructure.config.PromptLoaderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.ai.chat.client.ChatClient;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ClaimClassifierAdapter} response parsing.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-10-05
 * @updated 2026-12-11
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClaimClassifierAdapterTest {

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

    private ClaimClassifierAdapter adapter;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.defaultOptions(any())).thenReturn(chatClientBuilder);
        when(chatClientBuilder.build()).thenReturn(chatClient);
        adapter = new ClaimClassifierAdapter(chatClientBuilder, promptLoaderService, "claude-sonnet-4-5");
        when(promptLoaderService.load("claim-classifier.txt"))
                .thenReturn("You are analyst. {articleCount} {numberedArticleList}");
        when(promptLoaderService.load("claim-contradiction.txt"))
                .thenReturn("Check contradictions. {newClaimsBlock} {priorClaimsBlock}");
        when(chatClient.prompt(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
    }

    @Test
    void parsesValidClaimResultsBlock() {
        String response = "CLAIM_RESULTS:\n" +
                "COMPANY|TYPE|VERDICT|CLAIM_TEXT|EVIDENCE_NOTES|SOURCE_URL|ARTICLE_ID\n" +
                "OpenAI|CAPABILITY_CLAIM|MARKETING_HYPE|GPT-5 beats everything|No independent study cited.|https://openai.com|art-1\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> claims = adapter.classifyClaims(List.of(buildArticle("art-1")));

        assertThat(claims).hasSize(1);
        assertThat(claims.get(0).company()).isEqualTo("OpenAI");
        assertThat(claims.get(0).claimType()).isEqualTo(ClaimType.CAPABILITY_CLAIM);
        assertThat(claims.get(0).verdict()).isEqualTo(ClaimVerdict.MARKETING_HYPE);
        assertThat(claims.get(0).evidenceNotes()).isEqualTo("No independent study cited.");
        assertThat(claims.get(0).sourceUrl()).isEqualTo("https://openai.com");
        assertThat(claims.get(0).articleId()).isEqualTo("art-1");
    }

    @Test
    void amazonAwsSurfaceFormVariants_canonicalizeToSameCompanyName() {
        String response = "CLAIM_RESULTS:\n" +
                "COMPANY|TYPE|VERDICT|CLAIM_TEXT|EVIDENCE_NOTES|SOURCE_URL|ARTICLE_ID\n" +
                "AWS|COST_CLAIM|MARKETING_HYPE|Claim one|Notes.|https://a.com|art-1\n" +
                "Amazon|OUTCOME_CLAIM|MARKETING_HYPE|Claim two|Notes.|https://b.com|art-2\n" +
                "Amazon (aws)|OUTCOME_CLAIM|MARKETING_HYPE|Claim three|Notes.|https://c.com|art-3\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> claims = adapter.classifyClaims(
                List.of(buildArticle("art-1"), buildArticle("art-2"), buildArticle("art-3")));

        assertThat(claims).hasSize(3);
        assertThat(claims).extracting(FrontierClaim::company)
                .containsOnly("Amazon Web Services");
    }

    @Test
    void articleId_batchPosition_isMappedToRealArticleId() {
        String response = "CLAIM_RESULTS:\n" +
                "COMPANY|TYPE|VERDICT|CLAIM_TEXT|EVIDENCE_NOTES|SOURCE_URL|ARTICLE_ID\n" +
                "OpenAI|CAPABILITY_CLAIM|MARKETING_HYPE|Claim one|Notes.|https://x.com|2\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> claims = adapter.classifyClaims(
                List.of(buildArticle("art-1"), buildArticle("art-2")));

        assertThat(claims).hasSize(1);
        assertThat(claims.get(0).articleId()).isEqualTo("art-2");
    }

    @Test
    void articleId_inventedId_fallsBackToSourceUrlMatch_thenNull() {
        String response = "CLAIM_RESULTS:\n" +
                "COMPANY|TYPE|VERDICT|CLAIM_TEXT|EVIDENCE_NOTES|SOURCE_URL|ARTICLE_ID\n" +
                "OpenAI|CAPABILITY_CLAIM|MARKETING_HYPE|By url|Notes.|https://example.com/art-1|417927\n" +
                "Google|CAPABILITY_CLAIM|MARKETING_HYPE|No match|Notes.|https://other.com/z|417927\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> claims = adapter.classifyClaims(List.of(buildArticle("art-1")));

        assertThat(claims).hasSize(2);
        assertThat(claims.get(0).articleId()).isEqualTo("art-1");
        assertThat(claims.get(1).articleId()).isNull();
    }

    @Test
    void emptyResponse_returnsEmptyList() {
        when(callSpec.content()).thenReturn("No relevant claims found.");

        List<FrontierClaim> claims = adapter.classifyClaims(List.of(buildArticle("art-1")));

        assertThat(claims).isEmpty();
    }

    @Test
    void malformedLines_areSkippedGracefully() {
        String response = "CLAIM_RESULTS:\n" +
                "COMPANY|TYPE|VERDICT|CLAIM_TEXT|EVIDENCE_NOTES|SOURCE_URL|ARTICLE_ID\n" +
                "OnlyOneField\n" +
                "OpenAI|CAPABILITY_CLAIM|MARKETING_HYPE|Valid claim|Notes.|https://x.com|art-1\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> claims = adapter.classifyClaims(List.of(buildArticle("art-1")));

        assertThat(claims).hasSize(1);
        assertThat(claims.get(0).claimText()).isEqualTo("Valid claim");
    }

    @Test
    void unknownVerdictString_defaultsToAllegedUnverified() {
        String response = "CLAIM_RESULTS:\n" +
                "COMPANY|TYPE|VERDICT|CLAIM_TEXT|EVIDENCE_NOTES|SOURCE_URL|ARTICLE_ID\n" +
                "Google|CAPABILITY_CLAIM|TOTAL_NONSENSE|Gemini is amazing|Some notes.|https://g.com|art-1\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> claims = adapter.classifyClaims(List.of(buildArticle("art-1")));

        assertThat(claims).hasSize(1);
        assertThat(claims.get(0).verdict()).isEqualTo(ClaimVerdict.ALLEGED_UNVERIFIED);
    }

    @Test
    void batchLimitRespected_twoBatchesForElevenArticles() {
        List<NewsArticle> articles = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            articles.add(buildArticle("art-" + i));
        }

        String response = "CLAIM_RESULTS:\n" +
                "COMPANY|TYPE|VERDICT|CLAIM_TEXT|EVIDENCE_NOTES|SOURCE_URL|ARTICLE_ID\n" +
                "OpenAI|CAPABILITY_CLAIM|MARKETING_HYPE|Claim text|Notes.|https://x.com|art-0\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> claims = adapter.classifyClaims(articles);

        // 11 articles → 2 batches → 2 LLM calls → 2 claims (one per batch response)
        assertThat(claims).hasSize(2);
    }

    @Test
    void llmCallFailure_returnsEmptyForBatch() {
        when(callSpec.content()).thenThrow(new RuntimeException("API error"));

        List<FrontierClaim> claims = adapter.classifyClaims(List.of(buildArticle("art-1")));

        assertThat(claims).isEmpty();
    }

    @Test
    void claimWithMissingOptionalFields_isStillParsed() {
        String response = "CLAIM_RESULTS:\n" +
                "COMPANY|TYPE|VERDICT|CLAIM_TEXT\n" +
                "Anthropic|SAFETY_CLAIM|EVIDENCE_BACKED|Claude is safe\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> claims = adapter.classifyClaims(List.of(buildArticle("art-1")));

        assertThat(claims).hasSize(1);
        assertThat(claims.get(0).evidenceNotes()).isNull();
        assertThat(claims.get(0).sourceUrl()).isNull();
    }

    // -------------------------------------------------------------------------
    // detectContradictions()
    // -------------------------------------------------------------------------

    @Test
    void detectContradictions_marksConflictingClaimAsContradicted() {
        FrontierClaim newClaim = buildClaim("id-new", "OpenAI", ClaimVerdict.ALLEGED_UNVERIFIED,
                "GPT-5 achieves 99% accuracy on MedQA");
        FrontierClaim priorClaim = buildClaim("id-prior", "OpenAI", ClaimVerdict.ALLEGED_UNVERIFIED,
                "GPT-5 achieves 70% accuracy on MedQA");

        String response = "CONTRADICTION_RESULTS:\n" +
                "CLAIM_ID|VERDICT|CONTRADICTION_NOTE\n" +
                "id-new|CONTRADICTED|Prior claim stated 70%, new claim states 99%\n";
        when(callSpec.content()).thenReturn(response);

        List<FrontierClaim> result = adapter.detectContradictions(List.of(newClaim), List.of(priorClaim));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).verdict()).isEqualTo(ClaimVerdict.CONTRADICTED);
        assertThat(result.get(0).evidenceNotes()).contains("70%");
    }

    @Test
    void detectContradictions_noConflicts_returnsUnchanged() {
        FrontierClaim newClaim = buildClaim("id-new", "Anthropic", ClaimVerdict.ALLEGED_UNVERIFIED,
                "Claude 4 passes bar exam");
        FrontierClaim priorClaim = buildClaim("id-prior", "Anthropic", ClaimVerdict.ALLEGED_UNVERIFIED,
                "Claude 3 passes bar exam");

        when(callSpec.content()).thenReturn("CONTRADICTION_RESULTS:\n");

        List<FrontierClaim> result = adapter.detectContradictions(List.of(newClaim), List.of(priorClaim));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).verdict()).isEqualTo(ClaimVerdict.ALLEGED_UNVERIFIED);
    }

    @Test
    void detectContradictions_llmFailure_returnsNewClaimsUnchanged() {
        FrontierClaim newClaim = buildClaim("id-new", "Google", ClaimVerdict.ALLEGED_UNVERIFIED, "Gemini is best");
        when(callSpec.content()).thenThrow(new RuntimeException("timeout"));

        List<FrontierClaim> result = adapter.detectContradictions(List.of(newClaim), List.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).verdict()).isEqualTo(ClaimVerdict.ALLEGED_UNVERIFIED);
    }

    private FrontierClaim buildClaim(String id, String company, ClaimVerdict verdict, String text) {
        return new FrontierClaim(id, company, text, null, null, null,
                ClaimType.CAPABILITY_CLAIM, verdict, null, null, null, null, null, Instant.now(), null,
                null, null, null);
    }

    // --- parseEvidenceNotes tests ---

    @Test
    void parseEvidenceNotes_fullStructuredPrefix_extractsAllFields() {
        String raw = "[SEVERITY:SEVERE] [CONTEXT:CLINICAL] [TRIGGER:\"detects sepsis 6 hours earlier\"] Specific clinical outcome claim with no peer-reviewed trial.";
        ClaimClassifierAdapter.ParsedNotes parsed = adapter.parseEvidenceNotes(raw);

        assertThat(parsed.severity()).isEqualTo(HypeSeverity.SEVERE);
        assertThat(parsed.context()).isEqualTo(DeploymentContext.CLINICAL);
        assertThat(parsed.triggerPhrase()).isEqualTo("detects sepsis 6 hours earlier");
        assertThat(parsed.rationale()).isEqualTo("Specific clinical outcome claim with no peer-reviewed trial.");
    }

    @Test
    void parseEvidenceNotes_naValues_returnNull() {
        String raw = "[SEVERITY:N/A] [CONTEXT:GENERAL] [TRIGGER:N/A] Self-reported benchmark, no independent verification.";
        ClaimClassifierAdapter.ParsedNotes parsed = adapter.parseEvidenceNotes(raw);

        assertThat(parsed.severity()).isNull();
        assertThat(parsed.triggerPhrase()).isNull();
        assertThat(parsed.context()).isEqualTo(DeploymentContext.GENERAL);
        assertThat(parsed.rationale()).isEqualTo("Self-reported benchmark, no independent verification.");
    }

    @Test
    void parseEvidenceNotes_noPrefix_returnsRawAsRationale() {
        String raw = "Plain rationale with no structured prefix.";
        ClaimClassifierAdapter.ParsedNotes parsed = adapter.parseEvidenceNotes(raw);

        assertThat(parsed.severity()).isNull();
        assertThat(parsed.context()).isNull();
        assertThat(parsed.triggerPhrase()).isNull();
        assertThat(parsed.rationale()).isEqualTo(raw);
    }

    @Test
    void parseEvidenceNotes_unknownSeverity_returnsNull() {
        String raw = "[SEVERITY:EXTREME] [CONTEXT:OPERATIONAL] [TRIGGER:\"phrase\"] Rationale.";
        ClaimClassifierAdapter.ParsedNotes parsed = adapter.parseEvidenceNotes(raw);

        assertThat(parsed.severity()).isNull();
        assertThat(parsed.context()).isEqualTo(DeploymentContext.OPERATIONAL);
        assertThat(parsed.triggerPhrase()).isEqualTo("phrase");
    }

    @Test
    void parseEvidenceNotes_nullInput_returnsEmptyRecord() {
        ClaimClassifierAdapter.ParsedNotes parsed = adapter.parseEvidenceNotes(null);

        assertThat(parsed.severity()).isNull();
        assertThat(parsed.context()).isNull();
        assertThat(parsed.triggerPhrase()).isNull();
        assertThat(parsed.rationale()).isNull();
    }

    @Test
    void parseEvidenceNotes_missingTrigger_handledGracefully() {
        String raw = "[SEVERITY:MODERATE] [CONTEXT:OPERATIONAL] Reduces admin burden by 50%, no cited study.";
        ClaimClassifierAdapter.ParsedNotes parsed = adapter.parseEvidenceNotes(raw);

        assertThat(parsed.severity()).isEqualTo(HypeSeverity.MODERATE);
        assertThat(parsed.context()).isEqualTo(DeploymentContext.OPERATIONAL);
        assertThat(parsed.triggerPhrase()).isNull();
        assertThat(parsed.rationale()).isEqualTo("Reduces admin burden by 50%, no cited study.");
    }

    private NewsArticle buildArticle(String id) {
        return new NewsArticle(id, "AI News", URI.create("https://example.com/" + id),
                "Body text", "AI", null, 1L, "Source", "INDUSTRY", 0.5, null);
    }

    @org.junit.jupiter.api.Test
    void isSentinelCompany_catchesPlaceholderNamesButNotRealCompanies() {
        for (String s : new String[]{"No_extractable_claims", "No_qualifying_claims", "N/a", "N/A", "None", "unknown", ""}) {
            org.assertj.core.api.Assertions.assertThat(ClaimClassifierAdapter.isSentinelCompany(s)).as(s).isTrue();
        }
        for (String s : new String[]{"OpenAI", "Anthropic", "Nuance", "Nabla"}) {
            org.assertj.core.api.Assertions.assertThat(ClaimClassifierAdapter.isSentinelCompany(s)).as(s).isFalse();
        }
    }
}
