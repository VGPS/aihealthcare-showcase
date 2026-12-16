package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceClassificationPort;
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
 * Calls Anthropic Claude to classify a {@link NewsArticle} as a healthcare
 * workforce displacement event (layoff, offshoring move, or AI-automation
 * job cut). Returns a {@link WorkforceDisplacementEvent} with
 * {@code status = PENDING_REVIEW} on HIGH/MEDIUM confidence hits, or
 * {@code Optional.empty()} otherwise. Mirrors {@code LiabilityClassificationAdapter}.
 *
 * <p>Body text is truncated to {@value #BODY_CHAR_LIMIT} characters before
 * sending to keep per-call token cost low.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Component
public class WorkforceClassificationAdapter implements WorkforceClassificationPort {

    static final int BODY_CHAR_LIMIT = 2000;

    private final ChatClient   chatClient;
    private final String       classificationModel;
    private final String       promptTemplate;
    private final ObjectMapper objectMapper;

    public WorkforceClassificationAdapter(
            ChatClient.Builder chatClientBuilder,
            @Value("${aihealthcare.workforce-displacement.classification-model:claude-haiku-4-5-20251001}") String classificationModel,
            @Value("classpath:prompts/workforce-displacement-classify.txt") Resource promptResource,
            ObjectMapper objectMapper) throws IOException {
        log.debug("WorkforceClassificationAdapter() | classificationModel={}", classificationModel);
        this.chatClient          = chatClientBuilder.build();
        this.classificationModel = classificationModel;
        this.promptTemplate      = StreamUtils.copyToString(promptResource.getInputStream(), StandardCharsets.UTF_8);
        this.objectMapper        = objectMapper;
    }

    @Override
    public Optional<WorkforceDisplacementEvent> classify(NewsArticle article) {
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

        if (!response.isEvent || "LOW".equals(response.confidence)) {
            log.debug("classify() | return=empty (isEvent={}, confidence={})", response.isEvent, response.confidence);
            return Optional.empty();
        }

        WorkforceEventType eventType;
        WorkforceEventStatus status;
        try {
            eventType = WorkforceEventType.valueOf(response.eventType);
            status    = response.status != null ? WorkforceEventStatus.valueOf(response.status) : WorkforceEventStatus.ALLEGED;
        } catch (IllegalArgumentException e) {
            log.warn("classify() | unknown enum for articleId={}: {}", article.articleId(), e.getMessage());
            log.debug("classify() | return=empty (enum error)");
            return Optional.empty();
        }

        String sourceUrl = article.url() != null ? article.url().toString() : null;
        Instant now = Instant.now();

        WorkforceDisplacementEvent event = new WorkforceDisplacementEvent(
                UUID.randomUUID().toString(),
                eventType,
                WorkforceEventStatus.PENDING_REVIEW,
                truncate(response.title, 500),
                CompanyAliasResolver.resolveAlias(truncate(response.company, 500)),
                response.headcountAffected,
                truncate(response.functionAffected, 200),
                truncate(response.destinationCountry, 100),
                truncate(response.vendorInvolved, 500),
                parseDate(response.eventDate),
                truncate(sourceUrl, 2000),
                "Auto-proposed by LLM classifier (confidence=" + response.confidence + ", reported status=" + status + ")",
                now,
                now
        );

        log.debug("classify() | return=event title={}, type={}, confidence={}",
                  event.title(), event.eventType(), response.confidence);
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
        public boolean isEvent;
        public String  confidence;
        public String  eventType;
        public String  status;
        public String  title;
        public String  company;
        public Integer headcountAffected;
        public String  functionAffected;
        public String  destinationCountry;
        public String  vendorInvolved;
        public String  eventDate;
    }
}
