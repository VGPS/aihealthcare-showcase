package com.wgblackmon.aihealthcare.infrastructure.ai;

import com.wgblackmon.aihealthcare.domain.model.DocumentChunkMatch;
import com.wgblackmon.aihealthcare.domain.port.outbound.DocumentVectorSearchPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Spring AI adapter implementing {@link DocumentVectorSearchPort} via a
 * {@link VectorStore}, scoped to chunks from a single previously ingested document.
 *
 * <p>Filters the similarity search to {@code sourceFile == <filename> AND
 * type == 'document_chunk'} using {@link FilterExpressionBuilder} (not raw string
 * concatenation) because {@code sourceFile} is a user-supplied filename and may
 * contain characters that would otherwise need escaping in a hand-built filter
 * expression string.
 *
 * <p>Not wired via {@code @ConditionalOnBean(VectorStore.class)} — this class uses
 * {@link ObjectProvider#getIfAvailable()} instead, resolved lazily at call time, since
 * a component-scan-time condition would evaluate before pgvector's deferred
 * autoconfiguration registers the {@link VectorStore} bean (see
 * {@link DocumentIngestionAdapter}'s class Javadoc for the same documented pitfall).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
@Slf4j
@Component
public class DocumentChunkSearchAdapter implements DocumentVectorSearchPort {

    private final VectorStore vectorStore;
    private final double      similarityThreshold;

    public DocumentChunkSearchAdapter(ObjectProvider<VectorStore> vectorStoreProvider,
                                       @Value("${aihealthcare.search.similarity-threshold:0.7}") double similarityThreshold) {
        this.vectorStore         = vectorStoreProvider.getIfAvailable();
        this.similarityThreshold = similarityThreshold;
        log.debug("DocumentChunkSearchAdapter() | vectorStore={}, similarityThreshold={}",
                  vectorStore != null ? vectorStore.getClass().getSimpleName() : "NULL (not configured)",
                  similarityThreshold);
    }

    @Override
    public List<DocumentChunkMatch> searchChunks(String query, String sourceFile, int topK) {
        log.debug("searchChunks() | query={}, sourceFile={}, topK={}", query, sourceFile, topK);

        if (vectorStore == null) {
            log.warn("searchChunks() | VectorStore not available — returning empty list");
            log.debug("searchChunks() | return=0 matches (no vector store)");
            return List.of();
        }

        FilterExpressionBuilder b = new FilterExpressionBuilder();
        Filter.Expression filter = b.and(
                b.eq("sourceFile", sourceFile),
                b.eq("type", "document_chunk")
        ).build();

        List<Document> docs;
        try {
            SearchRequest request = SearchRequest.builder()
                    .query(query)
                    .topK(topK)
                    .similarityThreshold(similarityThreshold)
                    .filterExpression(filter)
                    .build();
            docs = vectorStore.similaritySearch(request);
        } catch (Exception ex) {
            log.warn("searchChunks() | Vector search failed (vector store may be empty or API key invalid): {}",
                     ex.getMessage());
            log.debug("searchChunks() | return=0 matches (search exception)");
            return List.of();
        }

        List<DocumentChunkMatch> result = new ArrayList<>();
        for (Document doc : docs) {
            Object chunkIndexObj = doc.getMetadata().get("chunkIndex");
            Object sourceLabelObj = doc.getMetadata().get("sourceLabel");
            Double score = doc.getScore();
            result.add(new DocumentChunkMatch(
                    doc.getId(),
                    doc.getText(),
                    sourceFile,
                    sourceLabelObj != null ? sourceLabelObj.toString() : null,
                    chunkIndexObj != null ? Integer.parseInt(chunkIndexObj.toString()) : -1,
                    score != null ? score : 0.0
            ));
        }

        log.debug("searchChunks() | return={} matches", result.size());
        return result;
    }
}
