package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA entity representing a row in the {@code company_relationships} table.
 *
 * <p>{@code idx_company_relationships_source}/{@code _target} are plain
 * btree indexes on the raw columns. They do not by themselves accelerate
 * {@link CompanyRelationshipRepository#findBySourceCompanyIgnoreCaseOrTargetCompanyIgnoreCase}
 * — Hibernate renders {@code IgnoreCase} as {@code upper(column) = upper(?)}
 * (confirmed against the generated SQL, not assumed), which a plain-column
 * index can't satisfy. The matching {@code upper(source_company)}/
 * {@code upper(target_company)} expression indexes that the RAG-1 graph
 * search leg actually needs are created via raw DDL in {@code data.sql}
 * (not expressible through {@code @Index}).
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-08-04
 * @updated 2026-12-20
 */
@Entity
@Table(name = "company_relationships",
       indexes = {
           @Index(name = "idx_company_relationships_source", columnList = "source_company"),
           @Index(name = "idx_company_relationships_target", columnList = "target_company")
       })
public class CompanyRelationshipEntity {

    @Id
    @Column(name = "relationship_id", nullable = false, length = 36)
    private String relationshipId;

    @Column(name = "source_company", nullable = false, length = 500)
    private String sourceCompany;

    @Column(name = "target_company", nullable = false, length = 500)
    private String targetCompany;

    @Column(name = "relationship_type", nullable = false, length = 30)
    private String relationshipType;

    @Column(name = "evidence_article_id", length = 2048)
    private String evidenceArticleId;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @Column(name = "confidence", nullable = false)
    private double confidence;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    public CompanyRelationshipEntity() {}

    public String getRelationshipId()                              { return relationshipId; }
    public void setRelationshipId(String relationshipId)           { this.relationshipId = relationshipId; }

    public String getSourceCompany()                               { return sourceCompany; }
    public void setSourceCompany(String sourceCompany)             { this.sourceCompany = sourceCompany; }

    public String getTargetCompany()                               { return targetCompany; }
    public void setTargetCompany(String targetCompany)             { this.targetCompany = targetCompany; }

    public String getRelationshipType()                            { return relationshipType; }
    public void setRelationshipType(String relationshipType)       { this.relationshipType = relationshipType; }

    public String getEvidenceArticleId()                           { return evidenceArticleId; }
    public void setEvidenceArticleId(String evidenceArticleId)     { this.evidenceArticleId = evidenceArticleId; }

    public String getSummary()                                     { return summary; }
    public void setSummary(String summary)                         { this.summary = summary; }

    public double getConfidence()                                  { return confidence; }
    public void setConfidence(double confidence)                   { this.confidence = confidence; }

    public Instant getDetectedAt()                                 { return detectedAt; }
    public void setDetectedAt(Instant detectedAt)                  { this.detectedAt = detectedAt; }
}
