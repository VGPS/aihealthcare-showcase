package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link RoiClaimEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public interface RoiClaimRepository extends JpaRepository<RoiClaimEntity, String> {

    List<RoiClaimEntity> findAllByOrderByClaimIdAsc();

    List<RoiClaimEntity> findBySourceIdOrderByClaimIdAsc(String sourceId);

    List<RoiClaimEntity> findByConfidenceOrderByClaimIdAsc(String confidence);

    List<RoiClaimEntity> findByReviewStatusOrderByClaimIdAsc(String reviewStatus);

    List<RoiClaimEntity> findBySegmentOrderByClaimIdAsc(String segment);

    List<RoiClaimEntity> findByUseCaseOrderByClaimIdAsc(String useCase);

    List<RoiClaimEntity> findByEvidenceTypeOrderByClaimIdAsc(String evidenceType);

    List<RoiClaimEntity> findByReviewStatusOrderBySourceIdAscClaimIdAsc(String reviewStatus);
}
