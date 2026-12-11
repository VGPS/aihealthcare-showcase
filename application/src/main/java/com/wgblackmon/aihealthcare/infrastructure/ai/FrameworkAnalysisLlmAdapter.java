package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.FrameworkAnalysis;
import com.wgblackmon.aihealthcare.domain.model.FrameworkDimension;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.FrameworkLlmPort;
import com.wgblackmon.aihealthcare.infrastructure.config.PromptLoaderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Spring AI adapter that implements {@link FrameworkLlmPort} using a
 * large-language model to perform deep healthcare framework competitive
 * analysis across six scored dimensions.
 *
 * <p>Sends up to 50 articles with the framework analysis prompt,
 * parses the structured response to extract dimensional scores,
 * strengths, weaknesses, and recent developments.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-08-03
 * @updated 2026-12-11
 */
@Slf4j
@Component
public class FrameworkAnalysisLlmAdapter implements FrameworkLlmPort {

    private static final int MAX_ARTICLES = 50;
    private static final List<String> KNOWN_HEADERS = List.of(
            "OVERALL_ASSESSMENT", "DIMENSIONS", "STRENGTHS", "WEAKNESSES", "RECENT_DEVELOPMENTS");

    private final ChatClient chatClient;
    private final PromptLoaderService promptLoaderService;

    public FrameworkAnalysisLlmAdapter(ChatClient.Builder chatClientBuilder,
                                       PromptLoaderService promptLoaderService,
                                       @Value("${aihealthcare.ai.classification-model:claude-haiku-4-5}") String classificationModel) {
        log.debug("FrameworkAnalysisLlmAdapter() | chatClientBuilder={}, promptLoaderService={}, classificationModel={}",
                  chatClientBuilder, promptLoaderService.getClass().getSimpleName(), classificationModel);
        this.chatClient = chatClientBuilder
                .defaultOptions(AnthropicChatOptions.builder().model(classificationModel).build())
                .build();
        this.promptLoaderService = promptLoaderService;
        log.debug("FrameworkAnalysisLlmAdapter() | return=void");
    }

    @Override
    public FrameworkAnalysis analyze(String companySlug, String companyName,
                                     List<NewsArticle> articles) {
        log.debug("analyze() | companySlug={}, companyName={}, articleCount={}",
                  companySlug, companyName, articles.size());

        if (articles == null || articles.isEmpty()) {
            log.debug("analyze() | return=null (no articles)");
            return null;
        }

        List<NewsArticle> capped = articles;
        if (articles.size() > MAX_ARTICLES) {
            capped = articles.subList(0, MAX_ARTICLES);
        }

        String prompt = buildPrompt(capped, companyName);

        String response;
        try {
            response = chatClient.prompt(prompt).call().content();
        } catch (Exception e) {
            log.warn("analyze() | LLM call failed for {}: {}", companyName, e.getMessage());
            log.debug("analyze() | return=null (LLM error)");
            return null;
        }

        if (response == null || response.isBlank()) {
            log.warn("analyze() | Empty LLM response for {}", companyName);
            log.debug("analyze() | return=null (empty response)");
            return null;
        }

        log.debug("analyze() | LLM response length={} chars", response.length());
        FrameworkAnalysis result = parseResponse(response, companySlug, companyName, capped.size());
        log.debug("analyze() | return={}", result != null ? result.companySlug() : "null");
        return result;
    }

    String buildPrompt(List<NewsArticle> articles, String companyName) {
        log.debug("buildPrompt() | articleCount={}, companyName={}", articles.size(), companyName);

        String template = promptLoaderService.load("framework-analysis.txt");

        StringBuilder numberedList = new StringBuilder();
        for (int i = 0; i < articles.size(); i++) {
            NewsArticle article = articles.get(i);
            numberedList.append("[").append(i + 1).append("] ");
            numberedList.append(article.title());
            if (article.bodyText() != null && !article.bodyText().isBlank()) {
                String snippet = article.bodyText();
                if (snippet.length() > 500) {
                    snippet = snippet.substring(0, 500) + "...";
                }
                numberedList.append("\n    ").append(snippet);
            }
            numberedList.append("\n\n");
        }

        String result = template
                .replace("{companyName}", companyName)
                .replace("{numberedArticleList}", numberedList.toString().trim());

        log.debug("buildPrompt() | return=prompt ({} chars)", result.length());
        return result;
    }

