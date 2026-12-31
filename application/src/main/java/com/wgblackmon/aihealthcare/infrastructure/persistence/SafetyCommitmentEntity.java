package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * JPA entity representing a row in the {@code safety_commitments} table.
 *
 * <p>Enums are stored as VARCHAR strings via {@code name()} / {@code valueOf()} in the
 * adapter, with no {@code @Enumerated} annotation, matching the project convention.
 * Nullable domain fields map to nullable columns with no DB DEFAULT so Hibernate
 * {@code ddl-auto: update} never attempts an ALTER on existing rows.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Entity
@Table(name = "safety_commitments")
public class SafetyCommitmentEntity {

    @Id
    @Column(name = "commitment_id", length = 36)
    private String commitmentId;

    @Column(name = "commitment_type", nullable = false, length = 40)
    private String commitmentType;

    @Column(name = "verification", nullable = false, length = 40)
    private String verification;

    @Column(name = "enforcement", nullable = false, length = 40)
    private String enforcement;

    @Column(name = "title", nullable = false, length = 500)
    private String title;

    @Column(name = "organization", nullable = false, length = 500)
    private String organization;

    @Column(name = "commitment_date")
    private LocalDate commitmentDate;

    @Column(name = "independent_reviewer", length = 500)
    private String independentReviewer;

    @Column(name = "publication_terms", length = 1000)
    private String publicationTerms;

    @Column(name = "source_url", length = 2000)
    private String sourceUrl;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public SafetyCommitmentEntity() {}

    public String getCommitmentId()                  { return commitmentId; }
    public void   setCommitmentId(String v)          { this.commitmentId = v; }

    public String getCommitmentType()                { return commitmentType; }
    public void   setCommitmentType(String v)        { this.commitmentType = v; }

    public String getVerification()                  { return verification; }
    public void   setVerification(String v)          { this.verification = v; }

    public String getEnforcement()                   { return enforcement; }
    public void   setEnforcement(String v)           { this.enforcement = v; }

    public String getTitle()                         { return title; }
    public void   setTitle(String v)                 { this.title = v; }

    public String getOrganization()                  { return organization; }
    public void   setOrganization(String v)          { this.organization = v; }

    public LocalDate getCommitmentDate()             { return commitmentDate; }
    public void      setCommitmentDate(LocalDate v)  { this.commitmentDate = v; }

    public String getIndependentReviewer()           { return independentReviewer; }
    public void   setIndependentReviewer(String v)   { this.independentReviewer = v; }

    public String getPublicationTerms()              { return publicationTerms; }
    public void   setPublicationTerms(String v)      { this.publicationTerms = v; }

    public String getSourceUrl()                     { return sourceUrl; }
    public void   setSourceUrl(String v)             { this.sourceUrl = v; }

    public String getNotes()                         { return notes; }
    public void   setNotes(String v)                 { this.notes = v; }

    public Instant getCreatedAt()                    { return createdAt; }
    public void    setCreatedAt(Instant v)           { this.createdAt = v; }

    public Instant getUpdatedAt()                    { return updatedAt; }
    public void    setUpdatedAt(Instant v)           { this.updatedAt = v; }
}
