package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Immutable domain record for one public AI safety statement and how well it has been checked.
 *
 * <p>The record captures the questions that separate a checkable commitment from a
 * press release: who made it, whether anyone outside the organization has verified it,
 * who controls what the outside party may publish, and what enforces it. It records
 * what was publicly stated and checked, not whether the organization is sincere.
 *
 * @param commitmentId       unique identifier (UUID, caller-assigned)
 * @param commitmentType     kind of statement
 * @param verification      how far an outside party has checked it
 * @param enforcement        what holds the organization to it
 * @param title              short display label (up to 500 chars)
 * @param organization       who made the statement
 * @param commitmentDate     date of the statement; nullable
 * @param independentReviewer outside party that checked it, if any; nullable
 * @param publicationTerms   who controls what the reviewer may publish; nullable
 * @param sourceUrl          primary source URL; nullable
 * @param notes              free-text archival context; nullable
 * @param createdAt          record creation timestamp
 * @param updatedAt          record last-modified timestamp
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public record SafetyCommitment(
        String commitmentId,
        SafetyCommitmentType commitmentType,
        SafetyVerification verification,
        CommitmentEnforcement enforcement,
        String title,
        String organization,
        LocalDate commitmentDate,
        String independentReviewer,
        String publicationTerms,
        String sourceUrl,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {

    public SafetyCommitment {
        if (commitmentId == null || commitmentId.isBlank()) {
            throw new IllegalArgumentException("commitmentId must not be blank");
        }
        if (commitmentType == null) {
            throw new IllegalArgumentException("commitmentType must not be null");
        }
        if (verification == null) {
            throw new IllegalArgumentException("verification must not be null");
        }
        if (enforcement == null) {
            throw new IllegalArgumentException("enforcement must not be null");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        if (organization == null || organization.isBlank()) {
            throw new IllegalArgumentException("organization must not be blank");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("updatedAt must not be null");
        }
    }
}
