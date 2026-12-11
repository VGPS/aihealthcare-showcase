package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.NoisySourceEntry;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleStoragePort;
import com.wgblackmon.aihealthcare.domain.service.ArticleDeduplicator;
import com.wgblackmon.aihealthcare.domain.service.ArticleQualityFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * JPA-backed implementation of {@link ArticleStoragePort}.
 *
 * <p>Persists harvested {@link NewsArticle} domain records to the
 * {@code news_articles} table via {@link NewsArticleRepository}.  Deduplication
 * is performed per-article using {@link NewsArticleRepository#existsByUrl(String)};
 * any article whose URL already exists is silently skipped without error.
 * A second check, {@link #isDuplicateTitleSameDay(NewsArticle)}, catches the
 * same wire story harvested under two different URLs on the same calendar
 * day (see {@link ArticleDeduplicator}).
 *
 * <p>The domain {@link NewsArticle} record is converted to a
 * {@link NewsArticleEntity} inside this adapter — the entity never leaves the
 * infrastructure layer.  The {@code url} field is stored as a {@code String}
 * (the {@code java.net.URI} is converted via {@code toString()}).
 *
 * @author  Bill Blackmon
 * @version 1.3
 * @since   2026-04-11
 * @updated 2026-12-11
 */
@Slf4j
@Component
public class ArticleStorageAdapter implements ArticleStoragePort {

    private static final int ARTICLE_ID_MAX_LENGTH = 1024;
    private static final int TITLE_MAX_LENGTH = 1024;
    private static final int URL_MAX_LENGTH = 2048;
    private static final int TOPIC_MAX_LENGTH = 512;
    private static final int AUTHOR_MAX_LENGTH = 512;

    private final NewsArticleRepository repository;
    private final ArticleQualityFilter   articleQualityFilter;
    private final ArticleDeduplicator    articleDeduplicator;

    public ArticleStorageAdapter(NewsArticleRepository repository,
                                  ArticleQualityFilter articleQualityFilter,
                                  ArticleDeduplicator articleDeduplicator) {
        log.debug("ArticleStorageAdapter() | repository={}, articleQualityFilter={}, articleDeduplicator={}",
                  repository.getClass().getSimpleName(),
                  articleQualityFilter.getClass().getSimpleName(),
                  articleDeduplicator.getClass().getSimpleName());
        this.repository           = repository;
        this.articleQualityFilter = articleQualityFilter;
        this.articleDeduplicator  = articleDeduplicator;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Iterates the supplied list and checks each article's URL for an
     * existing row before inserting.  Duplicate URLs are skipped and logged
     * at DEBUG level.
     *
     * <p>When an article has a {@code publishedAt} date, a second check
     * compares its normalized title against every other article published
     * on that same calendar day (UTC) — catching the same wire story
     * harvested under two different URLs (e.g. a direct publisher feed and
     * a Google-News-redirect feed for the identical headline). See
     * {@link ArticleDeduplicator}.
     */
    @Override
    public void save(List<NewsArticle> articles) {
        log.debug("save() | articles={}", articles.size());

        int saved = 0;
        int skipped = 0;

        for (NewsArticle article : articles) {
            if (!articleQualityFilter.isUsable(article)) {
                log.debug("save() | skipping low-quality article title={}", article.title());
                skipped++;
                continue;
            }
            String urlString = article.url() != null ? article.url().toString() : "";
            if (repository.existsByUrl(urlString)) {
                log.debug("save() | skipping duplicate url={}", urlString);
                skipped++;
            } else if (isDuplicateTitleSameDay(article)) {
                log.debug("save() | skipping same-day duplicate title={}", article.title());
                skipped++;
            } else {
                try {
                    repository.save(toEntity(article));
                    saved++;
                } catch (RuntimeException e) {
                    log.warn("save() | failed to persist article {} — skipping. cause={}",
                            article.articleId(), e.getMessage());
                    skipped++;
                }
            }
        }

        log.info("save() | Persisted {} new articles, skipped {} duplicates", saved, skipped);
        log.debug("save() | return=void");
    }

    /**
     * Checks whether an article with the same normalized title was already
     * published (by any feed) on the same calendar day (UTC). Returns
     * {@code false} without querying when {@code publishedAt} is absent —
     * the check requires a date to bound its candidate window.
     *
     * @param article the incoming article, already past the URL dedup check
     * @return {@code true} if a same-day normalized-title match exists
     */
    private boolean isDuplicateTitleSameDay(NewsArticle article) {
        log.debug("isDuplicateTitleSameDay() | articleId={}", article.articleId());

        if (article.publishedAt() == null) {
            log.debug("isDuplicateTitleSameDay() | return=false (no publishedAt)");
            return false;
        }

        Instant dayStart = article.publishedAt().truncatedTo(ChronoUnit.DAYS);
        Instant dayEnd = dayStart.plus(1, ChronoUnit.DAYS).minusMillis(1);
        List<NewsArticleEntity> candidates = repository.findByPublishedAtBetween(dayStart, dayEnd);

        List<String> candidateTitles = new ArrayList<>();
        for (NewsArticleEntity candidate : candidates) {
            candidateTitles.add(candidate.getTitle());
        }

        boolean result = articleDeduplicator.isDuplicateTitle(article.title(), candidateTitles);
        log.debug("isDuplicateTitleSameDay() | return={}", result);
        return result;
    }

    @Override
    public long countAll() {
        log.debug("countAll() |");
        long result = repository.count();
        log.debug("countAll() | return={}", result);
        return result;
    }

    @Override
    public List<NoisySourceEntry> findNoisyCompetitorSources(int lookbackDays, int minOccurrences) {
        log.debug("findNoisyCompetitorSources() | lookbackDays={}, minOccurrences={}", lookbackDays, minOccurrences);

        Instant since = Instant.now().minus(lookbackDays, ChronoUnit.DAYS);
        List<Object[]> rows = repository.findNoisyCompetitorGroups(since, minOccurrences);

        List<NoisySourceEntry> result = new ArrayList<>();
        for (Object[] row : rows) {
            result.add(new NoisySourceEntry(
                    (String) row[0],
                    (String) row[1],
                    (Long) row[2],
                    (Instant) row[3]
            ));
        }

        log.debug("findNoisyCompetitorSources() | return={} flagged groups", result.size());
        return result;
    }

    private NewsArticleEntity toEntity(NewsArticle article) {
        log.debug("toEntity() | articleId={}", article.articleId());

        String url = article.url() != null ? article.url().toString() : "";
        NewsArticleEntity entity = new NewsArticleEntity();
        entity.setArticleId(truncate(article.articleId(), article.articleId(), "articleId", ARTICLE_ID_MAX_LENGTH));
        entity.setTitle(truncate(article.articleId(), article.title(), "title", TITLE_MAX_LENGTH));
        entity.setUrl(truncate(article.articleId(), url, "url", URL_MAX_LENGTH));
        entity.setBodyText(article.bodyText());
        entity.setTopic(truncate(article.articleId(), article.topic(), "topic", TOPIC_MAX_LENGTH));
        entity.setAuthor(truncate(article.articleId(), article.author(), "author", AUTHOR_MAX_LENGTH));
        entity.setTopicId(article.topicId());
        entity.setSourceName(article.sourceName());
        entity.setSourceTier(article.sourceTier());
        entity.setSourceWeight(article.sourceWeight());
        entity.setPublishedAt(article.publishedAt());

        log.debug("toEntity() | return={}", entity.getArticleId());
        return entity;
    }

    /**
     * Clips a value to the database column's max length, logging a warning
     * when clipping actually occurs. RSS entry URIs (used as both the
     * article id and the url) have no length guarantee — some feeds
     * (Google News in particular) emit URLs long enough to overflow even
     * these generous bounds.
     *
     * @param articleId the owning article's id, for the warning log
     * @param value     the value to clip; null passes through unchanged
     * @param fieldName the column name, for the warning log
     * @param maxLength the column's max length
     * @return the value, clipped to {@code maxLength} characters if needed
     */
    private String truncate(String articleId, String value, String fieldName, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        log.error("truncate() | article {} field '{}' is {} chars, exceeding column limit of {} — clipping",
                articleId, fieldName, value.length(), maxLength);
        return value.substring(0, maxLength);
    }
}
