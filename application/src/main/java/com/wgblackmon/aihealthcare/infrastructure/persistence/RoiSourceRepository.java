package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link RoiSourceEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public interface RoiSourceRepository extends JpaRepository<RoiSourceEntity, String> {

    List<RoiSourceEntity> findAllByOrderByReliabilityTierAscNameAsc();

    List<RoiSourceEntity> findByReliabilityTier(int reliabilityTier);
}
