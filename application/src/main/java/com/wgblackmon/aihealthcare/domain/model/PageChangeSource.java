package com.wgblackmon.aihealthcare.domain.model;

/**
 * Where a {@link VendorPageChange} was observed (VC-1).
 *
 * <p>{@link #LIVE} means our own monitor fetched the page and saw the change, so the detection
 * time is when we saw it. {@link #ARCHIVE} means the change was derived by comparing two
 * Internet Archive snapshots taken at different times, so the recorded time is the later
 * snapshot's date and the edit happened sometime between the two snapshots.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
public enum PageChangeSource {
    LIVE,
    ARCHIVE
}
