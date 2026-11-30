package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.RoiClaim;

import java.util.List;
import java.util.Optional;

/**
 * Outbound port for persisting and querying curated ROI evidence claims.
 *
 * <p>These are manually curated claims from primary research — distinct from
 * the LLM-extracted {@code FrontierClaim} records that the existing claim
 * tracker pipeline produces from news articles.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public interface RoiClaimPort {

    void save(RoiClaim claim);

    void saveAll(List<RoiClaim> claims);

    List<RoiClaim> findAll();

    Optional<RoiClaim> findById(String claimId);

    void deleteById(String claimId);

    List<RoiClaim> findBySourceId(String sourceId);

    List<RoiClaim> findByConfidence(String confidence);

    List<RoiClaim> findByReviewStatus(String reviewStatus);

    List<RoiClaim> findBySegment(String segment);

    List<RoiClaim> findByUseCase(String useCase);

    List<RoiClaim> findByEvidenceType(String evidenceType);

    List<RoiClaim> findApproved();
}
