package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.Fda510kDetail;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/**
 * Outbound port for the FDA AI Device Tracker's 510(k) record copies (FDA-1).
 *
 * <p>Stand-alone: rows here are keyed by FDA K number and never merged into any other table.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public interface Fda510kDetailPort {

    /** Upsert each record by {@code kNumber}; never removes existing entries. */
    void saveAll(Collection<Fda510kDetail> details);

    /** Look up one record by K number (case-insensitive). */
    Optional<Fda510kDetail> findByKNumber(String kNumber);

    /** K numbers that already have a stored record. */
    Set<String> allKNumbers();
}
