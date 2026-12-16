package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data repository for {@link WorkforceDisplacementEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public interface WorkforceDisplacementRepository extends JpaRepository<WorkforceDisplacementEntity, String> {

    List<WorkforceDisplacementEntity> findAllByOrderByEventDateDescCreatedAtDesc();

    List<WorkforceDisplacementEntity> findAllByStatusOrderByCreatedAtDesc(String status);

    boolean existsBySourceUrl(String sourceUrl);
}
