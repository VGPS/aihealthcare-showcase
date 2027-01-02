package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA entity representing a row in the {@code vendor_page_changes} table (VC-1).
 *
 * <p>The added and removed lines are stored newline-joined in TEXT columns; each stored line is
 * already a single line (the differ splits on line breaks), so the join is lossless. Rows are
 * only ever inserted.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@Entity
@Table(name = "vendor_page_changes",
       indexes = @Index(name = "idx_vendor_page_changes_detected", columnList = "detected_at"))
public class VendorPageChangeEntity {

    @Id
    @Column(name = "change_id", length = 36)
    private String changeId;

    @Column(name = "page_url", nullable = false, length = 2048)
    private String pageUrl;

    @Column(name = "vendor_name", length = 200)
    private String vendorName;

    @Column(name = "page_title", length = 500)
    private String pageTitle;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "added_lines", columnDefinition = "TEXT")
    private String addedLines;

    @Column(name = "removed_lines", columnDefinition = "TEXT")
    private String removedLines;

    @Column(name = "added_count", nullable = false)
    private int addedCount;

    @Column(name = "removed_count", nullable = false)
    private int removedCount;

    @Column(name = "previous_hash", length = 64)
    private String previousHash;

    @Column(name = "new_hash", length = 64)
    private String newHash;

    /** LIVE or ARCHIVE. Nullable with no DB default (rows written before the backfill are LIVE). */
    @Column(name = "source", length = 20)
    private String source;

    /** Link to the later archived snapshot for ARCHIVE changes; null for LIVE. */
    @Column(name = "archive_url", length = 2048)
    private String archiveUrl;

    /** When the earlier version was captured or last seen; null if not recorded (older rows). */
    @Column(name = "previous_seen_at")
    private java.time.Instant previousSeenAt;

    public VendorPageChangeEntity() {}

    public java.time.Instant getPreviousSeenAt()       { return previousSeenAt; }
    public void setPreviousSeenAt(java.time.Instant v) { this.previousSeenAt = v; }


    public String getSource()                   { return source; }
    public void   setSource(String v)           { this.source = v; }

    public String getArchiveUrl()               { return archiveUrl; }
    public void   setArchiveUrl(String v)       { this.archiveUrl = v; }

    public String getChangeId()                 { return changeId; }
    public void   setChangeId(String v)         { this.changeId = v; }

    public String getPageUrl()                  { return pageUrl; }
    public void   setPageUrl(String v)          { this.pageUrl = v; }

    public String getVendorName()               { return vendorName; }
    public void   setVendorName(String v)       { this.vendorName = v; }

    public String getPageTitle()                { return pageTitle; }
    public void   setPageTitle(String v)        { this.pageTitle = v; }

    public Instant getDetectedAt()              { return detectedAt; }
    public void    setDetectedAt(Instant v)     { this.detectedAt = v; }

    public String getAddedLines()               { return addedLines; }
    public void   setAddedLines(String v)       { this.addedLines = v; }

    public String getRemovedLines()             { return removedLines; }
    public void   setRemovedLines(String v)     { this.removedLines = v; }

    public int  getAddedCount()                 { return addedCount; }
    public void setAddedCount(int v)            { this.addedCount = v; }

    public int  getRemovedCount()               { return removedCount; }
    public void setRemovedCount(int v)          { this.removedCount = v; }

    public String getPreviousHash()             { return previousHash; }
    public void   setPreviousHash(String v)     { this.previousHash = v; }

    public String getNewHash()                  { return newHash; }
    public void   setNewHash(String v)          { this.newHash = v; }
}
