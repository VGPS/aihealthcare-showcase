package com.wgblackmon.aihealthcare.domain.model;

/**
 * Verdict of a wiki page's groundedness check against its cited source excerpts.
 *
 * <p>Produced by the faithfulness pass that runs after wiki compilation to catch
 * hallucination and over-expansion before a page is persisted. {@code UNSUPPORTED}
 * pages are not persisted; {@code MINOR_EXPANSION} pages persist with a warning;
 * {@code GROUNDED} pages persist cleanly; {@code UNCHECKED} is the default for
 * pages that predate this check or whose check failed (fail-open, not a block).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-15
 */
public enum FaithfulnessVerdict {
    GROUNDED,
    MINOR_EXPANSION,
    UNSUPPORTED,
    UNCHECKED
}
