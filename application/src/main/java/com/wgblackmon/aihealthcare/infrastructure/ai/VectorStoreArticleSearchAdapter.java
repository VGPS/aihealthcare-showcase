package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.CompanyRelationship;
import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleSearchPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.CompanyRelationshipPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Spring AI adapter implementing {@link ArticleSearchPort} via hybrid search:
 * a {@link VectorStore} semantic leg, a Postgres full-text lexical leg, and a
 * {@link CompanyRelationship} graph leg, merged with Reciprocal Rank Fusion.
 *
 * <p>Pure embedding similarity search blurs exact lexical detail (names,
 * codes, IDs) in favor of semantic gist, and always returns the closest-K
 * candidates even when nothing in the store is a genuine match. Lexical
 * search fixes the exact-match gap but still only finds articles that
 * literally mention the query's terms — it has no notion that an article
 * about a company *related to* the one named in the query might be relevant
 * even without sharing any words with the query. The graph leg closes that
 * third gap: when the query names a company in the directory, its 1-hop
 * neighbors in the {@link CompanyRelationship} graph (partners, acquirers,
 * vendors, competitors — see {@link CompanyRelationshipPort#findByCompany})
 * contribute their evidence articles as additional candidates, ranked by
 * relationship confidence.
 *
 * <p>All three legs — vector similarity (via {@link VectorStore}), Postgres
 * {@code tsvector}/{@code ts_rank} full-text search (via
 * {@link NewsArticleRepository#searchArticleIdsByFullText}), and the
 * relationship-graph leg (via {@link CompanyRelationshipPort#findByCompany})
 * — are merged with Reciprocal Rank Fusion (RRF), so a result strong in any
 * one retrieval mechanism — or, best case, more than one — surfaces.
 *
 * <p>Each {@link Document} returned by the vector store carries the originating
 * {@code articleId} in its metadata; this adapter resolves every fused ID back
 * to a full {@link NewsArticle} domain record by querying
 * {@link NewsArticleRepository}.
 *
 * <p>If the vector store is unavailable (e.g., the
 * {@link com.wgblackmon.aihealthcare.infrastructure.scheduler.EmbeddingScheduler}
 * has not yet run, or the OpenAI API key is invalid), the full-text query
 * fails, or no company from the directory is mentioned in the query, that leg
 * simply contributes zero candidates rather than failing the whole search —
 * {@link #findSimilar} only returns empty when every leg does.
 *
 * <p>Documents/IDs that cannot be resolved back to a {@link NewsArticleEntity}
 * are silently skipped and logged at {@code WARN} level.
 *
 * @author  Bill Blackmon
 * @version 2.1
 * @since   2026-04-11
 * @updated 2026-12-20 (added the company-relationship graph leg as a third RRF input)
 */
@Slf4j
@Component
public class VectorStoreArticleSearchAdapter implements ArticleSearchPort {

    private final VectorStore               vectorStore;
    private final NewsArticleRepository     repository;
    private final HealthcareAiCompanyPort   companyPort;
    private final CompanyRelationshipPort   relationshipPort;
    private final double                    similarityThreshold;

    public VectorStoreArticleSearchAdapter(ObjectProvider<VectorStore> vectorStoreProvider,
                                           NewsArticleRepository repository,
                                           HealthcareAiCompanyPort companyPort,
                                           CompanyRelationshipPort relationshipPort,
                                           @Value("${aihealthcare.search.similarity-threshold:0.7}") double similarityThreshold) {
        this.vectorStore          = vectorStoreProvider.getIfAvailable();
        this.repository           = repository;
        this.companyPort          = companyPort;
        this.relationshipPort     = relationshipPort;
        this.similarityThreshold  = similarityThreshold;
        log.debug("VectorStoreArticleSearchAdapter() | vectorStore={}, repository={}, companyPort={}, relationshipPort={}, similarityThreshold={}",
                  vectorStore != null ? vectorStore.getClass().getSimpleName() : "NULL (not configured)",
                  repository.getClass().getSimpleName(),
                  companyPort.getClass().getSimpleName(),
                  relationshipPort.getClass().getSimpleName(),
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
        List<String> graphRankedIds    = graphSearchArticleIds(query, candidatePoolSize);

        if (vectorRankedIds.isEmpty() && fullTextRankedIds.isEmpty() && graphRankedIds.isEmpty()) {
            log.debug("findSimilar() | return=0 articles (no hits from any retrieval leg)");
            return List.of();
        }

        List<String> fusedIds = reciprocalRankFusion(
                List.of(vectorRankedIds, fullTextRankedIds, graphRankedIds), topK);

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
     * Resolves any company names mentioned in {@code query} against the
     * company directory, then returns up to {@code limit} evidence article
     * IDs from their 1-hop neighbors in the {@link CompanyRelationship}
     * graph, ranked by relationship confidence descending. An article never
     * has to mention the query's terms at all to surface here — it only has
     * to be evidence for a relationship involving a company the query names.
     * Contributes zero candidates (not an error) when the query names no
     * directory company, or a company has no recorded relationships.
     */
    private List<String> graphSearchArticleIds(String query, int limit) {
        log.debug("graphSearchArticleIds() | query={}, limit={}", query, limit);

        List<String> mentionedCompanies;
        List<CompanyRelationship> neighbors;
        try {
            String haystack = query.toLowerCase(Locale.ROOT);
            mentionedCompanies = new ArrayList<>();
            for (HealthcareAiCompany company : companyPort.findAll()) {
                String name = company.name();
                if (name != null && !name.isBlank() && haystack.contains(name.toLowerCase(Locale.ROOT))) {
                    mentionedCompanies.add(name);
                }
            }

            if (mentionedCompanies.isEmpty()) {
                log.debug("graphSearchArticleIds() | return=0 ids (no directory company mentioned in query)");
                return List.of();
            }

            neighbors = new ArrayList<>();
            for (String company : mentionedCompanies) {
                neighbors.addAll(relationshipPort.findByCompany(company));
            }
        } catch (Exception ex) {
            log.warn("graphSearchArticleIds() | Graph search failed: {}", ex.getMessage());
            log.debug("graphSearchArticleIds() | return=0 ids (search exception)");
            return List.of();
        }
        neighbors.sort(Comparator.comparingDouble(CompanyRelationship::confidence).reversed());

        List<String> ids = new ArrayList<>();
        Set<String> seenArticleIds = new HashSet<>();
        for (CompanyRelationship relationship : neighbors) {
            if (ids.size() >= limit) {
                break;
            }
            String articleId = resolveEvidenceArticleId(relationship.evidenceArticleId());
            if (articleId == null || !seenArticleIds.add(articleId)) {
                continue;
            }
            ids.add(articleId);
        }

        log.debug("graphSearchArticleIds() | return={} ids (from {} mentioned companies, {} relationships)",
                  ids.size(), mentionedCompanies.size(), neighbors.size());
        return ids;
    }

    /**
     * {@code CompanyRelationship.evidenceArticleId()} is the article's URL
     * when one exists, falling back to the article ID only when it doesn't
     * (see {@code RelationshipClassificationAdapter}) — so for RSS-harvested
     * articles, whose {@code articleId} is itself usually the URL, a direct
     * ID lookup typically resolves on the first try; the URL lookup is the
     * fallback for the rarer case where the two genuinely differ.
     */
    private String resolveEvidenceArticleId(String evidenceArticleId) {
        if (evidenceArticleId == null || evidenceArticleId.isBlank()) {
            return null;
        }
        if (repository.findById(evidenceArticleId).isPresent()) {
            return evidenceArticleId;
        }
        return repository.findByUrl(evidenceArticleId)
                .map(NewsArticleEntity::getArticleId)
                .orElse(null);
    }

    /**
     * Merges any number of independently-ranked ID lists via Reciprocal Rank
     * Fusion: each list contributes {@code 1 / (RRF_K + rank + 1)} per
     * article ID (rank is 0-based), summed across lists, then sorted
     * descending. An ID present in more than one list outranks one present in
     * only the strongest single list — the point of combining multiple
     * retrieval mechanisms (semantic, lexical, graph) instead of trusting any
     * one of them alone.
     */
    private List<String> reciprocalRankFusion(List<List<String>> rankedLists, int topK) {
        log.debug("reciprocalRankFusion() | legCount={}, legSizes={}, topK={}",
                  rankedLists.size(), rankedLists.stream().map(List::size).collect(Collectors.toList()), topK);

        Map<String, Double> scores = new LinkedHashMap<>();
        for (List<String> rankedIds : rankedLists) {
            addRankScores(scores, rankedIds);
        }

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
