package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA entity representing a row in the {@code campaign_hit} table: one UTM-tagged page view.
 *
 * <p>Stores no IP address, user agent or user id. {@code medium} and {@code campaign} are nullable
 * with no DB DEFAULT so Hibernate {@code ddl-auto: update} never needs an ALTER on existing rows.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Entity
@Table(name = "campaign_hit", indexes = @Index(name = "idx_campaign_hit_occurred_at", columnList = "occurred_at"))
public class CampaignHitEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "path", nullable = false, length = 200)
    private String path;

    @Column(name = "source", nullable = false, length = 50)
    private String source;

    @Column(name = "medium", length = 50)
    private String medium;

    @Column(name = "campaign", length = 100)
    private String campaign;

    public CampaignHitEntity() {}

    public Long    getId()                   { return id; }
    public void    setId(Long v)             { this.id = v; }

    public Instant getOccurredAt()           { return occurredAt; }
    public void    setOccurredAt(Instant v)  { this.occurredAt = v; }

    public String  getPath()                 { return path; }
    public void    setPath(String v)         { this.path = v; }

    public String  getSource()               { return source; }
    public void    setSource(String v)       { this.source = v; }

    public String  getMedium()               { return medium; }
    public void    setMedium(String v)       { this.medium = v; }

    public String  getCampaign()             { return campaign; }
    public void    setCampaign(String v)     { this.campaign = v; }
}
