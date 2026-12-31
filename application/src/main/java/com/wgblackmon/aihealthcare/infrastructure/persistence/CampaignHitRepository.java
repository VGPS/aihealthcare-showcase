package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

/**
 * Spring Data repository for {@link CampaignHitEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public interface CampaignHitRepository extends JpaRepository<CampaignHitEntity, Long> {

    List<CampaignHitEntity> findByOccurredAtGreaterThanEqual(Instant since);
}
