package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationClassificationPort;
import com.wgblackmon.aihealthcare.domain.service.CompanyAliasResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Calls Anthropic Claude to classify a {@link NewsArticle} as a payer/
 * prior-authorization AI litigation case. Returns a {@link PayerLitigationEvent}
 * with {@code caseStatus = PENDING_REVIEW} on HIGH/MEDIUM confidence hits, or
 * {@code Optional.empty()} otherwise. Mirrors {@code LiabilityClassificationAdapter}.
 *
 * <p>Body text is truncated to {@value #BODY_CHAR_LIMIT} characters before
 * sending to keep per-call token cost low.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-05
 * @updated 2026-12-11
 */
@Slf4j
@Component
public class PayerLitigationClassificationAdapter implements PayerLitigationClassificationPort {

    static final int BODY_CHAR_LIMIT = 2000;

    private final ChatClient chatClient;
    private final String     classificationModel;
    private final String     promptTemplate;
    private final ObjectMapper objectMapper;

    public PayerLitigationClassificationAdapter(
            ChatClient.Builder chatClientBuilder,
            @Value("${aihealthcare.payer-litigation.classification-model:claude-haiku-4-5-20251001}") String classificationModel,
            @Value("classpath:prompts/payer-litigation-classify.txt") Resource promptResource,
            ObjectMapper objectMapper) throws IOException {
        log.debug("PayerLitigationClassificationAdapter() | classificationModel={}", classificationModel);
        this.chatClient          = chatClientBuilder.build();
        this.classificationModel = classificationModel;
        this.promptTemplate      = StreamUtils.copyToString(promptResource.getInputStream(), StandardCharsets.UTF_8);
        this.objectMapper        = objectMapper;
    }

    @Override
    public Optional<PayerLitigationEvent> classify(NewsArticle article) {
        log.debug("classify() | articleId={}, title={}", article.articleId(), article.title());

        String body = article.bodyText() != null
                ? article.bodyText().substring(0, Math.min(article.bodyText().length(), BODY_CHAR_LIMIT))
                : "";
        String prompt = promptTemplate
                .replace("{title}", article.title() != null ? article.title() : "")
                .replace("{body}", body);

        String raw;
        try {
            raw = chatClient.prompt()
                    .options(AnthropicChatOptions.builder()
                            .model(classificationModel)
                            .maxTokens(512)
                            .build())
                    .user(prompt)
                    .call()
                    .content();
        } catch (Exception e) {
            log.warn("classify() | LLM call failed for articleId={}: {}", article.articleId(), e.getMessage());
            log.debug("classify() | return=empty (LLM error)");
            return Optional.empty();
        }

        log.debug("classify() | raw response length={}", raw != null ? raw.length() : 0);

        ClassificationResponse response;
        try {
            response = objectMapper.readValue(extractJson(raw), ClassificationResponse.class);
        } catch (Exception e) {
            log.warn("classify() | JSON parse failed for articleId={}: {}", article.articleId(), e.getMessage());
            log.debug("classify() | return=empty (parse error)");
            return Optional.empty();
        }

        if (!response.isCase || "LOW".equals(response.confidence)) {
            log.debug("classify() | return=empty (isCase={}, confidence={})", response.isCase, response.confidence);
            return Optional.empty();
        }

        if (response.caseCaption == null || response.caseCaption.isBlank()
                || response.defendant == null || response.defendant.isBlank()) {
            log.debug("classify() | return=empty (missing required caseCaption/defendant)");
            return Optional.empty();
        }

        DefendantType defendantType = null;
        try {
            if (response.defendantType != null && !"null".equalsIgnoreCase(response.defendantType)) {
                defendantType = DefendantType.valueOf(response.defendantType);
            }
        } catch (IllegalArgumentException e) {
            log.debug("classify() | unknown defendantType '{}' for articleId={}, leaving null",
                      response.defendantType, article.articleId());
        }

        String sourceUrl = article.url() != null ? article.url().toString() : null;
        Instant now = Instant.now();

        PayerLitigationEvent event = new PayerLitigationEvent(
                UUID.randomUUID().toString(),
                truncate(response.caseCaption, 500),
                truncate(response.court, 200),
                parseDate(response.filingDate),
                truncate(response.caseNumber, 100),
                truncate(response.plaintiff, 500),
                CompanyAliasResolver.resolveAlias(truncate(response.defendant, 500)),
                defendantType,
                truncate(response.aiSystemName, 200),
                response.allegedErrorRate,
                truncate(response.claimsAtIssue, 1000),
                PayerCaseStatus.PENDING_REVIEW,
                truncate(sourceUrl, 2000),
                truncate(article.title(), 500),
                "Auto-proposed by LLM classifier (confidence=" + response.confidence + ")",
                article.articleId(),
                now,
                now
        );

        log.debug("classify() | return=event caseCaption={}, confidence={}",
                  event.caseCaption(), response.confidence);
        return Optional.of(event);
    }

    private String extractJson(String raw) {
        if (raw == null) return "{}";
        String stripped = raw
                .replaceAll("(?s)```json\\s*", "")
                .replaceAll("(?s)```\\s*", "")
                .trim();
        int start = stripped.indexOf('{');
        int end   = stripped.lastIndexOf('}');
        return (start >= 0 && end > start) ? stripped.substring(start, end + 1) : stripped;
    }

    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank() || "null".equalsIgnoreCase(dateStr)) return null;
        try {
            return LocalDate.parse(dateStr);
        } catch (Exception e) {
            log.debug("parseDate() | could not parse '{}': {}", dateStr, e.getMessage());
            return null;
        }
    }

    private String truncate(String value, int max) {
        if (value == null || "null".equalsIgnoreCase(value)) return null;
        return value.length() > max ? value.substring(0, max) : value;
    }

    // -------------------------------------------------------------------------
    // Internal DTO for Jackson deserialization — not part of the domain
    // -------------------------------------------------------------------------

    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ClassificationResponse {
        public boolean isCase;
        public String  confidence;
        public String  caseCaption;
        public String  defendant;
        public String  defendantType;
        public String  plaintiff;
        public String  court;
        public String  caseNumber;
        public String  filingDate;
        public String  aiSystemName;
        public Double  allegedErrorRate;
        public String  claimsAtIssue;
    }
}
