package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA entity for the {@code pending_verifications} table.
 *
 * <p>One row per registered-but-unverified user. The token is the natural
 * primary key; email has a unique constraint so a re-registration replaces
 * the old row. Mapping between this entity and the
 * {@link com.wgblackmon.aihealthcare.domain.model.PendingVerification} domain
 * record is handled exclusively in {@link PendingVerificationAdapter}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
@Entity
@Table(name = "pending_verifications")
public class PendingVerificationEntity {

    @Id
    @Column(name = "token", nullable = false, length = 64)
    private String token;

    @Column(name = "email", nullable = false, length = 255, unique = true)
    private String email;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public PendingVerificationEntity() {}

    public String getToken()                       { return token; }
    public void setToken(String token)             { this.token = token; }

    public String getEmail()                       { return email; }
    public void setEmail(String email)             { this.email = email; }

    public Instant getCreatedAt()                  { return createdAt; }
    public void setCreatedAt(Instant createdAt)    { this.createdAt = createdAt; }
}
