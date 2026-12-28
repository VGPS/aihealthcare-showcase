package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * Spring Data repository for {@link Fda510kDetailEntity} (FDA-1), keyed by K number.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public interface Fda510kDetailRepository extends JpaRepository<Fda510kDetailEntity, String> {

    /** Only the K numbers, so the "which devices still need a lookup" check loads no row data. */
    @Query("select e.kNumber from Fda510kDetailEntity e")
    List<String> findAllKNumbers();
}
