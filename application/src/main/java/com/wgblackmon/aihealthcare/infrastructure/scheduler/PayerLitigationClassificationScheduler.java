package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationClassificationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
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

/**
 * Daily scheduler that scans recently harvested LEGAL + INDUSTRY tier articles
 * (the payer trade-press feeds land as INDUSTRY) and proposes new
 * {@link PayerLitigationEvent} records via {@link PayerLitigationClassificationPort}.
 * Mirrors {@code LiabilityClassificationScheduler}.
 *
 * <p>Each article is checked against existing cases by {@code sourceUrl}
 * before classification to prevent duplicates. Proposed cases are saved with
 * {@code caseStatus = PENDING_REVIEW} for admin approval at {@code /admin/payer-litigation}.
 *
 * <p>Processing is capped at {@code aihealthcare.payer-litigation.max-articles-per-run}
 * articles per execution to bound LLM token spend.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
@Slf4j
@Component
public class PayerLitigationClassificationScheduler {

    private static final List<String> SCAN_TIERS = List.of("LEGAL", "INDUSTRY");

    private final NewsArticleRepository                 articleRepository;
    private final PayerLitigationPort                    casePort;
    private final PayerLitigationClassificationPort       classificationPort;
    private final int                                     lookbackDays;
    private final int                                     maxArticlesPerRun;

    public PayerLitigationClassificationScheduler(
            NewsArticleRepository articleRepository,
            PayerLitigationPort casePort,
            PayerLitigationClassificationPort classificationPort,
            @Value("${aihealthcare.payer-litigation.lookback-days:7}") int lookbackDays,
            @Value("${aihealthcare.payer-litigation.max-articles-per-run:20}") int maxArticlesPerRun) {
        log.debug("PayerLitigationClassificationScheduler() | lookbackDays={}, maxArticlesPerRun={}",
                  lookbackDays, maxArticlesPerRun);
        this.articleRepository  = articleRepository;
        this.casePort           = casePort;
        this.classificationPort = classificationPort;
        this.lookbackDays       = lookbackDays;
        this.maxArticlesPerRun  = maxArticlesPerRun;
    }

    @Scheduled(cron = "${aihealthcare.payer-litigation.classification-cron:0 50 6 * * ?}")
    public void scanAndPropose() {
        log.info("scanAndPropose() | starting LEGAL+INDUSTRY tier scan, lookbackDays={}, max={}",
                 lookbackDays, maxArticlesPerRun);

        Instant cutoff = Instant.now().minus(lookbackDays, ChronoUnit.DAYS);
        List<NewsArticleEntity> candidates = articleRepository
                .findBySourceTierInAndCreatedAtAfter(SCAN_TIERS, cutoff);

        log.info("scanAndPropose() | found {} LEGAL+INDUSTRY articles since cutoff", candidates.size());

        int processed = 0;
        int proposed  = 0;
        int skipped   = 0;

        for (NewsArticleEntity entity : candidates) {
            if (processed >= maxArticlesPerRun) {
                log.info("scanAndPropose() | reached maxArticlesPerRun={}, stopping", maxArticlesPerRun);
                break;
            }

            String url = entity.getUrl();
            if (url == null || casePort.existsBySourceUrl(url)) {
                skipped++;
                continue;
            }

            NewsArticle article = toArticle(entity);
            java.util.Optional<PayerLitigationEvent> proposal = classificationPort.classify(article);
            proposal.ifPresent(event -> {
                casePort.save(event);
                log.info("scanAndPropose() | proposed case: caption={}, defendant={}",
                         event.caseCaption(), event.defendant());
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
