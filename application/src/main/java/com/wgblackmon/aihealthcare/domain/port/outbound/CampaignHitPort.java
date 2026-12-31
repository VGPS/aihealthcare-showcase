package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.CampaignHit;
import com.wgblackmon.aihealthcare.domain.model.CampaignHitCount;

import java.time.Instant;
import java.util.List;

/**
 * Outbound port for storing and reading UTM-tagged page views ({@link CampaignHit}).
 *
 * <p>Uses domain types only. Nothing behind this port calls an LLM or any paid API.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public interface CampaignHitPort {

    /** Persist one tagged page view. */
    void save(CampaignHit hit);

    /**
     * Return hit counts grouped by UTC day, path, source and campaign for every hit at or after
     * {@code since}. The result order is not specified.
     */
    List<CampaignHitCount> countsSince(Instant since);
}
