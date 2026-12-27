package com.wgblackmon.aihealthcare.domain.model;

/**
 * Verdict of a wiki page's groundedness check against its cited source excerpts.
 *
 * <p>Produced by the faithfulness pass that runs after wiki compilation to catch
 * hallucination and over-expansion before a page is persisted. Since 2026-12-27 only
 * {@code GROUNDED} pages are persisted by the compile step; {@code UNSUPPORTED},
 * {@code MINOR_EXPANSION} and {@code UNCHECKED} (the check failed) are all skipped.
 * {@code MINOR_EXPANSION} and {@code UNCHECKED} remain stored values on legacy pages.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-15
 * @updated 2026-12-27
 */
public enum FaithfulnessVerdict {
    GROUNDED,
    MINOR_EXPANSION,
    UNSUPPORTED,
    UNCHECKED
}
