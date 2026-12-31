package com.wgblackmon.aihealthcare.domain.model;

import java.time.LocalDate;

/**
 * Number of {@link CampaignHit}s on one UTC day for one page, source and campaign.
 *
 * <p>This is the aggregated shape the admin chart and table read. {@code campaign} may be
 * {@code null} when the link carried no {@code utm_campaign}.
 *
 * @param day      the UTC calendar day
 * @param path     the page path
 * @param source   the {@code utm_source} value
 * @param campaign the {@code utm_campaign} value or {@code null}
 * @param hits     how many tagged visits that day
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public record CampaignHitCount(LocalDate day, String path, String source, String campaign, long hits) {
}
