package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for {@link H1bLcaIngestedFileEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public interface H1bLcaIngestedFileRepository extends JpaRepository<H1bLcaIngestedFileEntity, String> {
}
