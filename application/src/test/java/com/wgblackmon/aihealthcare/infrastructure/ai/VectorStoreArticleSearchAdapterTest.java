package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.CompanyRelationship;
import com.wgblackmon.aihealthcare.domain.model.CompanyRelationshipType;
import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.CompanyRelationshipPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleEntity;
import com.wgblackmon.aihealthcare.infrastructure.persistence.NewsArticleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link VectorStoreArticleSearchAdapter}.
 *
 * <p>Verifies the adapter's hybrid-search contract: a query is forwarded to
 * the {@link VectorStore} (semantic leg),
 * {@link NewsArticleRepository#searchArticleIdsByFullText} (lexical leg), and
 * the {@link CompanyRelationshipPort} (graph leg); all three legs' rankings
 * are merged via Reciprocal Rank Fusion, resolved to full {@link NewsArticle}
 * domain records, and edge cases (any leg empty or throwing, missing
 * metadata, DB lookup miss, an ID present in more than one leg) are handled
 * gracefully.  No Spring context is loaded — all dependencies are Mockito
 * mocks.
 *
 * @author  Bill Blackmon
 * @version 2.1
 * @since   2026-04-13
 * @updated 2026-12-20
 */
@ExtendWith(MockitoExtension.class)
class VectorStoreArticleSearchAdapterTest {

    @Mock
    private VectorStore vectorStore;

    @Mock
    private NewsArticleRepository repository;

    @Mock
    private HealthcareAiCompanyPort companyPort;

    @Mock
    private CompanyRelationshipPort relationshipPort;

    private VectorStoreArticleSearchAdapter adapter;

    // --- helpers ---

    private static Document docWithArticleId(String articleId) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("articleId", articleId);
        metadata.put("topic", "AI diagnostics");
        metadata.put("url", "https://example.com/" + articleId);
        return new Document(articleId, "Some article content.", metadata);
    }

    private static NewsArticleEntity entityFor(String articleId) {
        NewsArticleEntity e = new NewsArticleEntity();
        e.setArticleId(articleId);
        e.setTitle("Test Article " + articleId);
        e.setUrl("https://example.com/" + articleId);
        e.setBodyText("Body text.");
        e.setTopic("AI diagnostics");
        e.setSourceWeight(0.5);
        return e;
    }

    private static HealthcareAiCompany companyNamed(String name) {
        return new HealthcareAiCompany(
                "company-" + name, name, name.toLowerCase(), null, null, null, null,
                null, null, null, null, null, null, List.of(), true, List.of(),
                Instant.now(), Instant.now(), null, null);
    }

    private static CompanyRelationship relationshipWithEvidence(String sourceCompany,
                                                                String targetCompany,
                                                                String evidenceArticleId,
                                                                double confidence) {
        return new CompanyRelationship(
                "rel-" + evidenceArticleId, sourceCompany, targetCompany,
                CompanyRelationshipType.PARTNERSHIP, evidenceArticleId,
                "A test relationship.", confidence, Instant.now());
    }

    @BeforeEach
    void setUp() {
        ObjectProvider<VectorStore> provider = new ObjectProvider<>() {
            @Override public VectorStore getObject()          { return vectorStore; }
            @Override public VectorStore getIfAvailable()     { return vectorStore; }
            @Override public VectorStore getIfUnique()        { return vectorStore; }
        };
        adapter = new VectorStoreArticleSearchAdapter(provider, repository, companyPort, relationshipPort, 0.7);
    }

    // -------------------------------------------------------------------------
    // findSimilar() — happy path
    // -------------------------------------------------------------------------

    @Test
    void findSimilar_returnsMappedDomainArticles() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithArticleId("a-001")));
        when(repository.findById("a-001"))
                .thenReturn(Optional.of(entityFor("a-001")));

        List<NewsArticle> result = adapter.findSimilar("AI diagnosis tools", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).articleId()).isEqualTo("a-001");
    }

    @Test
    void findSimilar_forwardsQueryAndWidenedCandidatePoolToVectorStore() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        adapter.findSimilar("robot surgery", 10);

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(captor.capture());

        SearchRequest req = captor.getValue();
        assertThat(req.getQuery()).isEqualTo("robot surgery");
        // Hybrid search pulls a wider candidate pool per leg (topK * 3) before
        // RRF-merging and truncating to the caller's requested topK.
        assertThat(req.getTopK()).isEqualTo(30);
    }

    @Test
    void findSimilar_forwardsQueryAndLimitToFullTextSearch() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        when(repository.searchArticleIdsByFullText(anyString(), anyInt())).thenReturn(List.of());

        adapter.findSimilar("XJ-4471-B", 5);

        verify(repository).searchArticleIdsByFullText("XJ-4471-B", 20);
    }

    @Test
    void findSimilar_multipleDocuments_returnsAllResolved() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithArticleId("a-001"), docWithArticleId("a-002")));
        when(repository.findById("a-001")).thenReturn(Optional.of(entityFor("a-001")));
        when(repository.findById("a-002")).thenReturn(Optional.of(entityFor("a-002")));

        List<NewsArticle> result = adapter.findSimilar("clinical AI", 5);

        assertThat(result).hasSize(2);
    }

    // -------------------------------------------------------------------------
    // findSimilar() — edge cases
    // -------------------------------------------------------------------------

    @Test
    void findSimilar_emptyVectorStoreResult_returnsEmptyList() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        List<NewsArticle> result = adapter.findSimilar("any query", 5);

        assertThat(result).isEmpty();
    }

    @Test
    void findSimilar_documentMissingArticleIdMetadata_isSkipped() {
        Document docWithoutId = new Document("orphan-doc", "content", Map.of());
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithoutId));

        List<NewsArticle> result = adapter.findSimilar("query", 5);

        assertThat(result).isEmpty();
    }

    @Test
    void findSimilar_articleIdNotInDatabase_isSkipped() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithArticleId("a-ghost")));
        when(repository.findById("a-ghost")).thenReturn(Optional.empty());

        List<NewsArticle> result = adapter.findSimilar("query", 5);

        assertThat(result).isEmpty();
    }

    @Test
    void findSimilar_vectorStoreThrows_returnsEmptyList() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenThrow(new RuntimeException("API key not configured"));

        List<NewsArticle> result = adapter.findSimilar("query", 5);

        assertThat(result).isEmpty();
    }

    // -------------------------------------------------------------------------
    // findSimilar() — domain record mapping
    // -------------------------------------------------------------------------

    @Test
    void findSimilar_domainArticleCarriesCorrectTitle() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithArticleId("a-001")));
        when(repository.findById("a-001")).thenReturn(Optional.of(entityFor("a-001")));

        List<NewsArticle> result = adapter.findSimilar("query", 5);

        assertThat(result.get(0).title()).isEqualTo("Test Article a-001");
    }

    @Test
    void findSimilar_includesSimilarityThresholdInRequest() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        adapter.findSimilar("any query", 5);

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(captor.capture());
        assertThat(captor.getValue().getSimilarityThreshold())
                .as("Similarity threshold must be > 0 to filter irrelevant results")
                .isGreaterThan(0.0);
    }

    // -------------------------------------------------------------------------
    // findSimilar() — hybrid search: full-text leg + RRF merge
    // -------------------------------------------------------------------------

    @Test
    void findSimilar_fullTextOnlyMatch_vectorEmpty_stillReturnsArticle() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        when(repository.searchArticleIdsByFullText(anyString(), anyInt()))
                .thenReturn(List.of("a-exact-id"));
        when(repository.findById("a-exact-id")).thenReturn(Optional.of(entityFor("a-exact-id")));

        List<NewsArticle> result = adapter.findSimilar("XJ-4471-B", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).articleId()).isEqualTo("a-exact-id");
    }

    @Test
    void findSimilar_fullTextSearchThrows_vectorResultsStillReturned() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithArticleId("a-001")));
        when(repository.findById("a-001")).thenReturn(Optional.of(entityFor("a-001")));
        when(repository.searchArticleIdsByFullText(anyString(), anyInt()))
                .thenThrow(new RuntimeException("DB unavailable"));

        List<NewsArticle> result = adapter.findSimilar("query", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).articleId()).isEqualTo("a-001");
    }

    @Test
    void findSimilar_idInBothLegs_appearsOnceNotDuplicated() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithArticleId("a-001")));
        when(repository.searchArticleIdsByFullText(anyString(), anyInt()))
                .thenReturn(List.of("a-001"));
        when(repository.findById("a-001")).thenReturn(Optional.of(entityFor("a-001")));

        List<NewsArticle> result = adapter.findSimilar("query", 5);

        assertThat(result).hasSize(1);
    }

    @Test
    void findSimilar_bothLegsEmpty_returnsEmptyList() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        when(repository.searchArticleIdsByFullText(anyString(), anyInt())).thenReturn(List.of());

        List<NewsArticle> result = adapter.findSimilar("nothing matches", 5);

        assertThat(result).isEmpty();
    }

    @Test
    void findSimilar_resultTruncatedToRequestedTopK() {
        // RRF truncates to topK before resolving IDs against the DB, so a-003
        // (lowest-ranked of the three) is never looked up — only a-001/a-002
        // need a findById stub.
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                docWithArticleId("a-001"), docWithArticleId("a-002"), docWithArticleId("a-003")));
        when(repository.findById("a-001")).thenReturn(Optional.of(entityFor("a-001")));
        when(repository.findById("a-002")).thenReturn(Optional.of(entityFor("a-002")));

        List<NewsArticle> result = adapter.findSimilar("query", 2);

        assertThat(result).hasSize(2);
    }

    // -------------------------------------------------------------------------
    // findSimilar() — hybrid search: company-relationship graph leg
    // -------------------------------------------------------------------------

    @Test
    void findSimilar_graphOnlyMatch_vectorAndFullTextEmpty_stillReturnsRelatedArticle() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        when(repository.searchArticleIdsByFullText(anyString(), anyInt())).thenReturn(List.of());
        when(companyPort.findAll()).thenReturn(List.of(companyNamed("Cohere Health")));
        when(relationshipPort.findByCompany("Cohere Health")).thenReturn(List.of(
                relationshipWithEvidence("Cohere Health", "UnitedHealth", "a-related", 0.9)));
        when(repository.findById("a-related")).thenReturn(Optional.of(entityFor("a-related")));

        List<NewsArticle> result = adapter.findSimilar("Cohere Health prior authorization denials", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).articleId()).isEqualTo("a-related");
    }

    @Test
    void findSimilar_noCompanyMentioned_graphLegContributesNothing() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        when(repository.searchArticleIdsByFullText(anyString(), anyInt())).thenReturn(List.of());
        when(companyPort.findAll()).thenReturn(List.of(companyNamed("Cohere Health")));

        List<NewsArticle> result = adapter.findSimilar("a query naming no directory company", 5);

        assertThat(result).isEmpty();
    }

    @Test
    void findSimilar_evidenceArticleIdIsUrlNotId_resolvedViaFindByUrl() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        when(repository.searchArticleIdsByFullText(anyString(), anyInt())).thenReturn(List.of());
        when(companyPort.findAll()).thenReturn(List.of(companyNamed("Cohere Health")));
        when(relationshipPort.findByCompany("Cohere Health")).thenReturn(List.of(
                relationshipWithEvidence("Cohere Health", "UnitedHealth",
                        "https://example.com/a-001", 0.9)));
        when(repository.findById("https://example.com/a-001")).thenReturn(Optional.empty());
        when(repository.findByUrl("https://example.com/a-001"))
                .thenReturn(Optional.of(entityFor("a-001")));
        // Resolution inside resolveEvidenceArticleId() and the final DB lookup in
        // findSimilar() are two separate repository.findById() calls — both need stubbing.
        when(repository.findById("a-001")).thenReturn(Optional.of(entityFor("a-001")));

        List<NewsArticle> result = adapter.findSimilar("Cohere Health", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).articleId()).isEqualTo("a-001");
    }

    @Test
    void findSimilar_graphSearchThrows_otherLegResultsStillReturned() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(docWithArticleId("a-001")));
        when(repository.findById("a-001")).thenReturn(Optional.of(entityFor("a-001")));
        when(repository.searchArticleIdsByFullText(anyString(), anyInt())).thenReturn(List.of());
        when(companyPort.findAll()).thenThrow(new RuntimeException("company directory unavailable"));

        List<NewsArticle> result = adapter.findSimilar("query", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).articleId()).isEqualTo("a-001");
    }

    @Test
    void findSimilar_companyMentionedButNoRelationships_graphLegContributesNothing() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        when(repository.searchArticleIdsByFullText(anyString(), anyInt())).thenReturn(List.of());
        when(companyPort.findAll()).thenReturn(List.of(companyNamed("Cohere Health")));
        when(relationshipPort.findByCompany("Cohere Health")).thenReturn(List.of());

        List<NewsArticle> result = adapter.findSimilar("Cohere Health news", 5);

        assertThat(result).isEmpty();
    }
}