    FrameworkAnalysis parseResponse(String response, String companySlug,
                                    String companyName, int articleCount) {
        log.debug("parseResponse() | responseLength={}, companySlug={}",
                  response.length(), companySlug);

        response = normalizeMarkdownNoise(response);

        String overallAssessment = extractSection(response, "OVERALL_ASSESSMENT:", "DIMENSIONS:");
        List<FrameworkDimension> dimensions = parseDimensions(response);
        List<String> strengths = parseBulletSection(response, "STRENGTHS:", "WEAKNESSES:");
        List<String> weaknesses = parseBulletSection(response, "WEAKNESSES:", "RECENT_DEVELOPMENTS:");
        List<String> recentDevelopments = parseBulletSection(response, "RECENT_DEVELOPMENTS:", null);

        if (dimensions.isEmpty()) {
            // A missing/malformed OVERALL_ASSESSMENT section is tolerated below (the
            // domain record just gets a placeholder string); a radar chart with zero
            // scored dimensions is never useful, so only that case is a hard failure.
            log.warn("parseResponse() | failed to parse essential sections for {}", companySlug);
            log.debug("parseResponse() | return=null (parse failure)");
            return null;
        }
        if (overallAssessment.isBlank()) {
            // FrameworkAnalysis's compact constructor requires a non-blank assessment;
            // six parsed dimension scores are still worth keeping even when the model
            // dropped or mangled this one section.
            log.warn("parseResponse() | OVERALL_ASSESSMENT missing/blank for {}, using placeholder", companySlug);
            overallAssessment = "No assessment summary was returned for this analysis.";
        }

        int overallScore = 0;
        for (FrameworkDimension dim : dimensions) {
            overallScore += dim.score();
        }
        if (!dimensions.isEmpty()) {
            overallScore = overallScore / dimensions.size();
        }

        FrameworkAnalysis result = new FrameworkAnalysis(
                companySlug, companyName, overallAssessment,
                dimensions, strengths, weaknesses, recentDevelopments,
                overallScore, articleCount, List.of(), Instant.now());

        log.debug("parseResponse() | return={} (overallScore={}, dimensions={})",
                  companySlug, overallScore, dimensions.size());
        return result;
    }

    /**
     * Strips Markdown artifacts the model occasionally emits despite the
     * prompt's plain-text instruction ("#"/"##" headers, "**bold**" wrapping,
     * "---" horizontal rules) and rewrites de-hashed heading lines back to the
     * canonical "HEADER:" form expected by {@link #extractSection}, so a
     * Markdown-formatted response still parses instead of failing silently.
     */
    private String normalizeMarkdownNoise(String response) {
        StringBuilder out = new StringBuilder();
        for (String rawLine : response.split("\n")) {
            String line = rawLine.replace("**", "").replace("__", "");
            String trimmedCheck = line.trim();
            if (isHorizontalRule(trimmedCheck)) {
                continue;
            }
            String deHeadered = trimmedCheck.replaceAll("^#{1,6}\\s*", "");
            // Compare on a space/underscore/colon-insensitive key so a model that writes
            // "Overall Assessment" or "Overall Assessment:" (instead of the exact
            // "OVERALL_ASSESSMENT:" the prompt specifies) still normalizes to the
            // canonical form extractSection() looks for.
            String headerKey = deHeadered.replaceAll("[_:\\s]+", " ").trim().toUpperCase();
            for (String header : KNOWN_HEADERS) {
                if (headerKey.equals(header.replace('_', ' '))) {
                    deHeadered = header + ":";
                    break;
                }
            }
            out.append(deHeadered).append('\n');
        }
        return out.toString();
    }

