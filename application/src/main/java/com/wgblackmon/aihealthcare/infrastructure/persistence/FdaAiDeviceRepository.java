package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for {@link FdaAiDeviceEntity} (FDA-1). Keyed by submission number;
 * no custom queries are needed because the tracker filters its ~1,700 rows in memory.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public interface FdaAiDeviceRepository extends JpaRepository<FdaAiDeviceEntity, String> {
}
