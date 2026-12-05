package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

/**
 * Spring Data repository for {@link PayerLitigationEventEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
public interface PayerLitigationEventRepository extends JpaRepository<PayerLitigationEventEntity, String> {

    List<PayerLitigationEventEntity> findAllByOrderByFilingDateDescCreatedAtDesc();

    List<PayerLitigationEventEntity> findAllByCaseStatusOrderByCreatedAtDesc(String caseStatus);

    boolean existsBySourceUrl(String sourceUrl);

    List<PayerLitigationEventEntity> findAllByCreatedAtAfterOrderByCreatedAtDesc(Instant cutoff);
}
