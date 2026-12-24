package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.FaithfulnessCheckResult;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessVerdict;
import com.wgblackmon.aihealthcare.domain.model.SourceRef;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.model.WikiPageType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiFaithfulnessPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Re-attaches source articles to wiki pages that lost them (the pre-Dec-8 ID bug left them with no
 * {@code wiki_source_refs}), then verifies the attachment with the faithfulness judge.
 *
 * <p>For each source-less page: find the nearest articles in the vector store (candidates, not proof),
 * keep those with real body text, and send page + candidates through {@link WikiFaithfulnessPort}.
 * Only a GROUNDED or MINOR_EXPANSION verdict attaches the candidates as {@code wiki_source_refs}
 * (labelled {@value #SOURCE_LABEL} so the method is visible); UNSUPPORTED is recorded and left for
 * quarantine; a page with no usable candidate is just marked tried. Page content is never edited.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-24
 * @updated 2026-12-24
 */
@Slf4j
@Component
public class WikiSourceReattachAdapter {

    static final String SOURCE_LABEL = "similarity-matched, judge-verified";
    private static final int CANDIDATE_POOL = 12;
    private static final int MAX_SOURCES_PER_PAGE = 4;
    private static final double SIMILARITY_THRESHOLD = 0.5;
    private static final int EXCERPT_CAP = 2000;
    private static final int QUERY_CAP = 600;

    /** Outcome of one re-attach run. */
    public record ReattachSummary(int processed, int noCandidates, int attachedGrounded,
                                  int attachedMinorExpansion, int unsupported, int judgeFailed) {}

    private final WikiPageRepository pageRepository;
    private final WikiSourceRefRepository sourceRefRepository;
    private final NewsArticleRepository newsArticleRepository;
    private final WikiFaithfulnessPort faithfulnessPort;
    private final VectorStore vectorStore;

    public WikiSourceReattachAdapter(WikiPageRepository pageRepository,
                                     WikiSourceRefRepository sourceRefRepository,
                                     NewsArticleRepository newsArticleRepository,
                                     WikiFaithfulnessPort faithfulnessPort,
                                     VectorStore vectorStore) {
        this.pageRepository = pageRepository;
        this.sourceRefRepository = sourceRefRepository;
        this.newsArticleRepository = newsArticleRepository;
        this.faithfulnessPort = faithfulnessPort;
        this.vectorStore = vectorStore;
    }

    public ReattachSummary reattach(int limit) {
        log.debug("reattach() | limit={}", limit);

        List<WikiPageEntity> entities = pageRepository.findReattachCandidates(PageRequest.of(0, limit));
        List<WikiPage> toJudge = new ArrayList<>();
        Map<String, List<SourceRef>> candidatesBySlug = new HashMap<>();
        int noCandidates = 0;

        for (WikiPageEntity entity : entities) {
            List<SourceRef> candidates = findCandidates(entity);
            WikiPage page = candidates.isEmpty() ? null : toDomain(entity, candidates);
            if (page == null) {
                entity.setFaithfulnessNote("Reattach tried " + LocalDate.now()
                        + ": no similar article with body text found.");
                pageRepository.save(entity);
                noCandidates++;
                continue;
            }
            toJudge.add(page);
            candidatesBySlug.put(entity.getSlug(), candidates);
            entity.setFaithfulnessNote("Reattach in progress " + LocalDate.now());
            pageRepository.save(entity);
        }

        int grounded = 0;
        int minor = 0;
        int unsupported = 0;
        int judgeFailed = 0;
        if (!toJudge.isEmpty()) {
            List<FaithfulnessCheckResult> results;
            try {
                results = faithfulnessPort.checkFaithfulness(toJudge, candidatesBySlug);
            } catch (RuntimeException e) {
                log.error("reattach() | judge call failed: {}", e.getMessage());
                results = List.of();
            }
            Map<String, FaithfulnessCheckResult> bySlug = new HashMap<>();
            for (FaithfulnessCheckResult r : results) {
                bySlug.put(r.pageSlug(), r);
            }
            for (WikiPage page : toJudge) {
                WikiPageEntity entity = pageRepository.findById(page.slug()).orElse(null);
                if (entity == null) {
                    continue;
                }
                FaithfulnessCheckResult r = bySlug.get(page.slug());
                if (r == null || r.verdict() == FaithfulnessVerdict.UNCHECKED) {
                    entity.setFaithfulnessNote(null);   // back in the queue for the next run
                    pageRepository.save(entity);
                    judgeFailed++;
                    continue;
                }
                String rationale = r.rationale() == null ? "" : r.rationale();
                if (r.verdict() == FaithfulnessVerdict.UNSUPPORTED) {
                    entity.setFaithfulnessStatus(FaithfulnessVerdict.UNSUPPORTED.name());
                    entity.setFaithfulnessNote("Reattach tried " + LocalDate.now() + ": " + rationale);
                    unsupported++;
                } else {
                    attach(page.slug(), candidatesBySlug.get(page.slug()));
                    entity.setFaithfulnessStatus(r.verdict().name());
                    entity.setFaithfulnessNote("Reattached " + LocalDate.now()
                            + " (sources found by similarity, then judge-verified): " + rationale);
                    if (r.verdict() == FaithfulnessVerdict.GROUNDED) {
                        grounded++;
                    } else {
                        minor++;
                    }
                }
                pageRepository.save(entity);
            }
        }

        ReattachSummary summary = new ReattachSummary(entities.size(), noCandidates, grounded, minor, unsupported, judgeFailed);
        log.info("reattach() | {}", summary);
        log.debug("reattach() | return={}", summary);
        return summary;
    }

    private List<SourceRef> findCandidates(WikiPageEntity entity) {
        String content = entity.getContentMarkdown() == null ? "" : entity.getContentMarkdown();
        String query = entity.getTitle() + "\n" + (content.length() > QUERY_CAP ? content.substring(0, QUERY_CAP) : content);
        List<Document> docs;
        try {
            docs = vectorStore.similaritySearch(SearchRequest.builder()
                    .query(query).topK(CANDIDATE_POOL).similarityThreshold(SIMILARITY_THRESHOLD).build());
        } catch (RuntimeException e) {
            log.warn("findCandidates() | vector search failed for slug={}: {}", entity.getSlug(), e.getMessage());
            return List.of();
        }
        Set<String> articleIds = new LinkedHashSet<>();
        for (Document doc : docs) {
            Object id = doc.getMetadata().get("articleId");   // wiki-page vectors carry "slug", not "articleId"
            if (id != null) {
                articleIds.add(id.toString());
            }
        }
        List<SourceRef> refs = new ArrayList<>();
        for (String articleId : articleIds) {
            if (refs.size() >= MAX_SOURCES_PER_PAGE) {
                break;
            }
            NewsArticleEntity article = newsArticleRepository.findById(articleId).orElse(null);
            if (article == null || article.getBodyText() == null
                    || article.getBodyText().length() < WikiCompilationAdapter.MIN_SOURCE_BODY_CHARS) {
                continue;
            }
            String body = article.getBodyText();
            String excerpt = body.length() > EXCERPT_CAP ? body.substring(0, EXCERPT_CAP) + "..." : body;
            LocalDate harvested = article.getCreatedAt() != null
                    ? article.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate() : LocalDate.now();
            refs.add(new SourceRef(articleId, SOURCE_LABEL, harvested, excerpt));
        }
        return refs;
    }

    private void attach(String slug, List<SourceRef> sources) {
        for (SourceRef source : sources) {
            WikiSourceRefEntity ref = new WikiSourceRefEntity();
            ref.setPageSlug(slug);
            ref.setArticleId(source.articleId());
            ref.setSourceName(source.sourceName());
            ref.setHarvestedOn(source.harvestedOn());
            ref.setExcerpt(source.excerpt());
            sourceRefRepository.save(ref);
        }
    }

    private WikiPage toDomain(WikiPageEntity entity, List<SourceRef> sources) {
        try {
            return new WikiPage(entity.getSlug(), entity.getTitle(), WikiPageType.valueOf(entity.getPageType()),
                    List.of(), entity.getContentMarkdown(), sources, List.of(),
                    entity.getCreatedAt(), entity.getUpdatedAt(), entity.getRevision());
        } catch (RuntimeException e) {
            log.warn("toDomain() | slug={} not loadable: {}", entity.getSlug(), e.getMessage());
            return null;
        }
    }
}
