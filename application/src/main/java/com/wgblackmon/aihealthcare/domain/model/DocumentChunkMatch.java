package com.wgblackmon.aihealthcare.domain.model;

/**
 * Immutable domain record representing a single chunk returned by a vector-store
 * similarity search scoped to a previously ingested document.
 *
 * <p>Used by the Document Library "verify ingestion" feature to let an admin confirm
 * that an uploaded document's content is actually retrievable from the vector store,
 * by running a semantic search filtered to that document's {@code sourceFile}.
 *
 * @param chunkId     The chunk's vector-store document ID (UUID string).
 * @param content     The chunk text that was embedded.
 * @param sourceFile  Filename (not full path) of the document this chunk came from.
 * @param sourceLabel Human-readable label for the ingestion batch.
 * @param chunkIndex  Zero-based index of this chunk within its source file.
 * @param score       Similarity score reported by the vector store (0.0-1.0).
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
public record DocumentChunkMatch(
        String chunkId,
        String content,
        String sourceFile,
        String sourceLabel,
        int    chunkIndex,
        double score
) {}
