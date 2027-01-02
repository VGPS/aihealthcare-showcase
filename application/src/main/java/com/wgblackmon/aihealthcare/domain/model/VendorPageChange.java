package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * One dated change detected on a monitored vendor web page (VC-1).
 *
 * <p>Records which lines were added and removed, not the whole page. Each record carries the
 * page URL, the time the change was seen, and the SHA-256 of the page text before and after, so
 * a reader can tie the change to a specific version. The added and removed lines are capped
 * (see {@link PageDiff}); the counts are the totals before capping. The history is append-only
 * and is never expired, because the dated record is the product.
 *
 * <p>{@code source} says how the change was observed. A {@link PageChangeSource#LIVE} change was
 * seen by our monitor at {@code detectedAt}. An {@link PageChangeSource#ARCHIVE} change was derived
 * from two Internet Archive snapshots: {@code detectedAt} is the later snapshot's date (an upper
 * bound on when the edit happened) and {@code archiveUrl} links to that snapshot.
 *
 * <p>A vendor's own wording is kept only as the changed lines, each capped in length. This type
 * does not hold a full copy of any page.
 *
 * @param changeId     unique id (UUID string, 36 characters)
 * @param pageUrl      the monitored page URL
 * @param vendorName   configured source name, for example "OpenAI Healthcare"
 * @param pageTitle    the page's HTML title at detection time
 * @param detectedAt   when the change was seen (LIVE) or the later snapshot's date (ARCHIVE)
 * @param addedLines   lines present only in the new version (capped)
 * @param removedLines lines present only in the old version (capped)
 * @param addedCount   total added lines before capping
 * @param removedCount total removed lines before capping
 * @param previousHash SHA-256 of the page text before the change
 * @param newHash      SHA-256 of the page text after the change
 * @param source       LIVE or ARCHIVE (null is treated as LIVE)
 * @param archiveUrl   link to the later archived snapshot; null for LIVE changes
 * @param previousSeenAt when the earlier version (the removed lines) was captured or last seen; null if not recorded
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2027-01-01
 * @updated 2027-01-01
 */
public record VendorPageChange(
        String changeId,
        String pageUrl,
        String vendorName,
        String pageTitle,
        Instant detectedAt,
        List<String> addedLines,
        List<String> removedLines,
        int addedCount,
        int removedCount,
        String previousHash,
        String newHash,
        PageChangeSource source,
        String archiveUrl,
        Instant previousSeenAt) {

    public VendorPageChange {
        if (changeId == null || changeId.isBlank()) {
            throw new IllegalArgumentException("changeId must not be blank");
        }
        if (pageUrl == null || pageUrl.isBlank()) {
            throw new IllegalArgumentException("pageUrl must not be blank");
        }
        if (detectedAt == null) {
            throw new IllegalArgumentException("detectedAt must not be null");
        }
        addedLines   = addedLines   == null ? List.of() : List.copyOf(addedLines);
        removedLines = removedLines == null ? List.of() : List.copyOf(removedLines);
        source       = source == null ? PageChangeSource.LIVE : source;
    }

    /** A change without a recorded earlier-version date. */
    public VendorPageChange(String changeId, String pageUrl, String vendorName, String pageTitle,
                            Instant detectedAt, List<String> addedLines, List<String> removedLines,
                            int addedCount, int removedCount, String previousHash, String newHash,
                            PageChangeSource source, String archiveUrl) {
        this(changeId, pageUrl, vendorName, pageTitle, detectedAt, addedLines, removedLines,
             addedCount, removedCount, previousHash, newHash, source, archiveUrl, null);
    }

    /** A change seen live by our own monitor (no archive link). */
    public VendorPageChange(String changeId, String pageUrl, String vendorName, String pageTitle,
                            Instant detectedAt, List<String> addedLines, List<String> removedLines,
                            int addedCount, int removedCount, String previousHash, String newHash) {
        this(changeId, pageUrl, vendorName, pageTitle, detectedAt, addedLines, removedLines,
             addedCount, removedCount, previousHash, newHash, PageChangeSource.LIVE, null, null);
    }

    /** @return true when this change was derived from Internet Archive snapshots */
    public boolean isArchive() {
        return source == PageChangeSource.ARCHIVE;
    }
}
