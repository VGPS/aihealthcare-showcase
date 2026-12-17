package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA entity representing a row in the {@code h1b_lca_filing_summary} table.
 *
 * <p>One row is an aggregated count of H-1B LCA filings for one
 * (employer, fiscal year, fiscal quarter, SOC code) group — not a raw
 * per-filing row. Upserts are keyed on that composite grouping; the
 * {@code summary_id} primary key is a caller-assigned UUID generated once
 * per group on first insert and reused on subsequent re-aggregation.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Entity
@Table(name = "h1b_lca_filing_summary")
public class H1bLcaFilingSummaryEntity {

    @Id
    @Column(name = "summary_id", length = 36)
    private String summaryId;

    @Column(name = "employer_name_normalized", nullable = false, length = 500)
    private String employerNameNormalized;

    @Column(name = "employer_name_raw", nullable = false, length = 500)
    private String employerNameRaw;

    @Column(name = "fiscal_year", nullable = false)
    private int fiscalYear;

    @Column(name = "fiscal_quarter", nullable = false)
    private int fiscalQuarter;

    @Column(name = "soc_code", nullable = false, length = 20)
    private String socCode;

    @Column(name = "soc_title", length = 300)
    private String socTitle;

    @Column(name = "certified_filing_count", nullable = false)
    private int certifiedFilingCount;

    @Column(name = "total_worker_positions", nullable = false)
    private int totalWorkerPositions;

    @Column(name = "secondary_entity_filing_count", nullable = false)
    private int secondaryEntityFilingCount;

    @Column(name = "source_file_version", nullable = false, length = 30)
    private String sourceFileVersion;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    public H1bLcaFilingSummaryEntity() {}

    public String getSummaryId()                            { return summaryId; }
    public void   setSummaryId(String v)                    { this.summaryId = v; }

    public String getEmployerNameNormalized()                { return employerNameNormalized; }
    public void   setEmployerNameNormalized(String v)        { this.employerNameNormalized = v; }

    public String getEmployerNameRaw()                       { return employerNameRaw; }
    public void   setEmployerNameRaw(String v)               { this.employerNameRaw = v; }

    public int  getFiscalYear()                              { return fiscalYear; }
    public void setFiscalYear(int v)                         { this.fiscalYear = v; }

    public int  getFiscalQuarter()                           { return fiscalQuarter; }
    public void setFiscalQuarter(int v)                      { this.fiscalQuarter = v; }

    public String getSocCode()                               { return socCode; }
    public void   setSocCode(String v)                       { this.socCode = v; }

    public String getSocTitle()                              { return socTitle; }
    public void   setSocTitle(String v)                      { this.socTitle = v; }

    public int  getCertifiedFilingCount()                    { return certifiedFilingCount; }
    public void setCertifiedFilingCount(int v)               { this.certifiedFilingCount = v; }

    public int  getTotalWorkerPositions()                    { return totalWorkerPositions; }
    public void setTotalWorkerPositions(int v)               { this.totalWorkerPositions = v; }

    public int  getSecondaryEntityFilingCount()               { return secondaryEntityFilingCount; }
    public void setSecondaryEntityFilingCount(int v)          { this.secondaryEntityFilingCount = v; }

    public String getSourceFileVersion()                     { return sourceFileVersion; }
    public void   setSourceFileVersion(String v)             { this.sourceFileVersion = v; }

    public Instant getIngestedAt()                           { return ingestedAt; }
    public void    setIngestedAt(Instant v)                  { this.ingestedAt = v; }
}
