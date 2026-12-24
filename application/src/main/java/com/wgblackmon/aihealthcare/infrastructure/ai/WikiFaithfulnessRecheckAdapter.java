package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.FaithfulnessCheckResult;
import com.wgblackmon.aihealthcare.domain.model.FaithfulnessVerdict;
import com.wgblackmon.aihealthcare.domain.model.SourceRef;
import com.wgblackmon.aihealthcare.domain.model.WikiPage;
import com.wgblackmon.aihealthcare.domain.model.WikiPageType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WikiFaithfulnessPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiPageRepository;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.WikiSourceRefRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Re-runs the W-FAITH faithfulness judge over wiki pages that were persisted before the gate worked.
 *
 * <p>Takes up to {@code limit} still-{@code UNCHECKED} pages, rebuilds each page's source text from the
 * real article bodies behind its {@code wiki_source_refs}, and sends them through the same
 * {@link WikiFaithfulnessPort} the compile pipeline uses (5 pages per LLM call). Stores the verdict and
 * rationale on the page; it never edits page content, bumps the revision, or deletes anything.
 * A page with no source ref whose article has at least {@link WikiCompilationAdapter#MIN_SOURCE_BODY_CHARS}
 * of body text cannot be judged: it is marked "Not checkable" (so later runs skip it) and does not count
 * against {@code limit}. A judge failure leaves the page {@code UNCHECKED} to be retried.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-24
 * @updated 2026-12-24
 */
@Slf4j
@Component
public class WikiFaithfulnessRecheckAdapter {

    static final String NOT_CHECKABLE_PREFIX = "Not checkable";
    private static final int SCAN_CHUNK = 200;
    private static final int EXCERPT_CAP = 2000;

    /** Outcome of one re-check run. */
    public record RecheckSummary(int limit, int checked, int notCheckable,
                                 int grounded, int minorExpansion, int unsupported, int stillUnchecked) {}

    private final WikiPageRepository pageRepository;
    private final WikiSourceRefRepository sourceRefRepository;
    private final NewsArticleRepository newsArticleRepository;
    private final WikiFaithfulnessPort faithfulnessPort;

    public WikiFaithfulnessRecheckAdapter(WikiPageRepository pageRepository,
                                          WikiSourceRefRepository sourceRefRepository,
                                          NewsArticleRepository newsArticleRepository,
                                          WikiFaithfulnessPort faithfulnessPort) {
        this.pageRepository = pageRepository;
        this.sourceRefRepository = sourceRefRepository;
        this.newsArticleRepository = newsArticleRepository;
        this.faithfulnessPort = faithfulnessPort;
    }

    public RecheckSummary recheckUnchecked(int limit) {
        log.debug("recheckUnchecked() | limit={}", limit);

        List<WikiPage> toCheck = new ArrayList<>();
        Map<String, List<SourceRef>> sourcesBySlug = new HashMap<>();
        int notCheckable = 0;

        while (toCheck.size() < limit) {
            List<WikiPageEntity> chunk = pageRepository.findRecheckCandidates(PageRequest.of(0, SCAN_CHUNK));
            if (chunk.isEmpty()) {
                break;
            }
            for (WikiPageEntity entity : chunk) {
                if (toCheck.size() >= limit) {
                    break;
                }
                List<SourceRef> sources = loadSourcesWithBody(entity.getSlug());
                if (sources.isEmpty()) {
                    entity.setFaithfulnessNote(NOT_CHECKABLE_PREFIX + " " + LocalDate.now()
                            + ": no cited source has article body text on record.");
                    pageRepository.save(entity);
                    notCheckable++;
                    continue;
                }
                WikiPage page = toDomain(entity, sources);
                if (page == null) {
                    entity.setFaithfulnessNote(NOT_CHECKABLE_PREFIX + " " + LocalDate.now()
                            + ": page could not be loaded for checking.");
                    pageRepository.save(entity);
                    notCheckable++;
                    continue;
                }
                toCheck.add(page);
                sourcesBySlug.put(entity.getSlug(), sources);
                // Park it so the next chunk query does not return it again before its verdict is saved.
                entity.setFaithfulnessNote("Re-check in progress " + LocalDate.now());
                pageRepository.save(entity);
            }
        }

        int grounded = 0;
        int minor = 0;
        int unsupported = 0;
        int stillUnchecked = 0;
        if (!toCheck.isEmpty()) {
            List<FaithfulnessCheckResult> results;
            try {
                results = faithfulnessPort.checkFaithfulness(toCheck, sourcesBySlug);
            } catch (RuntimeException e) {
                log.error("recheckUnchecked() | judge call failed: {}", e.getMessage());
                results = List.of();   // pages fall through to "still unchecked" and are un-parked below
            }
            Map<String, FaithfulnessCheckResult> bySlug = new HashMap<>();
            for (FaithfulnessCheckResult r : results) {
                bySlug.put(r.pageSlug(), r);
            }
            for (WikiPage page : toCheck) {
                WikiPageEntity entity = pageRepository.findById(page.slug()).orElse(null);
                if (entity == null) {
                    continue;
                }
                FaithfulnessCheckResult r = bySlug.get(page.slug());
                if (r == null || r.verdict() == FaithfulnessVerdict.UNCHECKED) {
                    entity.setFaithfulnessNote(null);   // judge failed: back in the queue for the next run
                    pageRepository.save(entity);
                    stillUnchecked++;
                    continue;
                }
                entity.setFaithfulnessStatus(r.verdict().name());
                entity.setFaithfulnessNote("Re-checked " + LocalDate.now() + ": " + (r.rationale() == null ? "" : r.rationale()));
                pageRepository.save(entity);
                switch (r.verdict()) {
                    case GROUNDED -> grounded++;
                    case MINOR_EXPANSION -> minor++;
                    case UNSUPPORTED -> unsupported++;
                    default -> stillUnchecked++;
                }
            }
        }

        RecheckSummary summary = new RecheckSummary(limit, toCheck.size(), notCheckable,
                grounded, minor, unsupported, stillUnchecked);
        log.info("recheckUnchecked() | {}", summary);
        log.debug("recheckUnchecked() | return={}", summary);
        return summary;
    }

    /** Source refs whose article has real body text, with the excerpt filled from the article body. */
    private List<SourceRef> loadSourcesWithBody(String slug) {
        List<SourceRef> sources = new ArrayList<>();
        for (WikiSourceRefEntity ref : sourceRefRepository.findByPageSlug(slug)) {
            String body = newsArticleRepository.findById(ref.getArticleId())
                    .map(a -> a.getBodyText())
                    .orElse(null);
            if (body == null || body.length() < WikiCompilationAdapter.MIN_SOURCE_BODY_CHARS) {
                continue;
            }
            String excerpt = body.length() > EXCERPT_CAP ? body.substring(0, EXCERPT_CAP) + "..." : body;
            String name = ref.getSourceName() == null || ref.getSourceName().isBlank() ? "source" : ref.getSourceName();
            LocalDate harvested = ref.getHarvestedOn() != null ? ref.getHarvestedOn() : LocalDate.now();
            sources.add(new SourceRef(ref.getArticleId(), name, harvested, excerpt));
        }
        return sources;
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
