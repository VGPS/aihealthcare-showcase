package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA entity backing the {@code roi_claim} table.
 *
 * <p>Stores curated ROI evidence claims from primary research sources.
 * Enum values ({@code measurementType}, {@code confidence}, {@code evidenceType},
 * {@code reviewStatus}) are stored as their {@code name()} string. Numeric
 * fields ({@code value}, {@code ci95Lower}, {@code ci95Upper}, {@code pValue})
 * are mapped as {@link BigDecimal} to NUMERIC columns.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
@Entity
@Table(name = "roi_claim")
public class RoiClaimEntity {

    @Id
    @Column(name = "claim_id", nullable = false)
    private String claimId;

    @Column(name = "source_id", nullable = false)
    private String sourceId;

    @Column(name = "statement", nullable = false, columnDefinition = "TEXT")
    private String statement;

    @Column(name = "metric", nullable = true)
    private String metric;

    @Column(name = "value", nullable = true, precision = 19, scale = 4)
    private BigDecimal value;

    @Column(name = "unit", nullable = true)
    private String unit;

    @Column(name = "measurement_type", nullable = false)
    private String measurementType;

    @Column(name = "segment", nullable = true)
    private String segment;

    @Column(name = "use_case", nullable = true)
    private String useCase;

    @Column(name = "sample_size", nullable = true)
    private Integer sampleSize;

    @Column(name = "period", nullable = true)
    private String period;

    @Column(name = "self_reported", nullable = false)
    private boolean selfReported;

    @Column(name = "confidence", nullable = false)
    private String confidence;

    @Column(name = "evidence_type", nullable = true)
    private String evidenceType;

    @Column(name = "ci95_lower", nullable = true, precision = 19, scale = 4)
    private BigDecimal ci95Lower;

    @Column(name = "ci95_upper", nullable = true, precision = 19, scale = 4)
    private BigDecimal ci95Upper;

    @Column(name = "p_value", nullable = true, precision = 10, scale = 6)
    private BigDecimal pValue;

    @Column(name = "review_status", nullable = false)
    private String reviewStatus;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public String getClaimId() { return claimId; }
    public void setClaimId(String claimId) { this.claimId = claimId; }

    public String getSourceId() { return sourceId; }
    public void setSourceId(String sourceId) { this.sourceId = sourceId; }

    public String getStatement() { return statement; }
    public void setStatement(String statement) { this.statement = statement; }

    public String getMetric() { return metric; }
    public void setMetric(String metric) { this.metric = metric; }

    public BigDecimal getValue() { return value; }
    public void setValue(BigDecimal value) { this.value = value; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getMeasurementType() { return measurementType; }
    public void setMeasurementType(String measurementType) { this.measurementType = measurementType; }

    public String getSegment() { return segment; }
    public void setSegment(String segment) { this.segment = segment; }

    public String getUseCase() { return useCase; }
    public void setUseCase(String useCase) { this.useCase = useCase; }

    public Integer getSampleSize() { return sampleSize; }
    public void setSampleSize(Integer sampleSize) { this.sampleSize = sampleSize; }

    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }

    public boolean isSelfReported() { return selfReported; }
    public void setSelfReported(boolean selfReported) { this.selfReported = selfReported; }

    public String getConfidence() { return confidence; }
    public void setConfidence(String confidence) { this.confidence = confidence; }

    public String getEvidenceType() { return evidenceType; }
    public void setEvidenceType(String evidenceType) { this.evidenceType = evidenceType; }

    public BigDecimal getCi95Lower() { return ci95Lower; }
    public void setCi95Lower(BigDecimal ci95Lower) { this.ci95Lower = ci95Lower; }

    public BigDecimal getCi95Upper() { return ci95Upper; }
    public void setCi95Upper(BigDecimal ci95Upper) { this.ci95Upper = ci95Upper; }

    public BigDecimal getPValue() { return pValue; }
    public void setPValue(BigDecimal pValue) { this.pValue = pValue; }

    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
