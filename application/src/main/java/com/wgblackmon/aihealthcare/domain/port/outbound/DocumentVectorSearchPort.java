package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.DocumentChunkMatch;

import java.util.List;

/**
 * Outbound port — query the vector store for chunks belonging to a specific
 * previously ingested document.
 *
 * <p>Separate from {@link DocumentVectorPort}, which only writes chunks to the
 * vector store. This port exists solely to let the Document Library "verify
 * ingestion" feature prove that an uploaded document's content is actually
 * retrievable, by running a semantic search scoped to that document's
 * {@code sourceFile}.
 *
 * <p>Implementations live in {@code infrastructure/ai} and delegate to Spring AI's
 * {@link org.springframework.ai.vectorstore.VectorStore}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
public interface DocumentVectorSearchPort {

    /**
     * Search the vector store for chunks matching the given query, restricted to
     * the given source file.
     *
     * @param query      Natural-language search text.
     * @param sourceFile Filename (not full path) to scope the search to; must match
     *                   the {@code sourceFile} metadata value chunks were stored with.
     * @param topK       Maximum number of matches to return.
     * @return Matching chunks ordered by similarity score, descending. Empty if the
     *         vector store is unavailable, the search fails, or nothing matches.
     */
    List<DocumentChunkMatch> searchChunks(String query, String sourceFile, int topK);
}
