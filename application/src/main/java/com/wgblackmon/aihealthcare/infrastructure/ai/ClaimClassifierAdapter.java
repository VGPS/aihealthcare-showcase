package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.DeploymentContext;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.HypeSeverity;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.ClaimClassifierPort;
import com.wgblackmon.aihealthcare.domain.service.CompanyAliasResolver;
import com.wgblackmon.aihealthcare.infrastructure.config.PromptLoaderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM-powered adapter implementing {@link ClaimClassifierPort}.
 *
 * <p>Articles are sent to the Claude LLM in batches of up to
 * {@value #BATCH_SIZE}. The structured {@code CLAIM_RESULTS:} block in
 * each response is parsed into {@link FrontierClaim} records. Malformed
 * lines are logged at WARN and skipped — they never abort the batch.
 *
 * <p>Response line format (pipe-delimited):
 * {@code COMPANY|TYPE|VERDICT|CLAIM_TEXT|EVIDENCE_NOTES|SOURCE_URL|ARTICLE_ID|METRIC|VALUE|UNIT}
 *
 * <p>Uses {@code aihealthcare.ai.claim-classifier-model} (Sonnet by default) —
 * verdict judgment (MARKETING_HYPE vs ALLEGED_UNVERIFIED) requires reasoning
 * depth beyond Haiku's literal pattern-matching. Override to Haiku in YAML to
 * reduce cost if quality is acceptable.
 *
 * @author  Bill Blackmon
 * @version 1.3
 * @since   2026-10-05
 * @updated 2026-12-24 - broader sentinel-company filter (No_extractable_claims, N/A, ...)
 */
@Slf4j
@Component
public class ClaimClassifierAdapter implements ClaimClassifierPort {

    static final int BATCH_SIZE = 10;

    private static final Pattern EVIDENCE_PREFIX = Pattern.compile(
            "\\[SEVERITY:([^\\]]+)\\]\\s*\\[CONTEXT:([^\\]]+)\\]\\s*(?:\\[TRIGGER:([^\\]]+)\\]\\s*)?(.*)",
            Pattern.DOTALL);

    record ParsedNotes(
            HypeSeverity severity,
            DeploymentContext context,
            String triggerPhrase,
            String rationale
    ) {}

    private final ChatClient chatClient;
    private final PromptLoaderService promptLoaderService;

    public ClaimClassifierAdapter(ChatClient.Builder chatClientBuilder,
                                   PromptLoaderService promptLoaderService,
                                   @Value("${aihealthcare.ai.claim-classifier-model:claude-sonnet-4-6}") String claimClassifierModel) {
        log.debug("ClaimClassifierAdapter() | claimClassifierModel={}", claimClassifierModel);
        this.chatClient = chatClientBuilder
                .defaultOptions(AnthropicChatOptions.builder().model(claimClassifierModel).build())
                .build();
        this.promptLoaderService = promptLoaderService;
    }

    @Override
    public List<FrontierClaim> classifyClaims(List<NewsArticle> articles) {
        log.debug("classifyClaims() | articles={}", articles.size());

        List<FrontierClaim> allClaims = new ArrayList<>();

        for (int i = 0; i < articles.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, articles.size());
            List<NewsArticle> batch = articles.subList(i, end);
            List<FrontierClaim> batchClaims = classifyBatch(batch);
            allClaims.addAll(batchClaims);
        }

        log.debug("classifyClaims() | return={} claims", allClaims.size());
        return allClaims;
    }

    @Override
    public List<FrontierClaim> detectContradictions(List<FrontierClaim> newClaims,
                                                     List<FrontierClaim> priorClaims) {
        log.debug("detectContradictions() | newClaims={}, priorClaims={}", newClaims.size(), priorClaims.size());

        String promptTemplate = promptLoaderService.load("claim-contradiction.txt");
        String newBlock  = buildClaimBlock(newClaims, "NEW");
        String priorBlock = buildClaimBlock(priorClaims, "PRIOR");
        String prompt = promptTemplate
                .replace("{newClaimsBlock}", newBlock)
                .replace("{priorClaimsBlock}", priorBlock);

        String response;
        try {
            response = chatClient.prompt(prompt).call().content();
        } catch (Exception e) {
            log.warn("detectContradictions() | LLM call failed: {}, returning new claims unchanged", e.getMessage());
            return newClaims;
        }

        List<FrontierClaim> result = applyContradictionResults(response, newClaims);
        log.debug("detectContradictions() | return={} claims ({} contradictions found)",
                result.size(), result.stream().filter(c -> c.verdict() == ClaimVerdict.CONTRADICTED).count());
        return result;
    }

    private String buildClaimBlock(List<FrontierClaim> claims, String label) {
        StringBuilder sb = new StringBuilder();
        for (FrontierClaim c : claims) {
            sb.append("[").append(label).append("|").append(c.claimId()).append("] ")
              .append(c.company()).append(" — ").append(c.claimText());
            if (c.evidenceNotes() != null && !c.evidenceNotes().isBlank()) {
                sb.append(" (evidence: ").append(c.evidenceNotes()).append(")");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private List<FrontierClaim> applyContradictionResults(String response, List<FrontierClaim> newClaims) {
        if (response == null || !response.contains("CONTRADICTION_RESULTS:")) {
            log.debug("applyContradictionResults() | no CONTRADICTION_RESULTS block, returning unchanged");
            return newClaims;
        }

        List<String> contradictedIds = new ArrayList<>();
        java.util.Map<String, String> contradictionNotes = new java.util.HashMap<>();
        boolean inBlock = false;

        for (String line : response.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.equals("CONTRADICTION_RESULTS:")) { inBlock = true; continue; }
            if (!inBlock || trimmed.isEmpty() || trimmed.startsWith("CLAIM_ID|")) continue;

            String[] parts = trimmed.split("\\|", -1);
            if (parts.length >= 2 && "CONTRADICTED".equalsIgnoreCase(parts[1].trim())) {
                String id = parts[0].trim();
                contradictedIds.add(id);
                if (parts.length >= 3) {
                    contradictionNotes.put(id, parts[2].trim());
                }
            }
        }

        if (contradictedIds.isEmpty()) {
            return newClaims;
        }

        List<FrontierClaim> updated = new ArrayList<>();
        for (FrontierClaim c : newClaims) {
            if (contradictedIds.contains(c.claimId())) {
                String note = contradictionNotes.getOrDefault(c.claimId(), c.evidenceNotes());
                updated.add(new FrontierClaim(c.claimId(), c.company(), c.claimText(),
                        c.claimDate(), c.sourceUrl(), c.sourceTitle(),
                        c.claimType(), ClaimVerdict.CONTRADICTED, note,
                        c.hypeSeverity(), c.triggeringPhrase(), c.deploymentContext(),
                        c.articleId(), c.detectedAt(), c.lastReviewedAt(),
                        c.claimedMetric(), c.claimedValue(), c.claimedUnit()));
            } else {
                updated.add(c);
            }
        }
        return updated;
    }

    private List<FrontierClaim> classifyBatch(List<NewsArticle> batch) {
        log.debug("classifyBatch() | batchSize={}", batch.size());

        String promptTemplate = promptLoaderService.load("claim-classifier.txt");
        String articleList = buildNumberedList(batch);
        String prompt = promptTemplate
                .replace("{articleCount}", String.valueOf(batch.size()))
                .replace("{numberedArticleList}", articleList);

        String response;
        try {
            response = chatClient.prompt(prompt).call().content();
        } catch (Exception e) {
            log.warn("classifyBatch() | LLM call failed: {}", e.getMessage());
            return List.of();
        }

        List<FrontierClaim> claims = parseResponse(response, batch);
        log.debug("classifyBatch() | return={} claims from batch", claims.size());
        return claims;
    }

    private String buildNumberedList(List<NewsArticle> articles) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < articles.size(); i++) {
            NewsArticle a = articles.get(i);
            sb.append("[").append(i + 1).append("] ")
              .append("Title: ").append(a.title()).append("\n")
              .append("ArticleId: ").append(a.articleId()).append("\n")
              .append("URL: ").append(a.url()).append("\n");
            if (a.bodyText() != null && !a.bodyText().isBlank()) {
                String body = a.bodyText().length() > 500
                        ? a.bodyText().substring(0, 500) : a.bodyText();
                sb.append("Body: ").append(body).append("\n");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    /**
     * Maps the model's ARTICLE_ID cell to a real article id from this batch. The model sometimes
     * returns the article's list position ("5") or a number lifted from a URL instead of the id,
     * so: an id present in the batch is kept; a batch position maps to that article; otherwise the
     * claim's SOURCE_URL is matched against the batch; anything else yields null (the column is nullable).
     */
    static String resolveArticleId(String raw, String sourceUrl, List<NewsArticle> batch) {
        String id = raw == null ? "" : raw.trim().replaceAll("^\\[|\\]$", "").trim();
        for (NewsArticle a : batch) {
            if (!id.isEmpty() && a.articleId().equals(id)) {
                return a.articleId();
            }
        }
        if (id.matches("\\d{1,4}")) {
            int position = Integer.parseInt(id);
            if (position >= 1 && position <= batch.size()) {
                return batch.get(position - 1).articleId();
            }
        }
        if (sourceUrl != null && !sourceUrl.isBlank()) {
            for (NewsArticle a : batch) {
                if (a.url() != null && a.url().toString().equals(sourceUrl.trim())) {
                    return a.articleId();
                }
            }
        }
        return null;
    }

    private List<FrontierClaim> parseResponse(String response, List<NewsArticle> batch) {
        log.debug("parseResponse() | responseLength={}", response == null ? 0 : response.length());

        if (response == null || !response.contains("CLAIM_RESULTS:")) {
            log.debug("parseResponse() | no CLAIM_RESULTS block found");
            return List.of();
        }

        List<FrontierClaim> claims = new ArrayList<>();
        boolean inBlock = false;
        Instant now = Instant.now();

        for (String line : response.split("\n")) {
            String trimmed = line.trim();

            if (trimmed.equals("CLAIM_RESULTS:")) {
                inBlock = true;
                continue;
            }
            if (!inBlock || trimmed.isEmpty() || trimmed.startsWith("COMPANY|")) {
                continue;
            }

            String[] parts = trimmed.split("\\|", -1);
            if (parts.length < 4) {
                log.warn("parseResponse() | skipping malformed line: {}", trimmed);
                continue;
            }

            try {
                String company = CompanyAliasResolver.canonicalizeWithTitleCaseFallback(parts[0].trim());
                if (isSentinelCompany(company)) {
                    log.debug("parseResponse() | skipping sentinel company: {}", company);
                    continue;
                }
                ClaimType claimType = parseClaimType(parts[1].trim());
                ClaimVerdict verdict = parseVerdict(parts[2].trim());
                String claimText = parts[3].trim();
                String rawNotes = parts.length > 4 ? parts[4].trim() : null;
                String sourceUrl = parts.length > 5 && !parts[5].trim().isEmpty() ? parts[5].trim() : null;
                String articleId = resolveArticleId(
                        parts.length > 6 ? parts[6].trim() : null, sourceUrl, batch);

                if (company.isBlank() || claimText.isBlank()) {
                    log.warn("parseResponse() | skipping line with blank company or claimText");
                    continue;
                }

                ParsedNotes parsed = parseEvidenceNotes(rawNotes);

                String metric = parts.length > 7 && !parts[7].trim().isEmpty() ? parts[7].trim() : null;
                String value = parts.length > 8 && !parts[8].trim().isEmpty() ? parts[8].trim() : null;
                String unit = parts.length > 9 && !parts[9].trim().isEmpty() ? parts[9].trim() : null;

                FrontierClaim claim = new FrontierClaim(
                        UUID.randomUUID().toString(),
                        company,
                        claimText,
                        null,
                        sourceUrl,
                        null,
                        claimType,
                        verdict,
                        parsed.rationale(),
                        parsed.severity(),
                        parsed.triggerPhrase(),
                        parsed.context(),
                        articleId,
                        now,
                        null,
                        metric,
                        value,
                        unit
                );
                claims.add(claim);

            } catch (Exception e) {
                log.warn("parseResponse() | skipping line due to parse error: {} — {}", trimmed, e.getMessage());
            }
        }

        log.debug("parseResponse() | return={} claims", claims.size());
        return claims;
    }

    private ClaimType parseClaimType(String raw) {
        try {
            return ClaimType.valueOf(raw.toUpperCase().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            log.warn("parseClaimType() | unknown type '{}', defaulting to CAPABILITY_CLAIM", raw);
            return ClaimType.CAPABILITY_CLAIM;
        }
    }

    private ClaimVerdict parseVerdict(String raw) {
        try {
            return ClaimVerdict.valueOf(raw.toUpperCase().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            log.warn("parseVerdict() | unknown verdict '{}', defaulting to ALLEGED_UNVERIFIED", raw);
            return ClaimVerdict.ALLEGED_UNVERIFIED;
        }
    }

    ParsedNotes parseEvidenceNotes(String raw) {
        log.debug("parseEvidenceNotes() | raw={}", raw);
        if (raw == null || raw.isBlank()) {
            log.debug("parseEvidenceNotes() | return=empty");
            return new ParsedNotes(null, null, null, raw);
        }
        Matcher m = EVIDENCE_PREFIX.matcher(raw);
        if (!m.matches()) {
            log.debug("parseEvidenceNotes() | no structured prefix, returning raw as rationale");
            return new ParsedNotes(null, null, null, raw);
        }
        HypeSeverity severity = parseHypeSeverity(m.group(1));
        DeploymentContext context = parseDeploymentContext(m.group(2));
        String triggerPhrase = cleanTriggerPhrase(m.group(3));
        String rationale = m.group(4) == null ? null : m.group(4).trim();
        if (rationale != null && rationale.isBlank()) rationale = null;
        ParsedNotes result = new ParsedNotes(severity, context, triggerPhrase, rationale);
        log.debug("parseEvidenceNotes() | return={}", result);
        return result;
    }

    private HypeSeverity parseHypeSeverity(String raw) {
        if (raw == null) return null;
        try {
            return HypeSeverity.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            log.debug("parseHypeSeverity() | unknown value '{}', returning null", raw);
            return null;
        }
    }

    private DeploymentContext parseDeploymentContext(String raw) {
        if (raw == null) return null;
        try {
            return DeploymentContext.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            log.debug("parseDeploymentContext() | unknown value '{}', returning null", raw);
            return null;
        }
    }

    private String cleanTriggerPhrase(String raw) {
        if (raw == null) return null;
        String t = raw.trim();
        if (t.isEmpty() || "N/A".equalsIgnoreCase(t)) return null;
        if (t.length() > 1 && t.charAt(0) == '"' && t.charAt(t.length() - 1) == '"') {
            t = t.substring(1, t.length() - 1).trim();
        }
        return t.isEmpty() ? null : t;
    }


    /**
     * True when the model used the COMPANY column to say "nothing found" instead of naming a company
     * (e.g. No_qualifying_claims, No_extractable_claims, None, N/A). Such rows must never be stored.
     */
    static boolean isSentinelCompany(String company) {
        String k = company == null ? "" : company.toLowerCase().replaceAll("[^a-z]", "");
        return k.isEmpty() || k.startsWith("noqualifying") || k.startsWith("noextractable")
                || k.startsWith("noclaims") || k.equals("none") || k.equals("na")
                || k.equals("unknown") || k.equals("null");
    }
}
