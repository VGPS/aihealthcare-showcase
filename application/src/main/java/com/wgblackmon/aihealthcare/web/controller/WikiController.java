package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.AiSearchSynthesis;
import com.wgblackmon.aihealthcare.domain.service.PipeDelimitedUtils;
import com.wgblackmon.aihealthcare.domain.model.AnalystNote;
import com.wgblackmon.aihealthcare.domain.model.Contradiction;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.NoteTargetType;
import com.wgblackmon.aihealthcare.domain.model.SourceRef;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.model.WikiPageType;
import com.wgblackmon.aihealthcare.domain.port.outbound.AiSearchPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.AnalystNotePort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiQueryPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiContradictionEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiContradictionRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageIndexView;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRevisionEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRevisionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.security.Principal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Thymeleaf controller for the public read-only wiki view.
 *
 * <p>Provides three pages:
 * <ul>
 *   <li>{@code GET /wiki} — browsable index of all wiki pages with search + type filter</li>
 *   <li>{@code GET /wiki/{slug}} — page detail with rendered markdown, provenance table,
 *       contradictions, related pages, and revision history</li>
 *   <li>{@code GET /wiki/contradictions} — recent contradictions feed (Reversal Watch preview)</li>
 * </ul>
 *
 * <p>The index ({@code /wiki}) is public for SEO and marketing discovery.
 * Detail pages ({@code /wiki/**}) require authentication (FREE tier or above) —
 * unauthenticated visitors are redirected to the login/register page, turning
 * every external link into a registration funnel.
 * Provenance links resolve {@link SourceRef#articleId()} to the original article URL
 * via {@link NewsArticleRepository}.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-07-04
 * @updated 2026-10-07 — expand preview text 300→1500 chars (~250 words); fix sourcePublications to use all sources not just URL-resolved
 *          2026-12-27 — index search requires every query word (all-words match)
 */
@Slf4j
@Controller
@RequestMapping("/wiki")
public class WikiController {

    private static final int PAGE_SIZE = 20;
    private static final int MAX_SEARCH_WORDS = 6;

    private static final DateTimeFormatter DISPLAY_FMT =
            DisplayFormats.TIMESTAMP_24H.withZone(ZoneOffset.UTC);

    private static final DateTimeFormatter NOTE_FMT =
            DisplayFormats.NOTE_FMT
                    .withZone(java.time.ZoneId.of("America/New_York"));

    private final WikiQueryPort wikiQueryPort;
    private final WikiPageRepository pageRepository;
    private final WikiPageRevisionRepository revisionRepository;
    private final WikiContradictionRepository contradictionRepository;
    private final NewsArticleRepository articleRepository;
    private final List<AiSearchPort> aiSearchPorts;
    private final AnalystNotePort analystNotePort;
    private final TierResolver tierResolver;
    private final String baseUrl;
    private final Parser markdownParser;
    private final HtmlRenderer htmlRenderer;

    public WikiController(WikiQueryPort wikiQueryPort,
                           WikiPageRepository pageRepository,
                           WikiPageRevisionRepository revisionRepository,
                           WikiContradictionRepository contradictionRepository,
                           NewsArticleRepository articleRepository,
                           List<AiSearchPort> aiSearchPorts,
                           AnalystNotePort analystNotePort,
                           TierResolver tierResolver,
                           @Value("${aihealthcare.base-url}") String baseUrl) {
        log.debug("WikiController() | wikiQueryPort={}, pageRepository={}, revisionRepository={}, "
                + "contradictionRepository={}, articleRepository={}, aiSearchPortCount={}, analystNotePort={}, tierResolver={}, baseUrl={}",
                wikiQueryPort.getClass().getSimpleName(),
                pageRepository.getClass().getSimpleName(),
                revisionRepository.getClass().getSimpleName(),
                contradictionRepository.getClass().getSimpleName(),
                articleRepository.getClass().getSimpleName(),
                aiSearchPorts.size(),
                analystNotePort.getClass().getSimpleName(),
                tierResolver.getClass().getSimpleName(),
                baseUrl);
        this.wikiQueryPort = wikiQueryPort;
        this.pageRepository = pageRepository;
        this.revisionRepository = revisionRepository;
        this.contradictionRepository = contradictionRepository;
        this.articleRepository = articleRepository;
        this.aiSearchPorts = aiSearchPorts;
        this.analystNotePort = analystNotePort;
        this.tierResolver = tierResolver;
        this.baseUrl = baseUrl;
        this.markdownParser = Parser.builder().build();
        this.htmlRenderer = HtmlRenderer.builder().build();
    }

    /**
     * Renders the wiki index page with optional search and type filtering.
     *
     * @param query    optional keyword search term
     * @param pageType optional page type filter (ENTITY, CONCEPT, etc.)
     * @param model    Thymeleaf model
     * @return view name "wiki-index"
     */
    @GetMapping
    public String wikiIndex(@RequestParam(required = false) String query,
                             @RequestParam(required = false) String pageType,
                             @RequestParam(defaultValue = "0") int page,
                             Model model) {
        log.debug("wikiIndex() | query={}, pageType={}, page={}", query, pageType, page);

        boolean hasQuery = query != null && !query.isBlank();
        boolean hasType = pageType != null && !pageType.isBlank();

        PageRequest pageable = PageRequest.of(page, PAGE_SIZE, Sort.by("updatedAt").descending());

        List<WikiPageIndexView> views;
        long totalCount;
        if (hasQuery && hasType) {
            views = searchAllWords(query, pageType);
            totalCount = views.size();
        } else if (hasQuery) {
            views = searchAllWords(query, null);
            totalCount = views.size();
        } else if (hasType) {
            views = pageRepository.findAllByPageType(pageType, pageable);
            totalCount = pageRepository.countByPageType(pageType);
        } else {
            views = pageRepository.findAllBy(pageable);
            totalCount = pageRepository.count();
        }

        List<WikiPage> pages = new ArrayList<>();
        for (WikiPageIndexView view : views) {
            pages.add(indexViewToPage(view));
        }

        Map<String, String> pageTimestamps = new HashMap<>();
        for (WikiPage p : pages) {
            Instant displayTime = p.updatedAt() != null ? p.updatedAt() : p.createdAt();
            pageTimestamps.put(p.slug(), DISPLAY_FMT.format(displayTime) + " UTC");
        }

        long totalPageCount = (totalCount + PAGE_SIZE - 1) / PAGE_SIZE;

        model.addAttribute("pages", pages);
        model.addAttribute("pageTimestamps", pageTimestamps);
        model.addAttribute("query", query);
        model.addAttribute("selectedType", pageType);
        model.addAttribute("pageTypes", WikiPageType.values());
        model.addAttribute("totalPages", totalCount);
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPageCount", totalPageCount);
        model.addAttribute("hasPrev", page > 0);
        model.addAttribute("hasNext", page < totalPageCount - 1);
        model.addAttribute("canonicalUrl", baseUrl + "/wiki");
        model.addAttribute("pageDescription",
                "AI Healthcare Knowledge Base — " + totalCount + " pages on FDA approvals, hospital AI deployments, clinical trials, and policy. Compiled daily from live news with full source provenance.");

        log.debug("wikiIndex() | return=wiki-index (showing={}, totalCount={}, page={})", pages.size(), totalCount, page);
        return "wiki-index";
    }

    /**
     * Index-page search: returns only pages that contain EVERY word of the query
     * (each word matched as a case-insensitive substring of title, tags or text).
     * A page holding the whole phrase always holds all its words, so this returns
     * a superset of the previous whole-phrase match. A one-word query runs exactly
     * one repository call, as before. At most {@link #MAX_SEARCH_WORDS} words are used.
     *
     * @param query    raw user query (non-blank)
     * @param pageType optional page type filter, or null
     * @return matching pages in repository (title) order
     */
    private List<WikiPageIndexView> searchAllWords(String query, String pageType) {
        log.debug("searchAllWords() | query={}, pageType={}", query, pageType);

        List<String> words = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String word : query.trim().split("\\s+")) {
            if (!word.isEmpty() && seen.add(word.toLowerCase(java.util.Locale.ROOT))) {
                words.add(word);
            }
            if (words.size() == MAX_SEARCH_WORDS) {
                break;
            }
        }

        List<WikiPageIndexView> result = null;
        for (String word : words) {
            List<WikiPageIndexView> hits = pageType == null
                    ? pageRepository.searchByKeywordForIndex(word)
                    : pageRepository.searchByKeywordAndPageTypeForIndex(word, pageType);
            if (result == null) {
                result = new ArrayList<>(hits);
            } else {
                Set<String> hitSlugs = new LinkedHashSet<>();
                for (WikiPageIndexView hit : hits) {
                    hitSlugs.add(hit.getSlug());
                }
                result.removeIf(view -> !hitSlugs.contains(view.getSlug()));
            }
            if (result.isEmpty()) {
                break;
            }
        }
        List<WikiPageIndexView> out = result == null ? List.of() : result;

        log.debug("searchAllWords() | return={} pages", out.size());
        return out;
    }

    /**
     * Renders a single wiki page with rendered markdown content, provenance
     * table, contradictions, related pages, and revision history.
     *
     * @param slug  kebab-case page identifier
     * @param model Thymeleaf model
     * @return view name "wiki-detail" or redirect to index if not found
     */
    @GetMapping("/{slug}")
    public String wikiPage(@PathVariable String slug, Model model, Principal principal) {
        log.debug("wikiPage() | slug={}, principal={}", slug, principal != null ? principal.getName() : "anonymous");

        WikiPage page = wikiQueryPort.getPage(slug);
        if (page == null) {
            log.warn("wikiPage() | page not found for slug={}", slug);
            // 410 Gone, not 404: pages leave the wiki when the faithfulness gate quarantines them,
            // and Google drops a 410 URL from its index faster than a 404 one.
            throw new ResponseStatusException(HttpStatus.GONE, "Wiki page not found: " + slug);
        }

        SubscriptionTier tier = tierResolver.resolveTier(principal);
        boolean fullAccess = tier == SubscriptionTier.SUBSCRIBER || tier == SubscriptionTier.DEMO || tier == SubscriptionTier.ENTERPRISE || tierResolver.isAdmin(principal);

        // Render markdown to HTML and sanitize to prevent XSS
        String rawHtml = htmlRenderer.render(markdownParser.parse(
                page.contentMarkdown() != null ? page.contentMarkdown() : ""));
        String renderedContent = Jsoup.clean(rawHtml, Safelist.relaxed());

        // Filter out sources with opaque/base64 article IDs (e.g. Google News encoded IDs)
        List<SourceRef> displaySources = new ArrayList<>();
        for (SourceRef source : page.sources()) {
            if (source.articleId() != null && source.articleId().length() <= 200
                    && !source.articleId().startsWith("CBM")) {
                displaySources.add(source);
            }
        }

        // Resolve provenance URLs
        List<String> articleIds = new ArrayList<>();
        for (SourceRef source : displaySources) {
            articleIds.add(source.articleId());
        }
        Map<String, String> articleUrlMap = new HashMap<>();
        Map<String, String> articleTitleMap = new HashMap<>();
        if (!articleIds.isEmpty()) {
            List<NewsArticleEntity> articles = articleRepository.findByArticleIdIn(articleIds);
            for (NewsArticleEntity entity : articles) {
                articleUrlMap.put(entity.getArticleId(), entity.getUrl());
                articleTitleMap.put(entity.getArticleId(), entity.getTitle());
            }
        }

        // Auto-construct URLs for PubMed IDs not found in the DB
        for (SourceRef source : displaySources) {
            String aid = source.articleId();
            if (aid != null && aid.startsWith("pubmed-") && !articleUrlMap.containsKey(aid)) {
                String pmid = aid.substring("pubmed-".length());
                articleUrlMap.put(aid, "https://pubmed.ncbi.nlm.nih.gov/" + pmid + "/");
                articleTitleMap.put(aid, "PubMed " + pmid);
            }
        }

        // Filter out sources with no resolvable URL (non-clickable entries)
        List<SourceRef> linkableSources = new ArrayList<>();
        for (SourceRef source : displaySources) {
            if (articleUrlMap.containsKey(source.articleId())) {
                linkableSources.add(source);
            }
        }
        displaySources = linkableSources;

        // Load contradictions for this page
        List<WikiContradictionEntity> contradictionEntities =
                contradictionRepository.findByPageSlug(slug);
        List<Map<String, String>> contradictions = new ArrayList<>();
        for (WikiContradictionEntity entity : contradictionEntities) {
            Map<String, String> c = new HashMap<>();
            c.put("priorClaim", entity.getPriorClaim());
            c.put("newClaim", entity.getNewClaim());
            c.put("detectedAt", DISPLAY_FMT.format(entity.getDetectedAt()) + " UTC");
            contradictions.add(c);
        }

        // Resolve related pages (slug → title)
        Map<String, String> relatedPages = new HashMap<>();
        for (String relatedSlug : page.relatedSlugs()) {
            WikiPage related = wikiQueryPort.getPage(relatedSlug);
            // A related slug that no longer resolves (page quarantined) is dropped, not linked:
            // the link would lead to a 410 page.
            if (related != null) {
                relatedPages.put(relatedSlug, related.title());
            }
        }

        // Load revision history
        List<WikiPageRevisionEntity> revisions =
                revisionRepository.findByPageSlugOrderByRevisionDesc(slug);
        Map<Integer, String> revisionTimestamps = new HashMap<>();
        for (WikiPageRevisionEntity rev : revisions) {
            revisionTimestamps.put(rev.getRevision(),
                    DISPLAY_FMT.format(rev.getCompiledAt()) + " UTC");
        }

        // Page timestamp
        Instant displayTime = page.updatedAt() != null ? page.updatedAt() : page.createdAt();
        String pageTimestamp = DISPLAY_FMT.format(displayTime) + " UTC";

        // Compute evidence grades for each source
        Map<String, String> evidenceGrades = new HashMap<>();
        Map<String, String> evidenceColors = new HashMap<>();
        for (SourceRef source : displaySources) {
            String grade = classifyEvidence(source, articleUrlMap.get(source.articleId()));
            evidenceGrades.put(source.articleId(), grade);
            evidenceColors.put(source.articleId(), evidenceGradeColor(grade));
        }

        // Build SEO preview text — plain text, first ~250 words for anonymous users + meta description
        String plainContent = page.contentMarkdown() != null
                ? page.contentMarkdown().replaceAll("(?s)#+ |\\*\\*?|`|\\[([^]]+)]\\([^)]+\\)", "$1")
                        .replaceAll("\\s+", " ").trim()
                : "";
        String previewText = plainContent.length() > 1500
                ? plainContent.substring(0, plainContent.lastIndexOf(' ', 1500)) + "…"
                : plainContent;
        String metaDescription = plainContent.length() > 155
                ? plainContent.substring(0, plainContent.lastIndexOf(' ', 155)) + "…"
                : plainContent;
        if (metaDescription.isBlank()) {
            metaDescription = page.title() + " — AI healthcare knowledge base entry with source provenance.";
        }

        // Collect distinct source publication names for anonymous preview — use all sources,
        // not just URL-resolved ones, so Google sees real source attribution even when
        // the article isn't in the local DB
        Set<String> sourcePublications = new LinkedHashSet<>();
        for (SourceRef source : page.sources()) {
            if (source.sourceName() != null && !source.sourceName().isBlank()) {
                sourcePublications.add(source.sourceName());
                if (sourcePublications.size() >= 8) break;
            }
        }

        model.addAttribute("page", page);
        model.addAttribute("displaySources", displaySources);
        model.addAttribute("renderedContent", renderedContent);
        model.addAttribute("previewText", previewText);
        model.addAttribute("sourcePublications", sourcePublications);
        model.addAttribute("articleUrlMap", articleUrlMap);
        model.addAttribute("articleTitleMap", articleTitleMap);
        model.addAttribute("evidenceGrades", evidenceGrades);
        model.addAttribute("evidenceColors", evidenceColors);
        model.addAttribute("contradictions", contradictions);
        model.addAttribute("relatedPages", relatedPages);
        model.addAttribute("revisions", revisions);
        model.addAttribute("revisionTimestamps", revisionTimestamps);
        model.addAttribute("pageTimestamp", pageTimestamp);

        // Load analyst notes if user is authenticated (wiki is public)
        List<AnalystNote> analystNotes = new ArrayList<>();
        Map<String, String> analystNoteDates = new HashMap<>();
        if (principal != null) {
            analystNotes = analystNotePort.findByUserAndTarget(
                    principal.getName(), NoteTargetType.WIKI_PAGE, slug);
            for (AnalystNote note : analystNotes) {
                Instant noteTime = note.updatedAt() != null ? note.updatedAt() : note.createdAt();
                analystNoteDates.put(note.noteId(), NOTE_FMT.format(noteTime));
            }
        }
        model.addAttribute("analystNotes", analystNotes);
        model.addAttribute("analystNoteDates", analystNoteDates);
        model.addAttribute("returnUrl", "/wiki/" + slug);
        model.addAttribute("fullAccess", fullAccess);
        model.addAttribute("pageDescription", metaDescription);
        if (SeoModelAdvice.isThinWikiContent(page.contentMarkdown())) {
            // Overrides the SeoModelAdvice defaults: thin page stays crawlable but unindexed
            model.addAttribute("robotsDirective", SeoModelAdvice.NOINDEX_FOLLOW);
            model.addAttribute("noIndex", true);
        }

        log.debug("wikiPage() | return=wiki-detail (slug={}, sources={}, contradictions={}, notes={}, fullAccess={})",
                slug, page.sources().size(), contradictions.size(), analystNotes.size(), fullAccess);
        return "wiki-detail";
    }

    /**
     * Renders the contradictions feed page showing recent contradictions
     * across all wiki pages.
     *
     * @param days  number of days to look back (default 90)
     * @param model Thymeleaf model
     * @return view name "wiki-contradictions"
     */
    @GetMapping("/contradictions")
    public String contradictions(@RequestParam(defaultValue = "90") int days,
                                  Principal principal,
                                  Model model) {
        log.debug("contradictions() | days={}, principal={}", days,
                  principal != null ? principal.getName() : "anonymous");

        SubscriptionTier tier = tierResolver.resolveTier(principal);
        boolean fullAccess = tier == SubscriptionTier.SUBSCRIBER || tier == SubscriptionTier.DEMO || tier == SubscriptionTier.ENTERPRISE || tierResolver.isAdmin(principal);
        model.addAttribute("fullAccess", fullAccess);

        Instant since = Instant.now().minus(days, ChronoUnit.DAYS);
        List<Contradiction> contradictions = wikiQueryPort.recentContradictions(since);

        Map<String, String> contradictionTimestamps = new HashMap<>();
        Map<String, String> pageSlugTitles = new HashMap<>();
        int index = 0;
        for (Contradiction c : contradictions) {
            contradictionTimestamps.put(String.valueOf(index),
                    DISPLAY_FMT.format(c.detectedAt()) + " UTC");

            if (!pageSlugTitles.containsKey(c.pageSlug())) {
                WikiPage page = wikiQueryPort.getPage(c.pageSlug());
                pageSlugTitles.put(c.pageSlug(),
                        page != null ? page.title() : c.pageSlug());
            }
            index++;
        }

        // Collect all article IDs from prior and new sources across all contradictions
        List<String> allArticleIds = new ArrayList<>();
        for (Contradiction c : contradictions) {
            for (SourceRef s : c.priorSources()) {
                if (s.articleId() != null && s.articleId().length() <= 200
                        && !s.articleId().startsWith("CBM")) {
                    allArticleIds.add(s.articleId());
                }
            }
            for (SourceRef s : c.newSources()) {
                if (s.articleId() != null && s.articleId().length() <= 200
                        && !s.articleId().startsWith("CBM")) {
                    allArticleIds.add(s.articleId());
                }
            }
        }

        Map<String, String> articleUrlMap = new HashMap<>();
        Map<String, String> articleTitleMap = new HashMap<>();
        if (!allArticleIds.isEmpty()) {
            List<NewsArticleEntity> articles = articleRepository.findByArticleIdIn(allArticleIds);
            for (NewsArticleEntity entity : articles) {
                articleUrlMap.put(entity.getArticleId(), entity.getUrl());
                articleTitleMap.put(entity.getArticleId(), entity.getTitle());
            }
        }
        // Auto-construct PubMed URLs for IDs not found in the DB
        for (String aid : allArticleIds) {
            if (aid.startsWith("pubmed-") && !articleUrlMap.containsKey(aid)) {
                String pmid = aid.substring("pubmed-".length());
                articleUrlMap.put(aid, "https://pubmed.ncbi.nlm.nih.gov/" + pmid + "/");
                articleTitleMap.put(aid, "PubMed " + pmid);
            }
        }

        model.addAttribute("contradictions", contradictions);
        model.addAttribute("contradictionTimestamps", contradictionTimestamps);
        model.addAttribute("pageSlugTitles", pageSlugTitles);
        model.addAttribute("articleUrlMap", articleUrlMap);
        model.addAttribute("articleTitleMap", articleTitleMap);
        model.addAttribute("days", days);

        log.debug("contradictions() | return=wiki-contradictions (count={}, sources={})",
                contradictions.size(), allArticleIds.size());
        return "wiki-contradictions";
    }

    /**
     * Renders the "What Changed This Week" digest page showing newly created
     * pages, updated pages, and recent contradictions within a configurable
     * time window.
     *
     * @param days  number of days to look back (default 7)
     * @param model Thymeleaf model
     * @return view name "wiki-digest"
     */
    @GetMapping("/digest")
    public String digest(@RequestParam(defaultValue = "7") int days,
                         Principal principal,
                         Model model) {
        log.debug("digest() | days={}, principal={}", days,
                  principal != null ? principal.getName() : "anonymous");

        SubscriptionTier tier = tierResolver.resolveTier(principal);
        boolean fullAccess = tier == SubscriptionTier.SUBSCRIBER || tier == SubscriptionTier.DEMO || tier == SubscriptionTier.ENTERPRISE || tierResolver.isAdmin(principal);
        model.addAttribute("fullAccess", fullAccess);

        Instant since = Instant.now().minus(days, ChronoUnit.DAYS);

        // New pages created in the period
        List<WikiPageEntity> createdEntities = pageRepository.findByCreatedAtAfterOrderByCreatedAtDesc(since);
        List<Map<String, String>> newPages = new ArrayList<>();
        for (WikiPageEntity entity : createdEntities) {
            Map<String, String> entry = new HashMap<>();
            entry.put("slug", entity.getSlug());
            entry.put("title", entity.getTitle());
            entry.put("pageType", entity.getPageType());
            entry.put("date", DISPLAY_FMT.format(entity.getCreatedAt()) + " UTC");
            newPages.add(entry);
        }

        // Updated pages (revision > 1, updated in the period)
        List<WikiPageEntity> updatedEntities =
                pageRepository.findByUpdatedAtAfterAndRevisionGreaterThanOrderByUpdatedAtDesc(since, 1);
        List<Map<String, String>> updatedPages = new ArrayList<>();
        for (WikiPageEntity entity : updatedEntities) {
            Map<String, String> entry = new HashMap<>();
            entry.put("slug", entity.getSlug());
            entry.put("title", entity.getTitle());
            entry.put("pageType", entity.getPageType());
            entry.put("revision", String.valueOf(entity.getRevision()));
            entry.put("date", DISPLAY_FMT.format(entity.getUpdatedAt()) + " UTC");
            updatedPages.add(entry);
        }

        // Contradictions in the period
        List<Contradiction> contradictions = wikiQueryPort.recentContradictions(since);
        List<Map<String, String>> contradictionList = new ArrayList<>();
        for (Contradiction c : contradictions) {
            Map<String, String> entry = new HashMap<>();
            entry.put("pageSlug", c.pageSlug());
            WikiPage page = wikiQueryPort.getPage(c.pageSlug());
            entry.put("pageTitle", page != null ? page.title() : c.pageSlug());
            entry.put("priorClaim", c.priorClaim());
            entry.put("newClaim", c.newClaim());
            entry.put("date", DISPLAY_FMT.format(c.detectedAt()) + " UTC");
            contradictionList.add(entry);
        }

        // Total wiki page count
        long totalPages = pageRepository.count();

        model.addAttribute("newPages", newPages);
        model.addAttribute("updatedPages", updatedPages);
        model.addAttribute("contradictions", contradictionList);
        model.addAttribute("days", days);
        model.addAttribute("totalPages", totalPages);

        log.debug("digest() | return=wiki-digest (new={}, updated={}, contradictions={})",
                newPages.size(), updatedPages.size(), contradictionList.size());
        return "wiki-digest";
    }

    /**
     * Renders the "Ask the Wiki" conversational search page. Retrieves
     * relevant wiki pages for the query, converts them to pseudo-articles,
     * and synthesizes an AI answer grounded in wiki knowledge.
     *
     * @param q      optional search query
     * @param maxPages maximum wiki pages to include (default 5)
     * @param models optional list of AI model names to use
     * @param model  Thymeleaf model
     * @return view name "wiki-ask"
     */
    private static final java.util.Set<String> STOP_WORDS = java.util.Set.of(
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "being",
            "have", "has", "had", "do", "does", "did", "will", "would", "shall",
            "should", "may", "might", "must", "can", "could", "am", "i", "me",
            "my", "we", "our", "you", "your", "he", "she", "it", "they", "them",
            "this", "that", "these", "those", "what", "which", "who", "whom",
            "how", "when", "where", "why", "if", "or", "and", "but", "not", "no",
            "so", "to", "of", "in", "on", "at", "by", "for", "with", "about",
            "from", "into", "any", "all", "some", "there", "than", "then",
            "just", "also", "very", "too", "much", "many", "most", "more",
            "only", "other", "such", "each", "every", "both", "few", "own",
            "same", "tell", "give", "know", "get", "got", "please", "information");

    @GetMapping("/ask")
    public String askWiki(@RequestParam(required = false) String q,
                           @RequestParam(required = false, defaultValue = "5") int maxPages,
                           @RequestParam(required = false) List<String> models,
                           Principal principal,
                           Model model) {
        log.debug("askWiki() | q={}, maxPages={}, models={}, principal={}", q, maxPages, models,
                  principal != null ? principal.getName() : "anonymous");

        SubscriptionTier tier = tierResolver.resolveTier(principal);
        boolean fullAccess = tier == SubscriptionTier.SUBSCRIBER || tier == SubscriptionTier.DEMO || tier == SubscriptionTier.ENTERPRISE || tierResolver.isAdmin(principal);
        model.addAttribute("fullAccess", fullAccess);

        if (q != null && !q.isBlank()) {
            int resolvedMax = Math.max(1, Math.min(maxPages, 20));

            // Extract meaningful keywords from the query (strip stop words)
            List<WikiPage> pages = searchWikiByKeywords(q.trim(), resolvedMax);
            log.info("askWiki() | found {} wiki pages for query '{}'", pages.size(), q);

            List<AiSearchSynthesis> syntheses = new ArrayList<>();
            if (!pages.isEmpty()) {
                // Convert wiki pages to pseudo-articles for synthesis
                List<NewsArticle> pseudoArticles = new ArrayList<>();
                for (WikiPage page : pages) {
                    String body = page.contentMarkdown() != null ? page.contentMarkdown() : "";
                    // Truncate to 3000 chars to avoid token limits
                    if (body.length() > 3000) {
                        body = body.substring(0, 3000) + "...";
                    }
                    pseudoArticles.add(new NewsArticle(
                            page.slug(), page.title(),
                            URI.create(baseUrl + "/wiki/" + page.slug()),
                            body, "Wiki — " + page.pageType().name(),
                            null, null, "AIHealthcare Wiki",
                            "ACADEMIC", 1.0, page.createdAt()));
                }

                // Filter ports by requested model names — skip unavailable models
                List<AiSearchPort> selectedPorts = new ArrayList<>();
                if (models == null || models.isEmpty()) {
                    // Default to first available port (cheapest)
                    for (AiSearchPort port : aiSearchPorts) {
                        if (port.isAvailable()) {
                            selectedPorts.add(port);
                            break;
                        }
                    }
                } else {
                    for (AiSearchPort port : aiSearchPorts) {
                        if (!port.isAvailable()) {
                            continue;
                        }
                        for (String requested : models) {
                            if (port.modelName().equalsIgnoreCase(requested)) {
                                selectedPorts.add(port);
                                break;
                            }
                        }
                    }
                }

                // Synthesize
                for (AiSearchPort port : selectedPorts) {
                    try {
                        log.info("askWiki() | synthesizing with model '{}'", port.modelName());
                        AiSearchSynthesis synthesis = port.synthesize(q.trim(), pseudoArticles);
                        if (synthesis != null) {
                            syntheses.add(synthesis);
                        }
                    } catch (Exception e) {
                        log.error("askWiki() | synthesis failed for model '{}': {}",
                                port.modelName(), e.getMessage());
                        syntheses.add(new AiSearchSynthesis(
                                port.modelName(),
                                "Model not currently available.",
                                Collections.emptyList(), Instant.now()));
                    }
                }
            }

            // Build page display data
            Map<String, String> pageTimestamps = new HashMap<>();
            for (WikiPage page : pages) {
                Instant displayTime = page.updatedAt() != null ? page.updatedAt() : page.createdAt();
                pageTimestamps.put(page.slug(), DISPLAY_FMT.format(displayTime) + " UTC");
            }

            model.addAttribute("syntheses", syntheses);
            model.addAttribute("pages", pages);
            model.addAttribute("pageTimestamps", pageTimestamps);
            model.addAttribute("pageCount", pages.size());
            model.addAttribute("q", q);
            model.addAttribute("maxPages", resolvedMax);
            model.addAttribute("selectedModels", models != null ? models : List.of());
        }

        // Available model names for checkboxes — only show models with valid API keys
        List<String> availableModels = new ArrayList<>();
        for (AiSearchPort port : aiSearchPorts) {
            if (port.isAvailable()) {
                availableModels.add(port.modelName());
            }
        }
        model.addAttribute("availableModels", availableModels);

        log.debug("askWiki() | return=wiki-ask");
        return "wiki-ask";
    }

    /**
     * Searches wiki pages by extracting meaningful keywords from a natural-language
     * query, trying each keyword individually, and deduplicating results. Falls back
     * to returning all pages if no keywords produce matches.
     *
     * @param query      the natural-language search query
     * @param maxResults maximum pages to return
     * @return matching wiki pages, deduplicated by slug
     */
    private List<WikiPage> searchWikiByKeywords(String query, int maxResults) {
        log.debug("searchWikiByKeywords() | query={}, maxResults={}", query, maxResults);

        // First try the full query as-is
        List<WikiPage> pages = wikiQueryPort.findRelevantPages(query, maxResults);
        if (!pages.isEmpty()) {
            log.debug("searchWikiByKeywords() | return={} pages (full query match)", pages.size());
            return pages;
        }

        // Extract keywords by removing stop words and short tokens
        String cleaned = query.replaceAll("[^a-zA-Z0-9\\s]", " ").toLowerCase();
        String[] tokens = cleaned.split("\\s+");
        List<String> keywords = new ArrayList<>();
        for (String token : tokens) {
            if (token.length() >= 3 && !STOP_WORDS.contains(token)) {
                keywords.add(token);
            }
        }
        log.debug("searchWikiByKeywords() | extracted keywords={}", keywords);

        // Search for each keyword and collect unique pages
        Map<String, WikiPage> seen = new java.util.LinkedHashMap<>();
        for (String keyword : keywords) {
            if (seen.size() >= maxResults) {
                break;
            }
            List<WikiPage> matches = wikiQueryPort.findRelevantPages(keyword, maxResults);
            for (WikiPage match : matches) {
                if (!seen.containsKey(match.slug()) && seen.size() < maxResults) {
                    seen.put(match.slug(), match);
                }
            }
        }

        // If still no results, return all wiki pages (broad fallback)
        if (seen.isEmpty()) {
            log.info("searchWikiByKeywords() | no keyword matches, falling back to all pages");
            List<WikiPageEntity> allEntities = pageRepository.findAll();
            int count = 0;
            for (WikiPageEntity entity : allEntities) {
                if (count >= maxResults) break;
                WikiPage page = wikiQueryPort.getPage(entity.getSlug());
                if (page != null) {
                    seen.put(page.slug(), page);
                    count++;
                }
            }
        }

        List<WikiPage> result = new ArrayList<>(seen.values());
        log.debug("searchWikiByKeywords() | return={} pages", result.size());
        return result;
    }

    /**
     * Maps a {@link WikiPageIndexView} projection to a {@link WikiPage} for index display.
     * Sources and contentMarkdown are omitted — neither is needed for the index listing,
     * and loading them would transfer 833 KB/request of unused markdown from the DB.
     */
    private WikiPage indexViewToPage(WikiPageIndexView view) {
        log.debug("indexViewToPage() | slug={}", view.getSlug());
        WikiPage result = new WikiPage(
                view.getSlug(),
                view.getTitle(),
                WikiPageType.valueOf(view.getPageType()),
                PipeDelimitedUtils.split(view.getTags()),
                null,
                List.of(),
                PipeDelimitedUtils.split(view.getRelatedSlugs()),
                view.getCreatedAt(),
                view.getUpdatedAt(),
                view.getRevision()
        );
        log.debug("indexViewToPage() | return={}", result.slug());
        return result;
    }

    /**
     * Classifies a source reference into an evidence grade based on the source
     * name and article ID patterns.
     *
     * @param source the source reference
     * @param url    resolved URL (may be null)
     * @return evidence grade label
     */
    private String classifyEvidence(SourceRef source, String url) {
        String name = source.sourceName() != null ? source.sourceName().toLowerCase() : "";
        String aid = source.articleId() != null ? source.articleId().toLowerCase() : "";

        // Academic / peer-reviewed
        if (aid.startsWith("pubmed-") || name.contains("pubmed") || name.contains("arxiv")
                || name.contains("npj") || name.contains("lancet") || name.contains("jama")
                || name.contains("nejm") || name.contains("bmj")) {
            return "Peer-Reviewed";
        }

        // Regulatory
        if (name.contains("fda") || name.contains("who") || name.contains("nih")
                || name.contains("clinicaltrials") || name.contains("regulatory")
                || name.contains("ema")) {
            return "Regulatory";
        }

        // Industry analysis
        if (name.contains("beckers") || name.contains("healthcare it")
                || name.contains("healthcare dive") || name.contains("fierce")
                || name.contains("medcity") || name.contains("stat news")
                || name.contains("mit technology")) {
            return "Industry Analysis";
        }

        // Vendor / company sources
        if (name.contains("anthropic") || name.contains("openai") || name.contains("google")
                || name.contains("amazon") || name.contains("perplexity")
                || name.contains("competitor") || name.contains("huggingface")) {
            return "Vendor";
        }

        // News / general
        if (name.contains("google news") || name.contains("news")) {
            return "News Report";
        }

        return "Other";
    }

    /**
     * Returns a CSS color for the given evidence grade.
     *
     * @param grade the evidence grade label
     * @return hex color string
     */
    private String evidenceGradeColor(String grade) {
        if ("Peer-Reviewed".equals(grade)) return "#155724";
        if ("Regulatory".equals(grade)) return "#004085";
        if ("Industry Analysis".equals(grade)) return "#856404";
        if ("Vendor".equals(grade)) return "#6c757d";
        if ("News Report".equals(grade)) return "#495057";
        return "#888";
    }

}
