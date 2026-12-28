package com.wgblackmon.aihealthcare.domain.model;

/**
 * Header data for a public registry feed (RSS-1).
 *
 * @param id       stable feed id (the feed's own URL)
 * @param title    feed title
 * @param subtitle one-sentence description
 * @param selfUrl  absolute URL of the feed
 * @param htmlUrl  absolute URL of the HTML registry page the feed mirrors
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public record FeedChannel(String id, String title, String subtitle, String selfUrl, String htmlUrl) {
}
