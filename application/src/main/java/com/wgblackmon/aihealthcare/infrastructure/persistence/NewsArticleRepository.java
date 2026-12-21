package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link NewsArticleEntity}.
 *
 * <p>The {@code existsByUrl} method is the deduplication gate used by
 * {@link ArticleStorageAdapter} before every insert — duplicate URLs are
 * silently skipped per the {@link com.wgblackmon.aihealthcare.domain.port.outbound.ArticleStoragePort}
 * contract.
 *
 * <p>The {@code findByTopic} method backs the DB-based implementation of
 * {@link com.wgblackmon.aihealthcare.domain.port.outbound.ArticleIngestionPort#fetchArticles},
 * replacing the stub that previously returned an empty list.
 *
 * <p>{@code searchArticleIdsByFullText} backs the lexical leg of
 * {@code VectorStoreArticleSearchAdapter}'s hybrid search — Postgres native
 * {@code tsvector}/{@code ts_rank} full-text ranking over title + body, computed
 * on the fly (no stored {@code tsvector} column or GIN index yet; fine at the
 * current article volume, worth indexing if it grows large enough to matter).
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-04-11
 * @updated 2026-12-20
 */
public interface NewsArticleRepository extends JpaRepository<NewsArticleEntity, String>,
                JpaSpecificationExecutor<NewsArticleEntity> {

    /**
     * Finds all articles that have not yet been embedded into the vector store.
     *
     * @return list of un-embedded entities; empty if all are embedded
     */
    List<NewsArticleEntity> findByEmbeddedFalse();

    /**
     * Returns {@code true} if an article with the given URL already exists.
     * Used for deduplication in {@link ArticleStorageAdapter}.
     *
     * @param url the article URL as a string
     * @return {@code true} if a matching row exists
     */
    boolean existsByUrl(String url);

    /**
     * Finds an article by its exact URL. Used by the graph leg of hybrid
     * search to resolve a {@code CompanyRelationship.evidenceArticleId()} —
     * which is the article's URL when one exists, falling back to the
     * article ID only when it doesn't (see {@code RelationshipClassificationAdapter}).
     *
     * @param url the article URL as a string
     * @return the matching entity, or empty if no article has this URL
     */
    Optional<NewsArticleEntity> findByUrl(String url);

    /**
     * Finds all articles belonging to the given topic name.
     *
     * @param topic the topic name to filter by (e.g. the feed source name)
     * @return list of matching entities; empty if none found
     */
    List<NewsArticleEntity> findByTopic(String topic);

    /**
     * Finds articles whose topic contains the given keyword (case-insensitive)
     * and that were created on or after the given cutoff instant.
     *
     * @param topic   substring to match against the topic column (case-insensitive)
     * @param cutoff  only articles created at or after this instant are returned
     * @return list of matching entities; empty if none found
     */
    List<NewsArticleEntity> findByTopicContainingIgnoreCaseAndCreatedAtAfter(
            String topic, Instant cutoff);

    /**
     * Finds articles whose topic contains the given keyword (case-insensitive)
     * and that were published on or after the given cutoff instant.
     *
     * @param topic   substring to match against the topic column (case-insensitive)
     * @param cutoff  only articles published at or after this instant are returned
     * @return list of matching entities; empty if none found
     */
    List<NewsArticleEntity> findByTopicContainingIgnoreCaseAndPublishedAtAfter(
            String topic, Instant cutoff);

    /**
     * Finds articles whose topic contains the given keyword (case-insensitive),
     * with no date restriction.
     *
     * @param topic substring to match against the topic column (case-insensitive)
     * @return list of matching entities; empty if none found
     */
    List<NewsArticleEntity> findByTopicContainingIgnoreCase(String topic);

    /**
     * Finds all articles whose IDs are in the given list.
     * Used by the prompt evaluation framework to load specific articles.
     *
     * @param articleIds the article IDs to search for
     * @return list of matching entities; may be smaller than the input if some IDs are missing
     */
    List<NewsArticleEntity> findByArticleIdIn(List<String> articleIds);

    /**
     * Finds articles whose title contains the given keyword (case-insensitive).
     *
     * @param keyword substring to match against the title column
     * @return list of matching entities; empty if none found
     */
    List<NewsArticleEntity> findByTitleContainingIgnoreCase(String keyword);

    List<NewsArticleEntity> findBySourceTierAndCreatedAtAfter(String sourceTier, java.time.Instant cutoff);

    List<NewsArticleEntity> findBySourceTierInAndCreatedAtAfter(List<String> sourceTiers, java.time.Instant cutoff);

    /**
     * Finds real news articles mentioning a company name in the title,
     * excluding synthetic discovery entries (topic = 'New AI Healthcare Companies').
     *
     * @param keyword substring to match against the title column (case-insensitive)
     * @return list of matching entities; empty if none found
     */
    @Query("SELECT n FROM NewsArticleEntity n WHERE LOWER(n.title) LIKE LOWER(CONCAT('%', :keyword, '%')) "
         + "AND n.topic <> 'New AI Healthcare Companies' ORDER BY n.createdAt DESC")
    List<NewsArticleEntity> findRealArticlesByCompanyName(String keyword);

    /**
     * Returns article counts grouped by {@code sourceTier}, ordered by count descending.
     * Each element is a two-element {@code Object[]} where index 0 is the tier string
     * and index 1 is the {@code Long} count.
     *
     * @return list of [sourceTier, count] pairs
     */
    @Query("SELECT n.sourceTier, COUNT(n) FROM NewsArticleEntity n GROUP BY n.sourceTier ORDER BY COUNT(n) DESC")
    List<Object[]> countBySourceTierGrouped();

    /**
     * Returns article counts grouped by {@code topic}, ordered by count descending.
     * Each element is a two-element {@code Object[]} where index 0 is the topic string
     * and index 1 is the {@code Long} count.
     *
     * @return list of [topic, count] pairs
     */
    @Query("SELECT n.topic, COUNT(n) FROM NewsArticleEntity n GROUP BY n.topic ORDER BY COUNT(n) DESC")
    List<Object[]> countByTopicGrouped();

    /**
     * Counts articles whose {@code createdAt} is strictly after the given instant.
     * Used to compute 7-day and 30-day ingestion windows.
     *
     * @param since the lower-bound instant (exclusive)
     * @return count of matching articles
     */
    long countByCreatedAtAfter(Instant since);

    /**
     * Returns articles created on or after the given instant, ordered by creation
     * time ascending. Used for building time-series chart data.
     *
     * @param since the lower-bound instant (inclusive via "after or equal")
     * @return list of matching entities, oldest first
     */
    List<NewsArticleEntity> findByCreatedAtAfterOrderByCreatedAtAsc(Instant since);

    /**
     * Finds articles created between the given from and to instants (inclusive).
     *
     * @param from start of range (inclusive)
     * @param to   end of range (inclusive)
     * @return matching entities ordered by createdAt ascending
     */
    List<NewsArticleEntity> findByCreatedAtBetweenOrderByCreatedAtAsc(Instant from, Instant to);

    /**
     * Returns article counts grouped by date (cast to DATE), for articles created
     * after the given instant. Each element is a two-element {@code Object[]} where
     * index 0 is the date ({@code java.sql.Date}) and index 1 is the {@code Long} count.
     *
     * @param since the lower-bound instant (exclusive)
     * @return list of [date, count] pairs ordered by date ascending
     */
    @Query("SELECT CAST(n.createdAt AS date), COUNT(n) FROM NewsArticleEntity n "
         + "WHERE n.createdAt > :since GROUP BY CAST(n.createdAt AS date) "
         + "ORDER BY CAST(n.createdAt AS date) ASC")
    List<Object[]> countByDayGrouped(Instant since);

    /**
     * Returns the earliest {@code createdAt} timestamp across all articles.
     * Used to display the ingestion start date on the analytics dashboard.
     *
     * @return the earliest creation instant, or empty if no articles exist
     */
    @Query("SELECT MIN(n.createdAt) FROM NewsArticleEntity n")
    java.util.Optional<Instant> findEarliestCreatedAt();

    /**
     * Counts articles per (topic, calendar year, calendar month) based on
     * {@code publishedAt}, across all history. Used to render a topic-volume-
     * over-time view with zero LLM involvement — pure SQL aggregation.
     *
     * @return list of [topic, year, month, count] rows, ordered by topic then
     *         chronologically; year/month come back as {@code Double} since
     *         JPQL {@code EXTRACT} returns a numeric type on Postgres
     */
    @Query("SELECT n.topic, EXTRACT(YEAR FROM n.publishedAt), EXTRACT(MONTH FROM n.publishedAt), COUNT(n) "
         + "FROM NewsArticleEntity n WHERE n.publishedAt IS NOT NULL AND n.topic IS NOT NULL "
         + "GROUP BY n.topic, EXTRACT(YEAR FROM n.publishedAt), EXTRACT(MONTH FROM n.publishedAt) "
         + "ORDER BY n.topic ASC, EXTRACT(YEAR FROM n.publishedAt) ASC, EXTRACT(MONTH FROM n.publishedAt) ASC")
    List<Object[]> countByTopicAndMonthGrouped();

    /**
     * Returns up to 25 recent articles (by publishedAt) for the given topic keyword,
     * published on or after {@code cutoff}, using a lightweight projection that excludes
     * {@code bodyText}. Spring Data generates a column-specific SELECT for performance.
     *
     * @param topic  substring to match against the topic column (case-insensitive)
     * @param cutoff only articles published at or after this instant are returned
     * @return up to 25 matching article projections; empty if none found
     */
    List<NewsArticleListView> findTop25ByTopicContainingIgnoreCaseAndPublishedAtAfterOrderByPublishedAtDesc(
            String topic, Instant cutoff);

    /**
     * Returns up to 25 recent articles (by publishedAt) for the given topic keyword,
     * with no date restriction, using a lightweight projection that excludes {@code bodyText}.
     *
     * @param topic substring to match against the topic column (case-insensitive)
     * @return up to 25 matching article projections; empty if none found
     */
    List<NewsArticleListView> findTop25ByTopicContainingIgnoreCaseOrderByPublishedAtDesc(String topic);

    /**
     * Returns {@code [sourceName, title, count, maxCreatedAt]} groups for
     * {@code COMPETITOR}-tier articles created on or after {@code since},
     * restricted to groups occurring more than {@code minOccurrences} times.
     * Used to flag static competitor pages being re-ingested as "changed"
     * without a meaningful content difference (see {@code WebPageHarvester}).
     *
     * @param since          lower bound on {@code createdAt} (inclusive)
     * @param minOccurrences exclusive floor on group size
     * @return list of [sourceName, title, count, lastSeenAt] tuples, most repeated first
     */
    @Query("SELECT n.sourceName, n.title, COUNT(n), MAX(n.createdAt) FROM NewsArticleEntity n "
         + "WHERE n.sourceTier = 'COMPETITOR' AND n.createdAt >= :since "
         + "GROUP BY n.sourceName, n.title HAVING COUNT(n) > :minOccurrences "
         + "ORDER BY COUNT(n) DESC")
    List<Object[]> findNoisyCompetitorGroups(Instant since, long minOccurrences);

    /**
     * Finds articles published between the given from and to instants (inclusive).
     * Used by {@link ArticleStorageAdapter} as the candidate pool for the
     * same-calendar-day normalized-title duplicate check — catches the same wire
     * story harvested twice under two different URLs (e.g. a direct publisher
     * feed and a Google-News-redirect feed for the identical headline).
     *
     * @param from start of range (inclusive)
     * @param to   end of range (inclusive)
     * @return matching entities; order is not significant for this use
     */
    List<NewsArticleEntity> findByPublishedAtBetween(Instant from, Instant to);

    /**
     * Ranks articles by Postgres full-text relevance (title + body) against
     * {@code query}, using {@code plainto_tsquery} so the raw query string is
     * safely tokenized (bind parameter — not string concatenation, no SQL
     * injection risk). This is the keyword/lexical leg of hybrid search: it
     * matches exact tokens (codes, names, IDs) that embedding similarity search
     * can miss or blur.
     *
     * @param query the natural-language or keyword query to rank against
     * @param limit maximum number of article IDs to return
     * @return article IDs ordered by descending {@code ts_rank}; empty if no
     *         row's tokens match the query
     */
    @Query(value = "SELECT article_id FROM news_articles "
            + "WHERE to_tsvector('english', coalesce(title, '') || ' ' || coalesce(body_text, '')) "
            + "@@ plainto_tsquery('english', :query) "
            + "ORDER BY ts_rank(to_tsvector('english', coalesce(title, '') || ' ' || coalesce(body_text, '')), "
            + "plainto_tsquery('english', :query)) DESC "
            + "LIMIT :limit",
            nativeQuery = true)
    List<String> searchArticleIdsByFullText(@Param("query") String query, @Param("limit") int limit);
}
