package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Immutable domain record representing a single payer/prior-authorization AI
 * litigation case (e.g. Lokken v. UnitedHealth, Kisting-Leung v. Cigna).
 *
 * <p>Mirrors {@link LiabilityIncident} structurally but is tracked as a
 * separate entity because payer litigation has its own lifecycle shape
 * ({@link PayerCaseStatus}) and litigation-specific fields (alleged error
 * rate, claims at issue) that don't fit the general liability-incident model.
 * Records are manually seeded by an admin or auto-proposed by
 * {@code PayerLitigationClassificationAdapter} with status PENDING_REVIEW.
 *
 * @param caseId          unique identifier (UUID, caller-assigned)
 * @param caseCaption      short case name (e.g. "Lokken v. UnitedHealth Group")
 * @param court            court or forum hearing the case; nullable
 * @param filingDate       date the case was filed; nullable
 * @param caseNumber       docket number; nullable
 * @param plaintiff        named plaintiff(s) or class description; nullable
 * @param defendant        named defendant (payer or vendor); required
 * @param defendantType    PAYER/PAYER_SUBSIDIARY/VENDOR attribution; nullable — unknown until reviewed
 * @param aiSystemName     the AI system at issue (e.g. "nH Predict", "PxDx"); nullable
 * @param allegedErrorRate alleged error/denial rate as a percentage, if stated in the source; nullable
 * @param claimsAtIssue    free-text description of the claims/class at issue; nullable
 * @param caseStatus       current lifecycle status
 * @param sourceUrl        primary source URL; nullable
 * @param sourceTitle      source article title; nullable
 * @param notes            free-text context for archival purposes; nullable
 * @param articleId        originating harvested article id, if auto-proposed; nullable
 * @param createdAt        record creation timestamp
 * @param updatedAt        record last-modified timestamp
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
public record PayerLitigationEvent(
        String caseId,
        String caseCaption,
        String court,
        LocalDate filingDate,
        String caseNumber,
        String plaintiff,
        String defendant,
        DefendantType defendantType,
        String aiSystemName,
        Double allegedErrorRate,
        String claimsAtIssue,
        PayerCaseStatus caseStatus,
        String sourceUrl,
        String sourceTitle,
        String notes,
        String articleId,
        Instant createdAt,
        Instant updatedAt
) {

    public PayerLitigationEvent {
        if (caseId == null || caseId.isBlank()) {
            throw new IllegalArgumentException("caseId must not be blank");
        }
        if (caseCaption == null || caseCaption.isBlank()) {
            throw new IllegalArgumentException("caseCaption must not be blank");
        }
        if (defendant == null || defendant.isBlank()) {
            throw new IllegalArgumentException("defendant must not be blank");
        }
        if (caseStatus == null) {
            throw new IllegalArgumentException("caseStatus must not be null");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("updatedAt must not be null");
        }
    }
}
