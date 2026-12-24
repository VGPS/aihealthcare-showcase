package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.CompilationReport;
import com.wgblackmon.aihealthcare.domain.service.PipeDelimitedUtils;
import com.wgblackmon.aihealthcare.domain.model.Contradiction;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessCheckResult;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessVerdict;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.SourceRef;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.port.outbound.CompilationReportPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.KnowledgeCompilationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.SearchEngineNotificationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiFaithfulnessPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiContradictionEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiContradictionRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRevisionEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRevisionRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefRepository;
import com.wgblackmon.aihealthcare.infrastructure.summary.SlopLinter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Spring AI adapter implementing {@link KnowledgeCompilationPort}.
 *
 * <p>Orchestrates the full wiki compilation pipeline:
 * <ol>
 *   <li>Loads existing wiki pages from DB</li>
 *   <li>Builds a structured prompt from articles + existing pages</li>
 *   <li>Calls Claude via {@link ChatClient} to compile knowledge</li>
 *   <li>Parses the structured response via {@link WikiResponseParser}</li>
 *   <li>Persists new/updated pages, revisions, contradictions, and source refs</li>
 *   <li>Returns a {@link CompilationReport}</li>
 * </ol>
 *
 * <p>This adapter is the only class that touches both the AI layer and wiki
 * persistence.  The domain layer remains unaware of how compilation is implemented.
 *
 * <p>After parsing, every compiled page is checked by {@link WikiFaithfulnessPort}
 * against the exact source excerpts it cites. A page whose check comes back
 * {@code UNSUPPORTED} or {@code UNCHECKED} (judge call failed or didn't parse)
 * is never persisted — a {@code [FAITHFULNESS]} warning is recorded instead and
 * the page is retried on the next compilation batch.
 *
 * @author  Bill Blackmon
 * @version 1.4
 * @since   2026-07-04
 * @updated 2026-12-24 — W-FAITH fix: populate SourceRef excerpts from real article bodies; never persist a page without a resolvable, body-bearing source article
 */
@Slf4j
public class WikiCompilationAdapter implements KnowledgeCompilationPort {

    /** Total chars of existing-page full content shown to the LLM, newest-updated first. */
    static final int MAX_EXISTING_CONTENT_CHARS = 40000;

    /**
     * A source with less body text than this is a headline, not evidence. A page whose cited sources are
     * all below it is skipped: the model can only invent what the headline does not say.
     */
    static final int MIN_SOURCE_BODY_CHARS = 300;

    private final ChatClient chatClient;
    private final WikiPageRepository pageRepository;
    private final WikiSourceRefRepository sourceRefRepository;
    private final WikiContradictionRepository contradictionRepository;
    private final WikiPageRevisionRepository revisionRepository;
    private final WikiResponseParser responseParser;
    private final String wikiCompilePrompt;
    private final String classificationModel;
    private final SlopLinter slopLinter;
    private final SearchEngineNotificationPort searchEngineNotificationPort;
    private final NewsArticleRepository newsArticleRepository;
    private final String baseUrl;
    private final WikiFaithfulnessPort faithfulnessPort;
    private final CompilationReportPort compilationReportPort;

    public WikiCompilationAdapter(ChatClient.Builder chatClientBuilder,
                                   WikiPageRepository pageRepository,
                                   WikiSourceRefRepository sourceRefRepository,
                                   WikiContradictionRepository contradictionRepository,
                                   WikiPageRevisionRepository revisionRepository,
                                   WikiResponseParser responseParser,
                                   String wikiCompilePrompt,
                                   String classificationModel,
                                   SlopLinter slopLinter,
                                   SearchEngineNotificationPort searchEngineNotificationPort,
                                   NewsArticleRepository newsArticleRepository,
                                   String baseUrl,
                                   WikiFaithfulnessPort faithfulnessPort,
                                   CompilationReportPort compilationReportPort) {
        log.debug("WikiCompilationAdapter() | constructing with prompt length={}, classificationModel={}",
                wikiCompilePrompt != null ? wikiCompilePrompt.length() : 0, classificationModel);
        this.chatClient = chatClientBuilder.build();
        this.pageRepository = pageRepository;
        this.sourceRefRepository = sourceRefRepository;
        this.contradictionRepository = contradictionRepository;
        this.revisionRepository = revisionRepository;
        this.responseParser = responseParser;
        this.wikiCompilePrompt = wikiCompilePrompt;
        this.classificationModel = classificationModel;
        this.slopLinter = slopLinter;
        this.searchEngineNotificationPort = searchEngineNotificationPort;
        this.newsArticleRepository = newsArticleRepository;
        this.baseUrl = baseUrl;
        this.faithfulnessPort = faithfulnessPort;
        this.compilationReportPort = compilationReportPort;
        log.debug("WikiCompilationAdapter() | return=void");
    }

    @Override
    @Transactional
    public CompilationReport compileNewSources(List<NewsArticle> newArticles) {
        log.debug("compileNewSources() | articles={}", newArticles.size());

        Instant started = Instant.now();

        // 2a. Load existing pages
        List<WikiPageEntity> existingPages = pageRepository.findAll();
        log.debug("compileNewSources() | existingPages={}", existingPages.size());

        // Build normalised-title → canonical-slug map to redirect LLM slug drift
        Map<String, String> normalizedTitleToSlug = new HashMap<>();
        for (WikiPageEntity p : existingPages) {
            if (p.getTitle() != null) {
                normalizedTitleToSlug.put(normalizeTitle(p.getTitle()), p.getSlug());
            }
        }

        // 2b. Build prompt
        String prompt = buildPrompt(newArticles, existingPages);
        log.debug("compileNewSources() | promptLength={}", prompt.length());

        // 2c. Call Claude with high token limit for multi-page output
        String response = chatClient.prompt()
                .user(prompt)
                .options(AnthropicChatOptions.builder().maxTokens(16000).model(classificationModel).build())
                .call().content();
        log.debug("compileNewSources() | responseLength={}", response != null ? response.length() : 0);

        // 2d. Parse response
        List<WikiPage> pages = responseParser.parsePages(response, started);
        List<Contradiction> contradictions = responseParser.parseContradictions(response, started);
        List<String> warnings = new ArrayList<>(responseParser.parseWarnings(response));

        // Source-id resolution context: the prompt shows articles as "[N] ID: <id>", and the model
        // sometimes cites N instead of the id, or invents ids — only real article ids may be stored.
        Map<String, String> batchIdByPosition = new HashMap<>();
        Set<String> batchIds = new HashSet<>();
        int position = 1;
        for (NewsArticle article : newArticles) {
            batchIdByPosition.put(String.valueOf(position++), article.articleId());
            batchIds.add(article.articleId());
        }
        Map<String, String> bodyByBatchId = new HashMap<>();
        for (NewsArticle article : newArticles) {
            bodyByBatchId.put(article.articleId(), article.bodyText());
        }
        Map<String, String> slugRedirects = new HashMap<>();

        // 2e. Resolve sources up front — the faithfulness check needs the real excerpt
        // text before it can judge whether a page's content is grounded in it.
        Map<String, List<SourceRef>> resolvedSourcesByLlmSlug = new HashMap<>();
        for (WikiPage page : pages) {
            List<SourceRef> validSources = resolveSources(page.sources(), batchIdByPosition, batchIds, bodyByBatchId,
                    "page " + page.slug(), warnings);
            resolvedSourcesByLlmSlug.put(page.slug(), validSources);
        }

        // 2e-2. Headline-only gate: a page whose cited sources have no real body text cannot be grounded.
        Set<String> headlineOnlySlugs = new HashSet<>();
        List<WikiPage> pagesToCheck = new ArrayList<>();
        for (WikiPage page : pages) {
            List<SourceRef> pageSources = resolvedSourcesByLlmSlug.getOrDefault(page.slug(), List.of());
            if (lacksUsableSource(pageSources)) {
                headlineOnlySlugs.add(page.slug());
                String why = pageSources.isEmpty()
                        ? "no cited source resolves to a real article"
                        : "every cited source is headline-only (under " + MIN_SOURCE_BODY_CHARS + " chars of body text)";
                warnings.add("[SOURCES] " + page.slug() + ": skipped, " + why);
                log.warn("compileNewSources() | skipping page={} — {}", page.slug(), why);
            } else {
                pagesToCheck.add(page);
            }
        }

        // 2f. Faithfulness check — one call for the whole batch, keyed by the LLM's own slug
        Map<String, FaithfulnessCheckResult> faithfulnessByLlmSlug = new HashMap<>();
        if (!pagesToCheck.isEmpty()) {
            for (FaithfulnessCheckResult result : faithfulnessPort.checkFaithfulness(pagesToCheck, resolvedSourcesByLlmSlug)) {
                faithfulnessByLlmSlug.put(result.pageSlug(), result);
            }
        }

        // 2g. Persist + lint each page that passed the faithfulness gate
        List<String> createdSlugs = new ArrayList<>();
        List<String> updatedSlugs = new ArrayList<>();
        for (WikiPage page : pages) {
            if (headlineOnlySlugs.contains(page.slug())) {
                continue;
            }
            // Resolve canonical slug — map to existing slug when LLM drifted to a new one
            String normalizedTitle = normalizeTitle(page.title());
            String canonicalSlug = normalizedTitleToSlug.getOrDefault(normalizedTitle, page.slug());
            boolean isRedirect = !canonicalSlug.equals(page.slug());
            slugRedirects.put(page.slug(), canonicalSlug);
            boolean exists = isRedirect || pageRepository.existsById(canonicalSlug);

            if (isRedirect) {
                log.info("compileNewSources() | slug dedup: LLM='{}' -> canonical='{}' (title='{}')",
                        page.slug(), canonicalSlug, page.title());
            }

            FaithfulnessCheckResult faithResult = faithfulnessByLlmSlug.get(page.slug());
            FaithfulnessVerdict verdict = faithResult != null ? faithResult.verdict() : FaithfulnessVerdict.UNCHECKED;

            if (verdict == FaithfulnessVerdict.UNSUPPORTED || verdict == FaithfulnessVerdict.UNCHECKED) {
                warnings.add("[FAITHFULNESS] " + canonicalSlug + ": " + verdict
                        + (faithResult != null && faithResult.rationale() != null
                                ? " — " + faithResult.rationale() : ""));
                log.warn("compileNewSources() | skipping persist for page={} — {} faithfulness verdict",
                        canonicalSlug, verdict);
                continue;
            }
            if (verdict == FaithfulnessVerdict.MINOR_EXPANSION) {
                warnings.add("[FAITHFULNESS] " + canonicalSlug + ": " + verdict
                        + (faithResult != null && faithResult.rationale() != null
                                ? " — " + faithResult.rationale() : ""));
            }

            if (exists) {
                updatedSlugs.add(canonicalSlug);
            } else {
                createdSlugs.add(canonicalSlug);
                // Register so subsequent pages in this batch don't create a second duplicate
                normalizedTitleToSlug.put(normalizedTitle, canonicalSlug);
            }

            if (page.contentMarkdown() != null && !page.contentMarkdown().isBlank()) {
                SlopLinter.LintResult lint = slopLinter.lintWiki(page.contentMarkdown());
                if (lint.hasBlocks()) {
                    for (SlopLinter.Finding f : lint.findings()) {
                        if (f.severity() == SlopLinter.Severity.BLOCK) {
                            warnings.add("[SLOP] " + canonicalSlug + ": " + f.rule() + " — " + f.detail());
                        }
                    }
                    log.warn("compileNewSources() | slop BLOCK findings on page={}: {}", canonicalSlug, lint.findings());
                }
            }
            List<SourceRef> validSources = resolvedSourcesByLlmSlug.getOrDefault(page.slug(), List.of());
            persistPage(withSources(page, validSources, verdict), canonicalSlug,
                    faithResult != null ? faithResult.rationale() : null);
        }
        List<Contradiction> persistedContradictions = new ArrayList<>();
        for (Contradiction c : contradictions) {
            String slug = slugRedirects.getOrDefault(c.pageSlug(), c.pageSlug());
            if (!pageRepository.existsById(slug)) {
                warnings.add("[CONTRADICTION] dropped: page " + c.pageSlug() + " does not exist");
                log.warn("compileNewSources() | dropping contradiction for non-existent page={}", c.pageSlug());
                continue;
            }
            Contradiction resolved = new Contradiction(slug, c.priorClaim(), c.newClaim(),
                    resolveSources(c.priorSources(), batchIdByPosition, batchIds, bodyByBatchId, "contradiction " + slug + " prior", warnings),
                    resolveSources(c.newSources(), batchIdByPosition, batchIds, bodyByBatchId, "contradiction " + slug + " new", warnings),
                    c.detectedAt());
            persistContradiction(resolved);
            persistedContradictions.add(resolved);
        }

        // 2h. Notify search engines (batched — one call per compilation run)
        List<String> changedUrls = new ArrayList<>();
        for (String slug : createdSlugs) {
            changedUrls.add(baseUrl + "/wiki/" + slug);
        }
        for (String slug : updatedSlugs) {
            changedUrls.add(baseUrl + "/wiki/" + slug);
        }
        searchEngineNotificationPort.notifyUrlsChanged(changedUrls);

        // 2i. Build report
        Instant completed = Instant.now();
        CompilationReport report = new CompilationReport(
                started, completed, newArticles.size(),
                createdSlugs, updatedSlugs, persistedContradictions, warnings
        );

        log.info("compileNewSources() | created={}, updated={}, contradictions={}, warnings={}",
                createdSlugs.size(), updatedSlugs.size(), persistedContradictions.size(), warnings.size());
        // Persist the run so dropped pages and warnings leave an audit trail. A failure to
        // save the report must never undo the compile itself.
        try {
            compilationReportPort.save(report);
        } catch (RuntimeException e) {
            log.warn("compileNewSources() | could not persist compilation report: {}", e.getMessage());
        }
        log.debug("compileNewSources() | return={}", report);
        return report;
    }

    String buildPrompt(List<NewsArticle> articles, List<WikiPageEntity> existingPages) {
        log.debug("buildPrompt() | articles={}, existingPages={}", articles.size(), existingPages.size());

        StringBuilder articleList = new StringBuilder();
        int articleNum = 1;
        for (NewsArticle article : articles) {
            articleList.append("[").append(articleNum).append("] ID: ").append(article.articleId())
                    .append("\n  Title: ").append(article.title())
                    .append("\n  Source: ").append(article.sourceName() != null ? article.sourceName() : "unknown")
                    .append("\n  URL: ").append(article.url())
                    .append("\n  Body: ").append(truncateBody(article.bodyText()))
                    .append("\n\n");
            articleNum++;
        }

        StringBuilder pageSummaries = new StringBuilder();
        if (existingPages.isEmpty()) {
            pageSummaries.append("(No existing wiki pages — this is the first compilation run.)\n");
        } else {
            // Show full current content for as many pages as fit the budget, newest-updated
            // first, so the LLM can see what it's about to overwrite rather than a one-line
            // summary — older pages past the budget still get an index-line entry.
            List<WikiPageEntity> newestFirst = new ArrayList<>(existingPages);
            newestFirst.sort((a, b) -> {
                Instant ta = a.getUpdatedAt() != null ? a.getUpdatedAt() : a.getCreatedAt();
                Instant tb = b.getUpdatedAt() != null ? b.getUpdatedAt() : b.getCreatedAt();
                return tb.compareTo(ta);
            });

            int budgetUsed = 0;
            for (WikiPageEntity page : newestFirst) {
                pageSummaries.append("- ").append(page.getSlug())
                        .append(" (").append(page.getPageType()).append("): ")
                        .append(page.getTitle())
                        .append(" [rev ").append(page.getRevision()).append("]\n");

                String content = page.getContentMarkdown();
                if (content != null && !content.isBlank() && budgetUsed + content.length() <= MAX_EXISTING_CONTENT_CHARS) {
                    pageSummaries.append("  CURRENT CONTENT:\n").append(content).append("\n");
                    budgetUsed += content.length();
                }
            }
        }

        String prompt = wikiCompilePrompt
                .replace("{articleCount}", String.valueOf(articles.size()))
                .replace("{existingPageCount}", String.valueOf(existingPages.size()))
                .replace("{articleList}", articleList.toString())
                .replace("{existingPageSummaries}", pageSummaries.toString());

        log.debug("buildPrompt() | return=prompt (length={})", prompt.length());
        return prompt;
    }

    private void persistPage(WikiPage page, String effectiveSlug, String faithfulnessNote) {
        log.debug("persistPage() | effectiveSlug={}, llmSlug={}, faithfulnessStatus={}",
                effectiveSlug, page.slug(), page.faithfulnessStatus());

        boolean isUpdate = pageRepository.existsById(effectiveSlug);
        WikiPageEntity entity;
        if (isUpdate) {
            Optional<WikiPageEntity> existing = pageRepository.findById(effectiveSlug);
            entity = existing.orElseGet(WikiPageEntity::new);
            entity.setRevision(entity.getRevision() + 1);
            entity.setUpdatedAt(Instant.now());
        } else {
            entity = new WikiPageEntity();
            entity.setSlug(effectiveSlug);
            entity.setCreatedAt(Instant.now());
            entity.setRevision(1);
        }

        entity.setTitle(page.title());
        entity.setPageType(page.pageType().name());
        entity.setTags(PipeDelimitedUtils.join(page.tags()));
        entity.setContentMarkdown(page.contentMarkdown());
        entity.setRelatedSlugs(PipeDelimitedUtils.join(page.relatedSlugs()));
        entity.setFaithfulnessStatus(page.faithfulnessStatus().name());
        entity.setFaithfulnessNote(faithfulnessNote);
        pageRepository.save(entity);

        // Save revision for audit trail
        WikiPageRevisionEntity revision = new WikiPageRevisionEntity();
        revision.setPageSlug(effectiveSlug);
        revision.setRevision(entity.getRevision());
        revision.setContentMarkdown(page.contentMarkdown());
        revision.setCompiledAt(Instant.now());
        revisionRepository.save(revision);

        // Accumulate source refs: keep already-stored refs, add only ones not yet present, so an update
        // that cites few or no resolvable articles can never erase existing provenance.
        Set<String> existingArticleIds = new HashSet<>();
        for (WikiSourceRefEntity existingRef : sourceRefRepository.findByPageSlug(effectiveSlug)) {
            existingArticleIds.add(existingRef.getArticleId());
        }
        for (SourceRef source : page.sources()) {
            if (!existingArticleIds.add(source.articleId())) {
                continue;
            }
            WikiSourceRefEntity refEntity = new WikiSourceRefEntity();
            refEntity.setPageSlug(effectiveSlug);
            refEntity.setArticleId(source.articleId());
            refEntity.setSourceName(source.sourceName());
            refEntity.setHarvestedOn(source.harvestedOn() != null ? source.harvestedOn() : LocalDate.now());
            refEntity.setExcerpt(source.excerpt());
            sourceRefRepository.save(refEntity);
        }

        log.debug("persistPage() | return=void");
    }

    /**
     * Maps raw model-cited source ids to real article ids and drops the rest. Accepts, in order: an id from
     * this batch; a batch position ("3" or "[3]") mapped to that article's id; any id already in news_articles.
     * Anything else is invented and discarded, with a warning, so provenance never points at nothing.
     */
    private List<SourceRef> resolveSources(List<SourceRef> raw, Map<String, String> batchIdByPosition,
                                           Set<String> batchIds, Map<String, String> bodyByBatchId,
                                           String owner, List<String> warnings) {
        List<SourceRef> resolved = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int dropped = 0;
        for (SourceRef ref : raw) {
            String id = ref.articleId().trim().replaceAll("^\\[|\\]$", "").trim();
            String realId = null;
            if (batchIds.contains(id)) {
                realId = id;
            } else if (batchIdByPosition.containsKey(id)) {
                realId = batchIdByPosition.get(id);
            } else if (newsArticleRepository.existsById(id)) {
                realId = id;
            }
            if (realId == null) {
                dropped++;
            } else if (seen.add(realId)) {
                String excerpt = ref.excerpt() != null ? ref.excerpt() : excerptFor(realId, bodyByBatchId);
                resolved.add(new SourceRef(realId, ref.sourceName(), ref.harvestedOn(), excerpt));
            }
        }
        if (dropped > 0) {
            warnings.add("[SOURCES] " + owner + ": dropped " + dropped + " unresolvable source id(s)");
            log.warn("resolveSources() | {}: dropped {} unresolvable source id(s)", owner, dropped);
        }
        return resolved;
    }

    /**
     * Real article text for the faithfulness judge. The compile prompt only asks the model for article ids,
     * so a parsed SourceRef never carries an excerpt; without this the judge verifies against nothing.
     * Capped like the compile prompt (2,000 chars). Returns null when the article has no body text.
     */
    private String excerptFor(String articleId, Map<String, String> bodyByBatchId) {
        log.debug("excerptFor() | articleId={}", articleId);
        String body = bodyByBatchId.get(articleId);
        if (body == null) {
            body = newsArticleRepository.findById(articleId)
                    .map(com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity::getBodyText)
                    .orElse(null);
        }
        if (body == null || body.isBlank()) {
            log.debug("excerptFor() | return=null");
            return null;
        }
        String excerpt = truncateBody(body);
        log.debug("excerptFor() | return length={}", excerpt.length());
        return excerpt;
    }

    /**
     * Provenance invariant: a page may be saved only if at least one of its cited sources resolves to a real
     * article that carries {@link #MIN_SOURCE_BODY_CHARS} of body text. No sources, or headline-only sources,
     * means the page cannot be traced to or checked against anything.
     */
    /**
     * True when the body carries at least {@link #MIN_SOURCE_BODY_CHARS} of real text once HTML markup is
     * removed. Google News items store only an anchor tag wrapping the headline and a long redirect URL, which
     * is over 400 characters of markup but under 100 of text: a headline, not evidence.
     */
    static boolean hasUsableText(String body) {
        if (body == null) {
            return false;
        }
        String text = body.replaceAll("<[^>]*>", " ").replaceAll("&[#a-zA-Z0-9]+;", " ").replaceAll("\s+", " ").trim();
        return text.length() >= MIN_SOURCE_BODY_CHARS;
    }

    static boolean lacksUsableSource(List<SourceRef> sources) {
        for (SourceRef source : sources) {
            if (hasUsableText(source.excerpt())) {
                return false;
            }
        }
        return true;
    }

    private static WikiPage withSources(WikiPage page, List<SourceRef> sources, FaithfulnessVerdict verdict) {
        return new WikiPage(page.slug(), page.title(), page.pageType(), page.tags(), page.contentMarkdown(),
                sources, page.relatedSlugs(), page.createdAt(), page.updatedAt(), page.revision(), verdict);
    }

    static String normalizeTitle(String title) {
        if (title == null) return "";
        return title.toLowerCase()
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private void persistContradiction(Contradiction contradiction) {
        log.debug("persistContradiction() | pageSlug={}", contradiction.pageSlug());

        WikiContradictionEntity entity = new WikiContradictionEntity();
        entity.setPageSlug(contradiction.pageSlug());
        entity.setPriorClaim(contradiction.priorClaim());
        entity.setNewClaim(contradiction.newClaim());
        entity.setPriorSourceIds(joinSourceRefIds(contradiction.priorSources()));
        entity.setNewSourceIds(joinSourceRefIds(contradiction.newSources()));
        entity.setDetectedAt(contradiction.detectedAt());
        contradictionRepository.save(entity);

        log.debug("persistContradiction() | return=void");
    }

    private String truncateBody(String bodyText) {
        if (bodyText == null || bodyText.isBlank()) {
            return "(no body text)";
        }
        if (bodyText.length() > 2000) {
            return bodyText.substring(0, 2000) + "...";
        }
        return bodyText;
    }

    private String joinSourceRefIds(List<SourceRef> sources) {
        if (sources == null || sources.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sources.size(); i++) {
            if (i > 0) {
                sb.append("|");
            }
            sb.append(sources.get(i).articleId());
        }
        return sb.toString();
    }
}
