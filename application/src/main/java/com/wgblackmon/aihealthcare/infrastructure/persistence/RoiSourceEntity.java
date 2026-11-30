package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA entity backing the {@code roi_source} table.
 *
 * <p>Stores registry entries for primary research sources used in the
 * curated ROI Evidence Store. Enum values ({@code sourceType}) are stored
 * as their {@code name()} string. The {@code reliabilityTier} is stored
 * as an integer (1-5).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
@Entity
@Table(name = "roi_source")
public class RoiSourceEntity {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "name", nullable = false, columnDefinition = "TEXT")
    private String name;

    @Column(name = "url", nullable = false, columnDefinition = "TEXT")
    private String url;

    @Column(name = "source_type", nullable = false)
    private String sourceType;

    @Column(name = "reliability_tier", nullable = false)
    private int reliabilityTier;

    @Column(name = "cadence", nullable = false)
    private String cadence;

    @Column(name = "expected_publish_month", nullable = true)
    private Integer expectedPublishMonth;

    @Column(name = "last_checked_at", nullable = true)
    private Instant lastCheckedAt;

    @Column(name = "last_seen_version", nullable = true, columnDefinition = "TEXT")
    private String lastSeenVersion;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public int getReliabilityTier() { return reliabilityTier; }
    public void setReliabilityTier(int reliabilityTier) { this.reliabilityTier = reliabilityTier; }

    public String getCadence() { return cadence; }
    public void setCadence(String cadence) { this.cadence = cadence; }

    public Integer getExpectedPublishMonth() { return expectedPublishMonth; }
    public void setExpectedPublishMonth(Integer expectedPublishMonth) { this.expectedPublishMonth = expectedPublishMonth; }

    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public void setLastCheckedAt(Instant lastCheckedAt) { this.lastCheckedAt = lastCheckedAt; }

    public String getLastSeenVersion() { return lastSeenVersion; }
    public void setLastSeenVersion(String lastSeenVersion) { this.lastSeenVersion = lastSeenVersion; }
}
