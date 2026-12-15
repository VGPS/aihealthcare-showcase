package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.DocumentChunkMatch;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DocumentChunkSearchAdapter}.
 *
 * <p>Verifies the adapter's contract: a query is forwarded to the
 * {@link VectorStore} scoped by a {@code sourceFile}/{@code type} filter
 * expression, matching {@link Document}s are mapped to
 * {@link DocumentChunkMatch} records, and edge cases (empty result, missing
 * vector store, search exception) are handled gracefully. No Spring context is
 * loaded — all dependencies are Mockito mocks.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
@ExtendWith(MockitoExtension.class)
class DocumentChunkSearchAdapterTest {

    @Mock
    private VectorStore vectorStore;

    private DocumentChunkSearchAdapter adapter;

    private static Document chunkDoc(String chunkId, String content, int chunkIndex,
                                      String sourceLabel, double score) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("chunkIndex", chunkIndex);
        metadata.put("sourceLabel", sourceLabel);
        metadata.put("type", "document_chunk");
        return Document.builder()
                .id(chunkId)
                .text(content)
                .metadata(metadata)
                .score(score)
                .build();
    }

    @BeforeEach
    void setUp() {
        ObjectProvider<VectorStore> provider = new ObjectProvider<>() {
            @Override public VectorStore getObject()      { return vectorStore; }
            @Override public VectorStore getIfAvailable() { return vectorStore; }
            @Override public VectorStore getIfUnique()    { return vectorStore; }
        };
        adapter = new DocumentChunkSearchAdapter(provider, 0.7);
    }

    // -------------------------------------------------------------------------
    // searchChunks() — happy path
    // -------------------------------------------------------------------------

    @Test
    void searchChunks_returnsMappedMatches() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(chunkDoc("c-1", "relevant chunk text", 2, "Research", 0.91)));

        List<DocumentChunkMatch> result = adapter.searchChunks("some phrase", "report.pdf", 5);

        assertThat(result).hasSize(1);
        DocumentChunkMatch match = result.get(0);
        assertThat(match.chunkId()).isEqualTo("c-1");
        assertThat(match.content()).isEqualTo("relevant chunk text");
        assertThat(match.sourceFile()).isEqualTo("report.pdf");
        assertThat(match.sourceLabel()).isEqualTo("Research");
        assertThat(match.chunkIndex()).isEqualTo(2);
        assertThat(match.score()).isEqualTo(0.91);
    }

    @Test
    void searchChunks_forwardsQueryTopKAndFilterExpressionToVectorStore() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        adapter.searchChunks("my query", "myfile.pdf", 10);

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(captor.capture());

        SearchRequest req = captor.getValue();
        assertThat(req.getQuery()).isEqualTo("my query");
        assertThat(req.getTopK()).isEqualTo(10);
        assertThat(req.hasFilterExpression()).isTrue();
        assertThat(req.getFilterExpression().toString())
                .contains("myfile.pdf")
                .contains("document_chunk");
    }

    @Test
    void searchChunks_multipleChunks_returnsAllMapped() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(
                        chunkDoc("c-1", "first chunk", 0, "Research", 0.9),
                        chunkDoc("c-2", "second chunk", 1, "Research", 0.8)));

        List<DocumentChunkMatch> result = adapter.searchChunks("query", "report.pdf", 5);

        assertThat(result).hasSize(2);
    }

    // -------------------------------------------------------------------------
    // searchChunks() — edge cases
    // -------------------------------------------------------------------------

    @Test
    void searchChunks_emptyVectorStoreResult_returnsEmptyList() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        List<DocumentChunkMatch> result = adapter.searchChunks("any query", "report.pdf", 5);

        assertThat(result).isEmpty();
    }

    @Test
    void searchChunks_vectorStoreThrows_returnsEmptyList() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenThrow(new RuntimeException("API key not configured"));

        List<DocumentChunkMatch> result = adapter.searchChunks("query", "report.pdf", 5);

        assertThat(result).isEmpty();
    }

    @Test
    void searchChunks_nullVectorStore_returnsEmptyList() {
        ObjectProvider<VectorStore> emptyProvider = new ObjectProvider<>() {
            @Override public VectorStore getObject()      { throw new IllegalStateException("not available"); }
            @Override public VectorStore getIfAvailable() { return null; }
            @Override public VectorStore getIfUnique()    { return null; }
        };
        DocumentChunkSearchAdapter noStoreAdapter = new DocumentChunkSearchAdapter(emptyProvider, 0.7);

        List<DocumentChunkMatch> result = noStoreAdapter.searchChunks("query", "report.pdf", 5);

        assertThat(result).isEmpty();
    }

    @Test
    void searchChunks_includesSimilarityThresholdInRequest() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        adapter.searchChunks("any query", "report.pdf", 5);

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(captor.capture());
        assertThat(captor.getValue().getSimilarityThreshold())
                .as("Similarity threshold must be > 0 to filter irrelevant results")
                .isGreaterThan(0.0);
    }
}
