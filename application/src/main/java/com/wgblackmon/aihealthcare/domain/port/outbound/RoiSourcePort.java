package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.RoiSource;

import java.util.List;
import java.util.Optional;

/**
 * Outbound port for persisting and querying curated ROI evidence sources.
 *
 * <p>Each source represents a primary research publication, survey, government
 * dataset, or vendor report that produces quantifiable ROI claims about
 * healthcare AI. Implementations live in {@code infrastructure.persistence}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public interface RoiSourcePort {

    void save(RoiSource source);

    List<RoiSource> findAll();

    Optional<RoiSource> findById(String id);

    void deleteById(String id);

    List<RoiSource> findByReliabilityTier(int tier);
}
