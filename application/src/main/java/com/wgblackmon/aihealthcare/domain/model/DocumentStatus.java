package com.wgblackmon.aihealthcare.domain.model;

/**
 * Lifecycle state of a document uploaded through the Document Library.
 *
 * <p>Transitions in order: {@code UPLOADED → INDEXED → WIKI_COMPILED}.
 * A failed step sets the status to {@code FAILED} without advancing further.
 * {@code INDEXED} is a valid terminal state when wiki compilation fails but
 * the vector store write succeeded. {@code PII_HOLD} is also a terminal state
 * reached from {@code INDEXED}: the vector store write succeeded but
 * {@link com.wgblackmon.aihealthcare.domain.service.PiiDetector} flagged a
 * likely PII pattern in the extracted text, so wiki publishing was withheld
 * pending manual admin review.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-08-25
 * @updated 2026-12-10
 */
public enum DocumentStatus {
    /** File received and saved to disk; ingestion not yet started. */
    UPLOADED,
    /** Chunks embedded in the vector store; wiki compilation not yet run. */
    INDEXED,
    /** Wiki page created from this document; fully integrated. */
    WIKI_COMPILED,
    /** Processing failed — see the associated error message. */
    FAILED,
    /** Chunks embedded, but a likely PII pattern held wiki publishing for admin review. */
    PII_HOLD
}
