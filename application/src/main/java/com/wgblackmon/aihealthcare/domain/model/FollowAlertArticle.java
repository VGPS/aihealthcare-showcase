package com.wgblackmon.aihealthcare.domain.model;

/**
 * One headline line in a follow-alert email: the article title and its source link.
 *
 * @param title article title
 * @param url   absolute link to the original article
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public record FollowAlertArticle(String title, String url) {
}
