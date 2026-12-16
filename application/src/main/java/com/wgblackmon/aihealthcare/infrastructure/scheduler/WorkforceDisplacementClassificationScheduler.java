package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceClassificationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Daily scheduler that scans recently harvested COMPETITOR/INDUSTRY/PERPLEXITY
 * tier articles and proposes new {@link WorkforceDisplacementEvent} records via
 * {@link WorkforceClassificationPort}. Mirrors {@code LiabilityClassificationScheduler}.
 *
 * <p>The tier list intentionally omits LEGAL — the "Healthcare Outsourcing and
 * Jobs Layoffs" topic and the Aug 2026 Perplexity outsourcing research digest
 * (the richest source material for this classifier) land under COMPETITOR,
 * INDUSTRY, and PERPLEXITY tiers, confirmed against the live article corpus.
 *
 * <p>Each article is checked against existing events by {@code sourceUrl}
 * before classification to prevent duplicates. Proposed events are saved with
 * {@code status = PENDING_REVIEW} for admin approval at
 * {@code /admin/workforce-displacement}.
 *
 * <p>Processing is capped at {@code aihealthcare.workforce-displacement.max-articles-per-run}
 * articles per execution to bound LLM token spend.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Component
public class WorkforceDisplacementClassificationScheduler {

    private static final List<String> SCAN_TIERS = List.of("COMPETITOR", "INDUSTRY", "PERPLEXITY");

    private final NewsArticleRepository        articleRepository;
    private final WorkforceDisplacementPort    eventPort;
    private final WorkforceClassificationPort  classificationPort;
    private final int                          lookbackDays;
    private final int                          maxArticlesPerRun;

    public WorkforceDisplacementClassificationScheduler(
            NewsArticleRepository articleRepository,
            WorkforceDisplacementPort eventPort,
            WorkforceClassificationPort classificationPort,
            @Value("${aihealthcare.workforce-displacement.lookback-days:7}") int lookbackDays,
            @Value("${aihealthcare.workforce-displacement.max-articles-per-run:20}") int maxArticlesPerRun) {
        log.debug("WorkforceDisplacementClassificationScheduler() | lookbackDays={}, maxArticlesPerRun={}",
                  lookbackDays, maxArticlesPerRun);
        this.articleRepository  = articleRepository;
        this.eventPort          = eventPort;
        this.classificationPort = classificationPort;
        this.lookbackDays       = lookbackDays;
        this.maxArticlesPerRun  = maxArticlesPerRun;
    }

    @Scheduled(cron = "${aihealthcare.workforce-displacement.classification-cron:0 55 6 * * ?}")
    public void scanAndPropose() {
        log.info("scanAndPropose() | starting COMPETITOR+INDUSTRY+PERPLEXITY tier scan, lookbackDays={}, max={}",
                 lookbackDays, maxArticlesPerRun);

        Instant cutoff = Instant.now().minus(lookbackDays, ChronoUnit.DAYS);
        List<NewsArticleEntity> candidates = articleRepository
                .findBySourceTierInAndCreatedAtAfter(SCAN_TIERS, cutoff);

        log.info("scanAndPropose() | found {} candidate articles since cutoff", candidates.size());

        int processed = 0;
        int proposed  = 0;
        int skipped   = 0;

        for (NewsArticleEntity entity : candidates) {
            if (processed >= maxArticlesPerRun) {
                log.info("scanAndPropose() | reached maxArticlesPerRun={}, stopping", maxArticlesPerRun);
                break;
            }

            String url = entity.getUrl();
            if (url == null || eventPort.existsBySourceUrl(url)) {
                skipped++;
                continue;
            }

            NewsArticle article = toArticle(entity);
            Optional<WorkforceDisplacementEvent> proposal = classificationPort.classify(article);
            proposal.ifPresent(event -> {
                eventPort.save(event);
                log.info("scanAndPropose() | proposed event: title={}, type={}",
                         event.title(), event.eventType());
            });
            if (proposal.isPresent()) proposed++;
            processed++;
        }

        log.info("scanAndPropose() | return=void, processed={}, proposed={}, skipped={}",
                 processed, proposed, skipped);
    }

    private NewsArticle toArticle(NewsArticleEntity e) {
        URI url = null;
        try {
            if (e.getUrl() != null) url = URI.create(e.getUrl());
        } catch (IllegalArgumentException ex) {
            log.warn("toArticle() | invalid URI for articleId={}", e.getArticleId());
        }
        return new NewsArticle(
                e.getArticleId(),
                e.getTitle(),
                url,
                e.getBodyText(),
                e.getTopic(),
                e.getAuthor(),
                e.getTopicId(),
                e.getSourceName(),
                e.getSourceTier(),
                e.getSourceWeight(),
                e.getPublishedAt()
        );
    }
}
