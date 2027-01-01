package com.wgblackmon.aihealthcare.domain.model;

import java.util.List;

/**
 * Result of comparing two versions of a monitored page: the lines that appear only in the
 * new version and the lines that appear only in the old one.
 *
 * <p>The line lists are capped (see {@code PageChangeDiffer}) so a page that is rewritten
 * wholesale cannot store itself in full. The counts are the totals before capping, so a reader
 * can see that more changed than is shown. Produced by {@code PageChangeDiffer}; consumed by
 * the web-page harvester when it records a {@link VendorPageChange}. Does not hold full page text.
 *
 * @param added        lines present only in the new version (capped)
 * @param removed      lines present only in the old version (capped)
 * @param addedCount   total number of added lines before capping
 * @param removedCount total number of removed lines before capping
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
public record PageDiff(List<String> added, List<String> removed, int addedCount, int removedCount) {

    public PageDiff {
        added   = added   == null ? List.of() : List.copyOf(added);
        removed = removed == null ? List.of() : List.copyOf(removed);
    }

    /** @return true when no line was added or removed (whitespace or reordering only) */
    public boolean isEmpty() {
        return addedCount == 0 && removedCount == 0;
    }
}
