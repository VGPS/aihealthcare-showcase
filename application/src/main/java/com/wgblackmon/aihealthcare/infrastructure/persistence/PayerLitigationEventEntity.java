package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * JPA entity representing a row in the {@code payer_litigation_events} table.
 *
 * <p>Enums ({@code defendantType}, {@code caseStatus}) are stored as VARCHAR
 * strings via {@code name()}/{@code valueOf()} in the adapter — no
 * {@code @Enumerated} annotation, matching the project convention. All
 * nullable domain fields map to nullable columns with no DB DEFAULT so that
 * Hibernate {@code ddl-auto: update} never attempts an ALTER on existing rows.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
@Entity
@Table(name = "payer_litigation_events")
public class PayerLitigationEventEntity {

    @Id
    @Column(name = "case_id", length = 36)
    private String caseId;

    @Column(name = "case_caption", nullable = false, length = 500)
    private String caseCaption;

    @Column(name = "court", length = 200)
    private String court;

    @Column(name = "filing_date")
    private LocalDate filingDate;

    @Column(name = "case_number", length = 100)
    private String caseNumber;

    @Column(name = "plaintiff", length = 500)
    private String plaintiff;

    @Column(name = "defendant", nullable = false, length = 500)
    private String defendant;

    @Column(name = "defendant_type", length = 30)
    private String defendantType;

    @Column(name = "ai_system_name", length = 200)
    private String aiSystemName;

    @Column(name = "alleged_error_rate")
    private Double allegedErrorRate;

    @Column(name = "claims_at_issue", length = 1000)
    private String claimsAtIssue;

    @Column(name = "case_status", nullable = false, length = 30)
    private String caseStatus;

    @Column(name = "source_url", length = 2000)
    private String sourceUrl;

    @Column(name = "source_title", length = 500)
    private String sourceTitle;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "article_id", length = 1024)
    private String articleId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public PayerLitigationEventEntity() {}

    public String getCaseId()                   { return caseId; }
    public void   setCaseId(String v)           { this.caseId = v; }

    public String getCaseCaption()               { return caseCaption; }
    public void   setCaseCaption(String v)       { this.caseCaption = v; }

    public String getCourt()                     { return court; }
    public void   setCourt(String v)             { this.court = v; }

    public LocalDate getFilingDate()             { return filingDate; }
    public void      setFilingDate(LocalDate v)  { this.filingDate = v; }

    public String getCaseNumber()                { return caseNumber; }
    public void   setCaseNumber(String v)        { this.caseNumber = v; }

    public String getPlaintiff()                 { return plaintiff; }
    public void   setPlaintiff(String v)         { this.plaintiff = v; }

    public String getDefendant()                 { return defendant; }
    public void   setDefendant(String v)         { this.defendant = v; }

    public String getDefendantType()             { return defendantType; }
    public void   setDefendantType(String v)     { this.defendantType = v; }

    public String getAiSystemName()              { return aiSystemName; }
    public void   setAiSystemName(String v)      { this.aiSystemName = v; }

    public Double getAllegedErrorRate()          { return allegedErrorRate; }
    public void   setAllegedErrorRate(Double v)  { this.allegedErrorRate = v; }

    public String getClaimsAtIssue()             { return claimsAtIssue; }
    public void   setClaimsAtIssue(String v)     { this.claimsAtIssue = v; }

    public String getCaseStatus()                { return caseStatus; }
    public void   setCaseStatus(String v)        { this.caseStatus = v; }

    public String getSourceUrl()                 { return sourceUrl; }
    public void   setSourceUrl(String v)         { this.sourceUrl = v; }

    public String getSourceTitle()               { return sourceTitle; }
    public void   setSourceTitle(String v)       { this.sourceTitle = v; }

    public String getNotes()                     { return notes; }
    public void   setNotes(String v)             { this.notes = v; }

    public String getArticleId()                 { return articleId; }
    public void   setArticleId(String v)         { this.articleId = v; }

    public Instant getCreatedAt()                { return createdAt; }
    public void    setCreatedAt(Instant v)       { this.createdAt = v; }

    public Instant getUpdatedAt()                { return updatedAt; }
    public void    setUpdatedAt(Instant v)       { this.updatedAt = v; }
}
