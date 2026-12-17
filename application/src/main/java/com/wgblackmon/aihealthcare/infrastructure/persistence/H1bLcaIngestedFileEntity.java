package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA entity representing a row in the {@code h1b_lca_ingested_files} table —
 * the change-detection ledger backing {@code H1bLcaPort#hasAlreadyIngested}.
 *
 * <p>One row per DOL source file version (e.g. {@code "FY2026_Q2"}); the
 * stored SHA-256 content hash lets the harvester skip re-downloading and
 * re-parsing a 150–240MB quarterly file that hasn't changed since the last
 * successful ingest.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Entity
@Table(name = "h1b_lca_ingested_files")
public class H1bLcaIngestedFileEntity {

    @Id
    @Column(name = "source_file_version", length = 30)
    private String sourceFileVersion;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    public H1bLcaIngestedFileEntity() {}

    public String getSourceFileVersion()              { return sourceFileVersion; }
    public void   setSourceFileVersion(String v)      { this.sourceFileVersion = v; }

    public String getContentHash()                    { return contentHash; }
    public void   setContentHash(String v)            { this.contentHash = v; }

    public Instant getIngestedAt()                    { return ingestedAt; }
    public void    setIngestedAt(Instant v)           { this.ingestedAt = v; }
}
