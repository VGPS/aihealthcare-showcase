package com.wgblackmon.aihealthcare.domain.model;

/**
 * Lifecycle state of a {@link FollowSubscription}.
 *
 * <p>{@code PENDING} means the visitor asked to follow a company but has not yet clicked the
 * confirmation link, so nothing is ever sent to them. {@code ACTIVE} means the address is
 * confirmed and eligible for alerts. {@code UNSUBSCRIBED} means the visitor opted out; the row is
 * kept so the same address is not re-mailed without a fresh confirmation.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public enum FollowStatus {
    PENDING,
    ACTIVE,
    UNSUBSCRIBED
}
