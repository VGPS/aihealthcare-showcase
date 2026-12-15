package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.FaithfulnessCheckResult;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessVerdict;
import com.wgblackmon.aihealthcare.domain.model.SourceRef;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiFaithfulnessPort;
import com.wgblackmon.aihealthcare.infrastructure.config.PromptLoaderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * LLM-powered adapter implementing {@link WikiFaithfulnessPort}.
 *
 * <p>Runs a second, narrow LLM pass over freshly-compiled wiki pages — modeled on
 * {@link ClaimClassifierAdapter}'s two-pass contradiction-detection pattern — that
 * checks each page's generated content against the exact source excerpts it cites,
 * catching hallucination and over-expansion before {@link WikiCompilationAdapter}
 * persists the page.
 *
 * <p>Pages are sent in batches of up to {@value #BATCH_SIZE}. The structured
 * {@code FAITHFULNESS_RESULTS:} block in each response is parsed into
 * {@link FaithfulnessCheckResult} records. A page with no parseable result line,
 * or a batch whose LLM call fails outright, defaults to {@link FaithfulnessVerdict#UNCHECKED}
 * — this check fails open, never blocking compilation on an LLM outage.
 *
 * <p>Uses {@code aihealthcare.ai.faithfulness-check-model} (Sonnet by default) —
 * groundedness judgment requires more reasoning depth than the compile call itself.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
@Slf4j
@Component
public class WikiFaithfulnessAdapter implements WikiFaithfulnessPort {

    static final int BATCH_SIZE = 5;

    private final ChatClient chatClient;
    private final PromptLoaderService promptLoaderService;

    public WikiFaithfulnessAdapter(
            ChatClient.Builder chatClientBuilder,
            PromptLoaderService promptLoaderService,
            @Value("${aihealthcare.ai.faithfulness-check-model:claude-sonnet-4-6}") String faithfulnessCheckModel) {
        log.debug("WikiFaithfulnessAdapter() | faithfulnessCheckModel={}", faithfulnessCheckModel);
        this.chatClient = chatClientBuilder
                .defaultOptions(AnthropicChatOptions.builder().model(faithfulnessCheckModel).build())
                .build();
        this.promptLoaderService = promptLoaderService;
    }

    @Override
    public List<FaithfulnessCheckResult> checkFaithfulness(List<WikiPage> pages,
                                                             Map<String, List<SourceRef>> sourcesByPage) {
        log.debug("checkFaithfulness() | pages={}", pages.size());

        List<FaithfulnessCheckResult> allResults = new ArrayList<>();
        for (int i = 0; i < pages.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, pages.size());
            List<WikiPage> batch = pages.subList(i, end);
            allResults.addAll(checkBatch(batch, sourcesByPage));
        }

        log.debug("checkFaithfulness() | return={} results", allResults.size());
        return allResults;
    }

    private List<FaithfulnessCheckResult> checkBatch(List<WikiPage> batch,
                                                       Map<String, List<SourceRef>> sourcesByPage) {
        log.debug("checkBatch() | batchSize={}", batch.size());

        String promptTemplate = promptLoaderService.load("wiki-faithfulness-check.txt");
        String pagesBlock = buildPagesBlock(batch, sourcesByPage);
        String prompt = promptTemplate.replace("{pagesBlock}", pagesBlock);

        String response;
        try {
            response = chatClient.prompt(prompt).call().content();
        } catch (Exception e) {
            log.warn("checkBatch() | LLM call failed: {}, defaulting batch to UNCHECKED", e.getMessage());
            return uncheckedResults(batch);
        }

        List<FaithfulnessCheckResult> results = parseResponse(response, batch);
        log.debug("checkBatch() | return={} results from batch", results.size());
        return results;
    }

    private String buildPagesBlock(List<WikiPage> batch, Map<String, List<SourceRef>> sourcesByPage) {
        StringBuilder sb = new StringBuilder();
        for (WikiPage page : batch) {
            sb.append("### PAGE: ").append(page.slug()).append("\n")
              .append("CONTENT:\n").append(page.contentMarkdown()).append("\n\n")
              .append("SOURCE EXCERPTS:\n");
            List<SourceRef> sources = sourcesByPage.getOrDefault(page.slug(), List.of());
            if (sources.isEmpty()) {
                sb.append("(no excerpt text available)\n");
            } else {
                for (SourceRef source : sources) {
                    String excerpt = source.excerpt();
                    if (excerpt != null && !excerpt.isBlank()) {
                        sb.append("- [").append(source.sourceName()).append("] ").append(excerpt).append("\n");
                    }
                }
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private List<FaithfulnessCheckResult> uncheckedResults(List<WikiPage> batch) {
        Instant now = Instant.now();
        List<FaithfulnessCheckResult> results = new ArrayList<>();
        for (WikiPage page : batch) {
            results.add(new FaithfulnessCheckResult(page.slug(), FaithfulnessVerdict.UNCHECKED, null, now));
        }
        return results;
    }

    private List<FaithfulnessCheckResult> parseResponse(String response, List<WikiPage> batch) {
        log.debug("parseResponse() | responseLength={}", response == null ? 0 : response.length());

        Instant now = Instant.now();
        Map<String, FaithfulnessCheckResult> bySlug = new HashMap<>();

        if (response != null && response.contains("FAITHFULNESS_RESULTS:")) {
            boolean inBlock = false;
            for (String line : response.split("\n")) {
                String trimmed = line.trim();
                if (trimmed.equals("FAITHFULNESS_RESULTS:")) {
                    inBlock = true;
                    continue;
                }
                if (!inBlock || trimmed.isEmpty() || trimmed.startsWith("PAGE_SLUG|")) {
                    continue;
                }

                String[] parts = trimmed.split("\\|", -1);
                if (parts.length < 2) {
                    log.warn("parseResponse() | skipping malformed line: {}", trimmed);
                    continue;
                }

                String slug = parts[0].trim();
                FaithfulnessVerdict verdict = parseVerdict(parts[1].trim());
                String rationale = parts.length > 2 ? parts[2].trim() : null;
                bySlug.put(slug, new FaithfulnessCheckResult(slug, verdict, rationale, now));
            }
        } else {
            log.debug("parseResponse() | no FAITHFULNESS_RESULTS block found");
        }

        List<FaithfulnessCheckResult> results = new ArrayList<>();
        for (WikiPage page : batch) {
            FaithfulnessCheckResult result = bySlug.get(page.slug());
            if (result == null) {
                log.warn("parseResponse() | no result parsed for page={}, defaulting to UNCHECKED", page.slug());
                result = new FaithfulnessCheckResult(page.slug(), FaithfulnessVerdict.UNCHECKED, null, now);
            }
            results.add(result);
        }

        log.debug("parseResponse() | return={} results", results.size());
        return results;
    }

    private FaithfulnessVerdict parseVerdict(String raw) {
        try {
            return FaithfulnessVerdict.valueOf(raw.toUpperCase().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            log.warn("parseVerdict() | unknown verdict '{}', defaulting to UNCHECKED", raw);
            return FaithfulnessVerdict.UNCHECKED;
        }
    }
}
