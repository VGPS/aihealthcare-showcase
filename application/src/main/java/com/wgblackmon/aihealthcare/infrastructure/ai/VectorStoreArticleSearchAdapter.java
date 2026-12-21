package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleSearchPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Spring AI adapter implementing {@link ArticleSearchPort} via hybrid search:
 * a {@link VectorStore} semantic leg combined with a Postgres full-text
 * lexical leg.
 *
 * <p>Pure embedding similarity search blurs exact lexical detail (names,
 * codes, IDs) in favor of semantic gist, and always returns the closest-K
 * candidates even when nothing in the store is a genuine match. This adapter
 * runs both legs — vector similarity (via {@link VectorStore}) and Postgres
 * {@code tsvector}/{@code ts_rank} full-text search (via
 * {@link NewsArticleRepository#searchArticleIdsByFullText}) — and merges
 * their rankings with Reciprocal Rank Fusion (RRF), so an exact keyword/ID hit
 * that embedding search ranks poorly (or misses under the similarity
 * threshold entirely) can still surface.
 *
 * <p>Each {@link Document} returned by the vector store carries the originating
 * {@code articleId} in its metadata; this adapter resolves every fused ID back
 * to a full {@link NewsArticle} domain record by querying
 * {@link NewsArticleRepository}.
 *
 * <p>If the vector store is unavailable (e.g., the
 * {@link com.wgblackmon.aihealthcare.infrastructure.scheduler.EmbeddingScheduler}
 * has not yet run, or the OpenAI API key is invalid) or the full-text query
 * fails, that leg contributes zero candidates rather than failing the whole
 * search — {@link #findSimilar} only returns empty when both legs do.
 *
 * <p>Documents/IDs that cannot be resolved back to a {@link NewsArticleEntity}
 * are silently skipped and logged at {@code WARN} level.
 *
 * @author  Bill Blackmon
 * @version 2.0
 * @since   2026-04-11
 * @updated 2026-12-20 (added the full-text lexical leg + RRF merge — hybrid search)
 */
@Slf4j
@Component
public class VectorStoreArticleSearchAdapter implements ArticleSearchPort {

    private final VectorStore            vectorStore;
    private final NewsArticleRepository  repository;
    private final double                 similarityThreshold;

    public VectorStoreArticleSearchAdapter(ObjectProvider<VectorStore> vectorStoreProvider,
                                           NewsArticleRepository repository,
                                           @Value("${aihealthcare.search.similarity-threshold:0.7}") double similarityThreshold) {
        this.vectorStore          = vectorStoreProvider.getIfAvailable();
        this.repository           = repository;
        this.similarityThreshold  = similarityThreshold;
        log.debug("VectorStoreArticleSearchAdapter() | vectorStore={}, repository={}, similarityThreshold={}",
                  vectorStore != null ? vectorStore.getClass().getSimpleName() : "NULL (not configured)",
                  repository.getClass().getSimpleName(),
                  similarityThreshold);
    }

    /** Reciprocal Rank Fusion constant — standard default (Cormack et al.), not tuned. */
    private static final int RRF_K = 60;

    @Override
    public List<NewsArticle> findSimilar(String query, int topK) {
        log.debug("findSimilar() | query={}, topK={}", query, topK);

        int candidatePoolSize = Math.max(topK * 3, 20);
        List<String> vectorRankedIds   = vectorSearchArticleIds(query, candidatePoolSize);
        List<String> fullTextRankedIds = fullTextSearchArticleIds(query, candidatePoolSize);

        if (vectorRankedIds.isEmpty() && fullTextRankedIds.isEmpty()) {
            log.debug("findSimilar() | return=0 articles (no hits from either retrieval leg)");
            return List.of();
        }

        List<String> fusedIds = reciprocalRankFusion(vectorRankedIds, fullTextRankedIds, topK);

        List<NewsArticle> result = new ArrayList<>();
        for (String articleId : fusedIds) {
            Optional<NewsArticleEntity> entity = repository.findById(articleId);
            if (entity.isEmpty()) {
                log.warn("findSimilar() | articleId={} from hybrid search not found in DB, skipping",
                         articleId);
                continue;
            }
            result.add(toDomain(entity.get()));
        }

        log.debug("findSimilar() | return={} articles", result.size());
        return result;
    }

    private List<String> vectorSearchArticleIds(String query, int limit) {
        log.debug("vectorSearchArticleIds() | query={}, limit={}", query, limit);

        if (vectorStore == null) {
            log.warn("vectorSearchArticleIds() | VectorStore not available — contributing 0 candidates");
            log.debug("vectorSearchArticleIds() | return=0 ids (no vector store)");
            return List.of();
        }

        List<Document> docs;
        try {
            SearchRequest request = SearchRequest.builder()
                    .query(query)
                    .topK(limit)
                    .similarityThreshold(similarityThreshold)
                    .build();
            docs = vectorStore.similaritySearch(request);
        } catch (Exception ex) {
            log.warn("vectorSearchArticleIds() | Vector search failed (vector store may be empty or API key invalid): {}",
                     ex.getMessage());
            log.debug("vectorSearchArticleIds() | return=0 ids (search exception)");
            return List.of();
        }

        List<String> ids = new ArrayList<>();
        for (Document doc : docs) {
            Object articleIdObj = doc.getMetadata().get("articleId");
            if (articleIdObj == null) {
                log.warn("vectorSearchArticleIds() | Document {} has no articleId metadata, skipping", doc.getId());
                continue;
            }
            ids.add(articleIdObj.toString());
        }

        log.debug("vectorSearchArticleIds() | return={} ids", ids.size());
        return ids;
    }

    private List<String> fullTextSearchArticleIds(String query, int limit) {
        log.debug("fullTextSearchArticleIds() | query={}, limit={}", query, limit);

        List<String> ids;
        try {
            ids = repository.searchArticleIdsByFullText(query, limit);
        } catch (Exception ex) {
            log.warn("fullTextSearchArticleIds() | Full-text search failed: {}", ex.getMessage());
            log.debug("fullTextSearchArticleIds() | return=0 ids (search exception)");
            return List.of();
        }

        log.debug("fullTextSearchArticleIds() | return={} ids", ids.size());
        return ids;
    }

    /**
     * Merges two independently-ranked ID lists via Reciprocal Rank Fusion:
     * each list contributes {@code 1 / (RRF_K + rank + 1)} per article ID
     * (rank is 0-based), summed across lists, then sorted descending. An ID
     * present in both lists outranks one present in only the stronger single
     * list — the point of combining a semantic and a lexical retrieval leg.
     */
    private List<String> reciprocalRankFusion(List<String> vectorRankedIds, List<String> fullTextRankedIds, int topK) {
        log.debug("reciprocalRankFusion() | vectorCount={}, fullTextCount={}, topK={}",
                  vectorRankedIds.size(), fullTextRankedIds.size(), topK);

        Map<String, Double> scores = new LinkedHashMap<>();
        addRankScores(scores, vectorRankedIds);
        addRankScores(scores, fullTextRankedIds);

        List<String> fused = scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .map(Map.Entry::getKey)
                .limit(topK)
                .collect(Collectors.toList());

        log.debug("reciprocalRankFusion() | return={} fused ids", fused.size());
        return fused;
    }

    private void addRankScores(Map<String, Double> scores, List<String> rankedIds) {
        for (int rank = 0; rank < rankedIds.size(); rank++) {
            scores.merge(rankedIds.get(rank), 1.0 / (RRF_K + rank + 1), Double::sum);
        }
    }

    private NewsArticle toDomain(NewsArticleEntity entity) {
        log.debug("toDomain() | articleId={}", entity.getArticleId());

        URI url;
        try {
            url = entity.getUrl() != null && !entity.getUrl().isBlank()
                    ? URI.create(entity.getUrl())
                    : URI.create("");
        } catch (IllegalArgumentException ex) {
            log.warn("toDomain() | invalid URI for articleId={}, using empty URI",
                     entity.getArticleId());
            url = URI.create("");
        }

        NewsArticle result = new NewsArticle(
                entity.getArticleId(),
                entity.getTitle(),
                url,
                entity.getBodyText(),
                entity.getTopic(),
                entity.getAuthor(),
                entity.getTopicId(),
                entity.getSourceName(),
                entity.getSourceTier(),
                entity.getSourceWeight(),
                entity.getPublishedAt()
        );

        log.debug("toDomain() | return={}", result.articleId());
        return result;
    }
}
