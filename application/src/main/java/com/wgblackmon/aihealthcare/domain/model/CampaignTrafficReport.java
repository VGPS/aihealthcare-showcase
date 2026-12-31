package com.wgblackmon.aihealthcare.domain.model;

import java.util.List;
import java.util.Map;

/**
 * Read model for the admin campaign-traffic page.
 *
 * <p>{@code labels} is every UTC day in the window as an ISO date string, oldest first, including
 * days with no hits. {@code seriesByPath} maps each page path to one count per label, so each
 * list has the same length as {@code labels}. {@code rows} holds the underlying counts, newest
 * day first.
 *
 * @param days         the window length in days
 * @param labels       ISO dates, oldest first
 * @param seriesByPath path to per-day counts aligned with {@code labels}, busiest path first
 * @param rows         aggregated counts, newest day first
 * @param total        total hits in the window
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public record CampaignTrafficReport(int days,
                                    List<String> labels,
                                    Map<String, List<Long>> seriesByPath,
                                    List<CampaignHitCount> rows,
                                    long total) {
}
