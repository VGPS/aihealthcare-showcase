package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * JPA entity for the {@code follow_subscription} table (FOLLOW-1).
 *
 * <p>One row per (email, company) follow. Mapping to the
 * {@link com.wgblackmon.aihealthcare.domain.model.FollowSubscription} domain record is done
 * exclusively in {@link FollowAdapter}. This is a new table, so there is no NOT NULL migration
 * risk on existing rows.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@Entity
@Table(name = "follow_subscription",
        uniqueConstraints = @UniqueConstraint(name = "uq_follow_email_company",
                columnNames = {"email", "company_slug"}),
        indexes = {
                @Index(name = "idx_follow_confirm_token", columnList = "confirm_token"),
                @Index(name = "idx_follow_unsubscribe_token", columnList = "unsubscribe_token")
        })
public class FollowEntity {

    @Id
    @Column(name = "follow_id", nullable = false, length = 36)
    private String followId;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "company_slug", nullable = false, length = 255)
    private String companySlug;

    @Column(name = "company_name", nullable = false, length = 255)
    private String companyName;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "confirm_token", nullable = false, length = 64)
    private String confirmToken;

    @Column(name = "unsubscribe_token", nullable = false, length = 64)
    private String unsubscribeToken;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "last_alert_at")
    private Instant lastAlertAt;

    /** Required no-arg constructor for JPA. */
    public FollowEntity() {}

    public String getFollowId()                    { return followId; }
    public void setFollowId(String followId)       { this.followId = followId; }

    public String getEmail()                       { return email; }
    public void setEmail(String email)             { this.email = email; }

    public String getCompanySlug()                 { return companySlug; }
    public void setCompanySlug(String s)           { this.companySlug = s; }

    public String getCompanyName()                 { return companyName; }
    public void setCompanyName(String n)           { this.companyName = n; }

    public String getStatus()                      { return status; }
    public void setStatus(String status)           { this.status = status; }

    public String getConfirmToken()                { return confirmToken; }
    public void setConfirmToken(String t)          { this.confirmToken = t; }

    public String getUnsubscribeToken()            { return unsubscribeToken; }
    public void setUnsubscribeToken(String t)      { this.unsubscribeToken = t; }

    public Instant getCreatedAt()                  { return createdAt; }
    public void setCreatedAt(Instant createdAt)    { this.createdAt = createdAt; }

    public Instant getConfirmedAt()                { return confirmedAt; }
    public void setConfirmedAt(Instant t)          { this.confirmedAt = t; }

    public Instant getLastAlertAt()                { return lastAlertAt; }
    public void setLastAlertAt(Instant t)          { this.lastAlertAt = t; }
}
