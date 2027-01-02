package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.VendorPageChange;

import java.util.List;

/**
 * Outbound port for the append-only history of changes detected on monitored vendor pages (VC-1).
 *
 * <p>Records are only ever added. There is deliberately no update or delete operation, because
 * the dated history is the record.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
public interface VendorPageChangePort {

    /**
     * Appends one detected change.
     *
     * @param change the change to store
     */
    void save(VendorPageChange change);

    /**
     * Returns the most recent changes, newest first.
     *
     * @param limit maximum number of records to return
     * @return changes ordered by detection time descending (never null)
     */
    List<VendorPageChange> findRecent(int limit);

    /**
     * Tells whether a change derived from the given archived snapshot is already stored, so an
     * archive backfill can be re-run without duplicating rows.
     *
     * @param archiveUrl the archived snapshot link stored on the change
     * @return true if a change with that archive URL exists
     */
    boolean existsByArchiveUrl(String archiveUrl);

    /**
     * Returns when the most recent stored change for a page was detected, used as the
     * "earlier version" date of the next live change.
     *
     * @param pageUrl the monitored page URL
     * @return the latest detection time, or empty if the page has no stored change
     */
    java.util.Optional<java.time.Instant> findLatestDetectedAt(String pageUrl);
}