    private boolean isHorizontalRule(String line) {
        return line.matches("^[-*_]{3,}$");
    }

    private String extractSection(String response, String startMarker, String endMarker) {
        int startIdx = response.indexOf(startMarker);
        if (startIdx < 0) {
            return "";
        }
        startIdx += startMarker.length();

        int endIdx = endMarker != null ? response.indexOf(endMarker, startIdx) : response.length();
        if (endIdx < 0) {
            endIdx = response.length();
        }

        return response.substring(startIdx, endIdx).trim();
    }

    private List<FrameworkDimension> parseDimensions(String response) {
        List<FrameworkDimension> dimensions = new ArrayList<>();
        String section = extractSection(response, "DIMENSIONS:", "STRENGTHS:");

        String[] lines = section.split("\n");
        String pendingName = null;
        int pendingScore = -1;
        StringBuilder pendingRationale = new StringBuilder();

        for (int i = 0; i <= lines.length; i++) {
            String trimmed = i < lines.length ? lines[i].trim() : "";
            boolean isBracketLine = trimmed.startsWith("[") && trimmed.contains("]");

            if (isBracketLine || i == lines.length) {
                if (pendingName != null) {
                    String rationale = pendingRationale.toString().trim();
                    if (rationale.isEmpty()) {
                        rationale = "No rationale provided";
                    }
                    dimensions.add(new FrameworkDimension(pendingName, pendingScore, rationale));
                }
                pendingName = null;
                pendingScore = -1;
                pendingRationale.setLength(0);
            }

            if (!isBracketLine) {
                if (pendingName != null && !trimmed.isEmpty()) {
                    if (pendingRationale.length() > 0) {
                        pendingRationale.append(' ');
                    }
                    pendingRationale.append(trimmed);
                }
                continue;
            }

            try {
                int closeBracket = trimmed.indexOf(']');
                if (closeBracket < 0) {
                    continue;
                }

                String dimensionName = trimmed.substring(1, closeBracket).trim();
                String afterBracket = trimmed.substring(closeBracket + 1).trim();

                String[] parts = afterBracket.split("\\|", 2);
                String scoreToken = parts[0].trim();
                String inlineRationale = parts.length == 2 ? parts[1].trim() : null;

                // The prompt tells the model to write "1" or "2" (never a bare "No source
                // coverage") when a dimension lacks evidence, but a model that ignores that
                // and writes a non-numeric token (e.g. "N/A") previously dropped the whole
                // dimension here. Default to the prompt's own floor score instead of losing
                // it — a dimension present with a low score is more useful downstream (the
                // radar chart, overallScore average) than one silently missing.
                java.util.regex.Matcher scoreMatcher = java.util.regex.Pattern.compile("\\d+").matcher(scoreToken);
                int score = scoreMatcher.find() ? Integer.parseInt(scoreMatcher.group()) : 1;
                if (score < 1) score = 1;
                if (score > 10) score = 10;

                if (inlineRationale != null && !inlineRationale.isEmpty()) {
                    dimensions.add(new FrameworkDimension(dimensionName, score, inlineRationale));
                } else {
                    // No "| rationale" on this line — the model wrote it as a
                    // following paragraph instead; accumulate subsequent lines
                    // until the next bracketed dimension or section end.
                    pendingName = dimensionName;
                    pendingScore = score;
                    pendingRationale.setLength(0);
                }
            } catch (Exception e) {
                log.warn("parseDimensions() | failed to parse dimension line: {}", trimmed);
            }
        }

        return dimensions;
    }

    private List<String> parseBulletSection(String response, String startMarker,
                                             String endMarker) {
        List<String> items = new ArrayList<>();
        String section = extractSection(response, startMarker,
                endMarker != null ? endMarker : null);

        String[] lines = section.split("\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("-") || trimmed.startsWith("•")) {
                String item = trimmed.substring(1).trim();
                if (!item.isEmpty()) {
                    items.add(item);
                }
            }
        }

        return items;
    }
}
